package com.jaiden.steorra.core.network.bedrock.auth;

import com.jaiden.steorra.core.network.bedrock.packet.LoginPacket;
import org.jose4j.json.JsonUtil;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jwa.AlgorithmConstraints.ConstraintType;
import org.jose4j.jwk.HttpsJwks;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.consumer.JwtConsumer;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.jwt.consumer.JwtContext;
import org.jose4j.jwx.HeaderParameterNames;
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver;
import org.jose4j.lang.JoseException;

import javax.net.ssl.HttpsURLConnection;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BedrockAuthService {
    private static final int AUTH_FULL = 0;
    private static final int AUTH_GUEST = 1;
    private static final int AUTH_SELF_SIGNED = 2;

    private static final String MOJANG_PUBLIC_KEY_BASE64 =
            "MHYwEAYHKoZIzj0CAQYFK4EEACIDYgAECRXueJeTDqNRRgJi/vlRufByu/2G0i2Ebt6YMar5QX/R0DIIyrJMcUpruK4QveTfJSTp3Shlq4Gk34cD/4GUWwkv0DVuzeuB+tXija7HBxii03NHDbPAD0AKnLr2wdAp";
    private static final String DISCOVERY_ENDPOINT =
            "https://client.discovery.minecraft-services.net/api/v1.0/discovery/MinecraftPE/builds/1.0.0.0";
    private static final String MULTIPLAYER_AUDIENCE = "api://auth-minecraft-services/multiplayer";

    private static final AlgorithmConstraints ES384_ONLY = new AlgorithmConstraints(
            ConstraintType.PERMIT,
            AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384
    );
    private static final ECPublicKey MOJANG_PUBLIC_KEY = parseEcKey(MOJANG_PUBLIC_KEY_BASE64);

    private volatile JwtConsumer onlineTokenConsumer;

    public BedrockIdentity authenticate(LoginPacket packet) throws Exception {
        Map<String, Object> authInfo = parseJsonObject(packet.authInfoJson(), "authentication info");
        int authType = requireNumber(authInfo, "AuthenticationType").intValue();
        if (authType == AUTH_GUEST) {
            throw new IllegalArgumentException("Guest/split-screen Bedrock authentication is not supported");
        }
        if (authType != AUTH_FULL && authType != AUTH_SELF_SIGNED) {
            throw new IllegalArgumentException("Unknown Bedrock AuthenticationType " + authType);
        }

        String token = optionalString(authInfo, "Token");
        String certificate = optionalString(authInfo, "Certificate");

        IdentityClaims identityClaims;
        boolean authenticated;
        if (!token.isEmpty()) {
            if (authType == AUTH_SELF_SIGNED) {
                throw new IllegalArgumentException("Self-signed Bedrock login rejected while online authentication is enabled");
            }
            identityClaims = validateOnlineToken(token);
            authenticated = true;
        } else if (!certificate.isEmpty()) {
            LegacyValidation validation = validateLegacyCertificate(certificate);
            identityClaims = validation.claims();
            authenticated = validation.authenticated();
            if (!authenticated || authType == AUTH_SELF_SIGNED) {
                throw new IllegalArgumentException("Untrusted Bedrock certificate chain rejected while online authentication is enabled");
            }
        } else {
            throw new IllegalArgumentException("Login authentication info contains neither Token nor Certificate");
        }

        Map<String, Object> clientData = verifyClientData(packet.clientDataJwt(), identityClaims.publicKey());
        return new BedrockIdentity(
                identityClaims.displayName(),
                identityClaims.identity(),
                identityClaims.xuid(),
                identityClaims.minecraftId(),
                identityClaims.publicKey(),
                clientData,
                authenticated
        );
    }

    private IdentityClaims validateOnlineToken(String token) throws Exception {
        JwtContext context = getOnlineTokenConsumer().process(token);
        Map<String, Object> claims = context.getJwtClaims().getClaimsMap();

        String identityPublicKey = requireString(claims, "cpk");
        String displayName = requireString(claims, "xname");
        String xuid = requireString(claims, "xid");
        String minecraftId = optionalString(claims, "mid");
        UUID identity = UUID.nameUUIDFromBytes(
                ("pocket-auth-1-xuid:" + xuid).getBytes(StandardCharsets.UTF_8));

        return new IdentityClaims(
                displayName,
                identity,
                xuid,
                minecraftId.isEmpty() ? null : minecraftId,
                parseEcKey(identityPublicKey)
        );
    }

    private LegacyValidation validateLegacyCertificate(String certificateJson) throws Exception {
        Map<String, Object> certificate = parseJsonObject(certificateJson, "certificate chain");
        Object chainValue = certificate.get("chain");
        if (!(chainValue instanceof List<?> chain) || chain.isEmpty()) {
            throw new IllegalArgumentException("Certificate does not contain a JWT chain");
        }

        if (chain.size() == 1) {
            JsonWebSignature identity = new JsonWebSignature();
            identity.setCompactSerialization(requireChainString(chain.get(0), 0));
            Map<String, Object> payload = parseJsonObject(identity.getUnverifiedPayload(), "offline identity JWT");
            return new LegacyValidation(false, legacyIdentityClaims(payload));
        }
        if (chain.size() != 3) {
            throw new IllegalArgumentException("Unexpected Bedrock certificate chain length " + chain.size());
        }

        ECPublicKey currentKey = null;
        Map<String, Object> payload = null;
        for (int index = 0; index < chain.size(); index++) {
            JsonWebSignature signature = new JsonWebSignature();
            signature.setCompactSerialization(requireChainString(chain.get(index), index));
            signature.setAlgorithmConstraints(ES384_ONLY);

            String x5u = signature.getHeader(HeaderParameterNames.X509_URL);
            if (x5u == null || x5u.isEmpty()) {
                throw new IllegalArgumentException("JWT chain entry " + index + " has no x5u public key");
            }
            ECPublicKey expectedKey = parseEcKey(x5u);
            if (currentKey == null) {
                currentKey = expectedKey;
            } else if (!currentKey.equals(expectedKey)) {
                throw new IllegalArgumentException("Broken Bedrock certificate chain at entry " + index);
            }

            signature.setKey(currentKey);
            if (!signature.verifySignature()) {
                throw new IllegalArgumentException("Invalid signature in Bedrock certificate chain entry " + index);
            }
            if (index == 1 && !currentKey.equals(MOJANG_PUBLIC_KEY)) {
                throw new IllegalArgumentException("Bedrock certificate chain is not signed by Mojang");
            }

            payload = parseJsonObject(signature.getUnverifiedPayload(), "identity JWT");
            currentKey = parseEcKey(requireString(payload, "identityPublicKey"));
        }

        if (payload == null) {
            throw new IllegalArgumentException("Bedrock certificate chain had no identity payload");
        }
        return new LegacyValidation(true, legacyIdentityClaims(payload));
    }

    private static IdentityClaims legacyIdentityClaims(Map<String, Object> payload) {
        ECPublicKey publicKey = parseEcKey(requireString(payload, "identityPublicKey"));
        Object extraValue = payload.get("extraData");
        if (!(extraValue instanceof Map<?, ?> rawExtra)) {
            throw new IllegalArgumentException("Identity JWT is missing extraData");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> extra = (Map<String, Object>) rawExtra;

        String displayName = requireString(extra, "displayName");
        String xuid = requireString(extra, "XUID");
        String identityString = requireString(extra, "identity");
        UUID identity;
        try {
            identity = UUID.fromString(identityString);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Identity JWT contains an invalid UUID", exception);
        }
        return new IdentityClaims(displayName, identity, xuid, null, publicKey);
    }

    private static Map<String, Object> verifyClientData(String clientDataJwt, PublicKey identityPublicKey)
            throws JoseException {
        JsonWebSignature clientData = new JsonWebSignature();
        clientData.setCompactSerialization(clientDataJwt);
        clientData.setAlgorithmConstraints(ES384_ONLY);
        clientData.setKey(identityPublicKey);
        if (!clientData.verifySignature()) {
            throw new IllegalArgumentException("Client data JWT signature does not match the authenticated identity key");
        }
        return parseJsonObject(clientData.getUnverifiedPayload(), "client data JWT");
    }

    private JwtConsumer getOnlineTokenConsumer() throws IOException, JoseException {
        JwtConsumer existing = onlineTokenConsumer;
        if (existing != null) {
            return existing;
        }
        synchronized (this) {
            if (onlineTokenConsumer != null) {
                return onlineTokenConsumer;
            }

            Map<String, Object> discovery = readJsonUrl(DISCOVERY_ENDPOINT);
            Map<String, Object> result = requireObject(discovery, "result");
            Map<String, Object> environments = requireObject(result, "serviceEnvironments");
            Map<String, Object> auth = requireObject(environments, "auth");
            Map<String, Object> production = requireObject(auth, "prod");
            String serviceUri = requireString(production, "serviceUri");

            Map<String, Object> openId = readJsonUrl(serviceUri + "/.well-known/openid-configuration");
            String jwksUri = requireString(openId, "jwks_uri");
            String issuer = requireString(openId, "issuer");

            HttpsJwks jwks = new HttpsJwks(jwksUri);
            HttpsJwksVerificationKeyResolver resolver = new HttpsJwksVerificationKeyResolver(jwks);
            onlineTokenConsumer = new JwtConsumerBuilder()
                    .setVerificationKeyResolver(resolver)
                    .setRequireExpirationTime()
                    .setRequireSubject()
                    .setExpectedAudience(true, MULTIPLAYER_AUDIENCE)
                    .setExpectedIssuer(issuer)
                    .build();
            return onlineTokenConsumer;
        }
    }

    private static Map<String, Object> readJsonUrl(String address) throws IOException, JoseException {
        HttpsURLConnection connection = (HttpsURLConnection) URI.create(address).toURL().openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/json");
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(5_000);
        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != 200) {
                throw new IOException("Authentication discovery returned HTTP " + responseCode + " for " + address);
            }
            try (InputStream input = connection.getInputStream();
                 InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                StringBuilder json = new StringBuilder();
                char[] chars = new char[4096];
                int read;
                while ((read = reader.read(chars)) != -1) {
                    json.append(chars, 0, read);
                }
                return parseJsonObject(json.toString(), "authentication discovery response");
            }
        } finally {
            connection.disconnect();
        }
    }

    private static ECPublicKey parseEcKey(String base64) {
        try {
            byte[] encoded = Base64.getDecoder().decode(base64);
            PublicKey key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(encoded));
            if (!(key instanceof ECPublicKey ecPublicKey)) {
                throw new IllegalArgumentException("Bedrock identity key is not an EC public key");
            }
            return ecPublicKey;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid Bedrock EC public key", exception);
        }
    }

    private static Map<String, Object> parseJsonObject(String json, String description) {
        try {
            Map<String, Object> object = JsonUtil.parseJson(json);
            if (object == null) {
                throw new IllegalArgumentException(description + " is not a JSON object");
            }
            return object;
        } catch (JoseException exception) {
            throw new IllegalArgumentException("Invalid " + description, exception);
        }
    }

    private static Map<String, Object> requireObject(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        if (!(value instanceof Map<?, ?> raw)) {
            throw new IllegalArgumentException("Missing object '" + key + "'");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> object = (Map<String, Object>) raw;
        return object;
    }

    private static Number requireNumber(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Missing numeric field '" + key + "'");
        }
        return number;
    }

    private static String requireString(Map<String, Object> parent, String key) {
        String value = optionalString(parent, key);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Missing string field '" + key + "'");
        }
        return value;
    }

    private static String optionalString(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        return value instanceof String string ? string : "";
    }

    private static String requireChainString(Object value, int index) {
        if (!(value instanceof String string) || string.isEmpty()) {
            throw new IllegalArgumentException("Certificate chain entry " + index + " is not a JWT string");
        }
        return string;
    }

    private record IdentityClaims(
            String displayName,
            UUID identity,
            String xuid,
            String minecraftId,
            PublicKey publicKey
    ) {
    }

    private record LegacyValidation(boolean authenticated, IdentityClaims claims) {
    }
}
