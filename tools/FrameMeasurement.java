package com.jaiden.steorra.core.network.raknet;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;

/** Measures frame allocation only. See CLIENT_SUPPORT.md for the comparison procedure. */
final class FrameMeasurement {
    private static final int ITERATIONS = 50_000;
    private static volatile byte[] sink;

    public static void main(String[] args) {
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long id = Thread.currentThread().threadId();
        var bytes = new byte[1200];
        for (int pass = 0; pass < 3; pass++) {
            long start = bean.getThreadAllocatedBytes(id);
            for (int i = 0; i < ITERATIONS; i++) {
                var frame = new RakNetFrame(RakNetReliability.RELIABLE_ORDERED, i, 0, i, 0,
                        false, 0, 0, 0, bytes);
                sink = frame.payload();
            }
            long allocated = bean.getThreadAllocatedBytes(id) - start;
            if (pass == 2) System.out.println("Bytes per frame and payload read = " + allocated / (double) ITERATIONS);
        }
    }
}
