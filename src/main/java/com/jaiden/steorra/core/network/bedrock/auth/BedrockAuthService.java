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
import org.jose4j.keys.resolvers.VerificationKeyResolver;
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
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BedrockAuthService {
    private static final long AUTH_FULL = 0L;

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

    private final Clock clock;
    private final ECPublicKey certificateAuthority;
    private volatile JwtConsumer onlineTokenConsumer;

    public BedrockAuthService() {
        clock = Clock.systemUTC();
        certificateAuthority = MOJANG_PUBLIC_KEY;
    }

    BedrockAuthService(Clock clock, ECPublicKey certificateAuthority, String issuer, VerificationKeyResolver resolver) {
        this.clock = clock;
        this.certificateAuthority = certificateAuthority;
        onlineTokenConsumer = onlineVerifier(issuer, resolver);
    }

    public BedrockIdentity authenticate(LoginPacket packet) throws Exception {
        Map<String, Object> authInfo = parseJsonObject(packet.authInfoJson(), "authentication info");
        if (!(authInfo.get("AuthenticationType") instanceof Long type) || type != AUTH_FULL) {
            throw new IllegalArgumentException("Full online Bedrock authentication is required");
        }

        if (authInfo.containsKey("Token") && !(authInfo.get("Token") instanceof String)) {
            throw new IllegalArgumentException("Invalid Bedrock token type");
        }
        String token = optionalString(authInfo, "Token");
        String certificate = optionalString(authInfo, "Certificate");

        IdentityClaims identityClaims;
        if (!token.isEmpty()) {
            identityClaims = validateOnlineToken(token);
        } else if (!certificate.isEmpty()) {
            identityClaims = validateLegacyCertificate(certificate);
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
                true
        );
    }

    private IdentityClaims validateOnlineToken(String token) throws Exception {
        JsonWebSignature signature = new JsonWebSignature();
        signature.setCompactSerialization(token);
        if (!AlgorithmIdentifiers.RSA_USING_SHA256.equals(signature.getAlgorithmHeaderValue())) {
            throw new IllegalArgumentException("Online multiplayer tokens require RS256");
        }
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

    private IdentityClaims validateLegacyCertificate(String certificateJson) throws Exception {
        Map<String, Object> certificate = parseJsonObject(certificateJson, "certificate chain");
        Object chainValue = certificate.get("chain");
        if (!(chainValue instanceof List<?> chain) || chain.isEmpty()) {
            throw new IllegalArgumentException("Certificate does not contain a JWT chain");
        }

        if (chain.size() != 3) {
            throw new IllegalArgumentException("Unexpected Bedrock certificate chain length " + chain.size());
        }

        long now = clock.instant().getEpochSecond();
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
            if (index == 1 && !currentKey.equals(certificateAuthority)) {
                throw new IllegalArgumentException("Bedrock certificate chain is not signed by Mojang");
            }

            payload = parseJsonObject(signature.getUnverifiedPayload(), "identity JWT");
            if (!(payload.get("exp") instanceof Long expiry) || expiry <= now) {
                throw new IllegalArgumentException("Missing, invalid or expired certificate at entry " + index);
            }
            if (payload.containsKey("nbf") && (!(payload.get("nbf") instanceof Long start) || start > now)) {
                throw new IllegalArgumentException("Invalid or premature certificate at entry " + index);
            }
            currentKey = parseEcKey(requireString(payload, "identityPublicKey"));
        }

        return legacyIdentityClaims(payload);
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
            onlineTokenConsumer = onlineVerifier(issuer, resolver);
            return onlineTokenConsumer;
        }
    }

    private static JwtConsumer onlineVerifier(String issuer, VerificationKeyResolver resolver) {
        return new JwtConsumerBuilder()
                .setJwsAlgorithmConstraints(ConstraintType.PERMIT, AlgorithmIdentifiers.RSA_USING_SHA256)
                .setVerificationKeyResolver(resolver)
                .setRequireExpirationTime()
                .setRequireSubject()
                .setExpectedAudience(true, MULTIPLAYER_AUDIENCE)
                .setExpectedIssuer(issuer)
                .build();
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
}
