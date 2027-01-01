package com.jaiden.steorra.core.network;

import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.concurrent.TimeUnit;

final class RakNetCookie {
    private static final long WINDOW = TimeUnit.MILLISECONDS.toNanos(RakNetConstants.HANDSHAKE_TIMEOUT_MILLIS);
    private final Mac mac;

    RakNetCookie() {
        try {
            KeyGenerator keys = KeyGenerator.getInstance("HmacSHA256");
            keys.init(256);
            mac = Mac.getInstance("HmacSHA256");
            mac.init(keys.generateKey());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Cannot initialize RakNet handshake cookies", exception);
        }
    }

    int issue(InetSocketAddress sender, long now) {
        return sign(sender, Math.floorDiv(now, WINDOW));
    }

    boolean valid(InetSocketAddress sender, int cookie, long now) {
        long window = Math.floorDiv(now, WINDOW);
        return cookie == sign(sender, window) || cookie == sign(sender, window - 1);
    }

    private int sign(InetSocketAddress sender, long window) {
        mac.update(sender.getAddress().getAddress());
        mac.update((byte) (sender.getPort() >>> 8));
        mac.update((byte) sender.getPort());
        for (int shift = 56; shift >= 0; shift -= 8) mac.update((byte) (window >>> shift));
        return ByteBuffer.wrap(mac.doFinal()).getInt();
    }
}
