package com.jaiden.steorra.core.network.bedrock.crypto;

import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwx.HeaderParameterNames;
import org.jose4j.lang.JoseException;

import javax.crypto.KeyAgreement;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

public final class BedrockCrypto {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private BedrockCrypto() {
    }

    public static KeyPair createServerKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp384r1"), SECURE_RANDOM);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException | InvalidAlgorithmParameterException exception) {
            throw new IllegalStateException("Java runtime does not support Bedrock P-384 encryption", exception);
        }
    }

    public static byte[] createSalt() {
        byte[] salt = new byte[16];
        SECURE_RANDOM.nextBytes(salt);
        return salt;
    }

    public static SecretKey deriveSecretKey(PrivateKey localPrivateKey, PublicKey remotePublicKey, byte[] salt)
            throws InvalidKeyException {
        try {
            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(localPrivateKey);
            agreement.doPhase(remotePublicKey, true);
            byte[] sharedSecret = agreement.generateSecret();

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            digest.update(sharedSecret);
            return new SecretKeySpec(digest.digest(), "AES");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Java runtime does not support Bedrock ECDH/SHA-256", exception);
        }
    }

    public static String createHandshakeJwt(KeyPair serverKeyPair, byte[] salt) throws JoseException {
        JsonWebSignature signature = new JsonWebSignature();
        signature.setAlgorithmHeaderValue(AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384);
        signature.setHeader(
                HeaderParameterNames.X509_URL,
                Base64.getEncoder().encodeToString(serverKeyPair.getPublic().getEncoded())
        );
        signature.setKey(serverKeyPair.getPrivate());

        JwtClaims claims = new JwtClaims();
        claims.setClaim("salt", Base64.getEncoder().encodeToString(salt));
        signature.setPayload(claims.toJson());
        return signature.getCompactSerialization();
    }
}
