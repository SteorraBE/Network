package com.jaiden.steorra.core.network;

import java.util.concurrent.ThreadLocalRandom;

public final class RakNetInfo {
    private RakNetInfo() {}

    public static final long SERVER_GUID = ThreadLocalRandom.current().nextLong(Long.MAX_VALUE);
    private static final long START_NANOS = System.nanoTime();

    public static long timeMillis() {
        return (System.nanoTime() - START_NANOS) / 1_000_000L;
    }

    public static String advertisement(String motd, int protocol, String version, int online, int max,
                                       String level, String gamemode, int portV4, int portV6) {
        return "MCPE;" + motd + ";" + protocol + ";" + version + ";" +
               online + ";" + max + ";" + SERVER_GUID + ";" +
               level + ";" + gamemode + ";1;" + portV4 + ";" + portV6 + ";";
    }
}
