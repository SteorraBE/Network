package com.jaiden.steorra.core.network.bedrock.crypto;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

public final class BedrockEncryption {
    private static final int TRAILER_SIZE = 8;

    private final SecretKey key;
    private final Cipher encryptCipher;
    private final Cipher decryptCipher;
    private long sendCounter;
    private long receiveCounter;

    public BedrockEncryption(SecretKey key) {
        this.key = key;
        this.encryptCipher = createCipher(Cipher.ENCRYPT_MODE, key);
        this.decryptCipher = createCipher(Cipher.DECRYPT_MODE, key);
    }

    public byte[] encrypt(byte[] plaintext) {
        byte[] trailer = generateTrailer(sendCounter++, plaintext);
        byte[] framed = Arrays.copyOf(plaintext, plaintext.length + TRAILER_SIZE);
        System.arraycopy(trailer, 0, framed, plaintext.length, TRAILER_SIZE);
        byte[] encrypted = encryptCipher.update(framed);
        if (encrypted == null || encrypted.length != framed.length) {
            throw new IllegalStateException("Bedrock AES-CTR encryption produced an unexpected length");
        }
        return encrypted;
    }

    public byte[] decrypt(byte[] encrypted) {
        byte[] framed = decryptCipher.update(encrypted);
        if (framed == null || framed.length < TRAILER_SIZE) {
            throw new IllegalArgumentException("Encrypted Bedrock batch is too short");
        }

        int bodyLength = framed.length - TRAILER_SIZE;
        byte[] body = Arrays.copyOf(framed, bodyLength);
        byte[] actualTrailer = Arrays.copyOfRange(framed, bodyLength, framed.length);
        byte[] expectedTrailer = generateTrailer(receiveCounter, body);
        if (!MessageDigest.isEqual(actualTrailer, expectedTrailer)) {
            throw new IllegalArgumentException("Invalid Bedrock encryption trailer at counter " + receiveCounter);
        }
        receiveCounter++;
        return body;
    }

    private byte[] generateTrailer(long counter, byte[] plaintext) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] counterBytes = ByteBuffer.allocate(Long.BYTES)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .putLong(counter)
                    .array();
            digest.update(counterBytes);
            digest.update(plaintext);
            digest.update(key.getEncoded());
            return Arrays.copyOf(digest.digest(), TRAILER_SIZE);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Java runtime does not support SHA-256", exception);
        }
    }

    private static Cipher createCipher(int mode, SecretKey key) {
        try {
            byte[] iv = new byte[16];
            byte[] keyBytes = key.getEncoded();
            System.arraycopy(keyBytes, 0, iv, 0, 12);
            iv[15] = 2;

            Cipher cipher = Cipher.getInstance("AES/CTR/NoPadding");
            cipher.init(mode, key, new IvParameterSpec(iv));
            return cipher;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Java runtime does not support Bedrock AES-CTR encryption", exception);
        }
    }
}
