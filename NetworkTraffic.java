package com.jaiden.steorra.core.network;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class NetworkTraffic {
    public record Snapshot(long receivedBytes, long sentBytes, long receivedBatches, long sentBatches,
                           long incomingRate, long outgoingRate) {
        public String summary() {
            return String.format(Locale.ROOT,
                    "Bedrock in %.1f KiB/s, out %.1f KiB/s | Total in %d B (%d batches), out %d B (%d batches)",
                    incomingRate / 1024.0, outgoingRate / 1024.0, receivedBytes, receivedBatches, sentBytes, sentBatches);
        }
    }

    private long received, sent, receivedBatches, sentBatches;
    private long currentSecond = Long.MIN_VALUE;
    private long incoming, outgoing, previousIn, previousOut;

    private void advance(long now) {
        long second = TimeUnit.NANOSECONDS.toSeconds(now);
        if (second <= currentSecond) return;
        previousIn = second == currentSecond + 1 ? incoming : 0;
        previousOut = second == currentSecond + 1 ? outgoing : 0;
        currentSecond = second;
        incoming = outgoing = 0;
    }

    public synchronized void receive(int bytes, long now) {
        advance(now);
        incoming += bytes;
        received += bytes;
        receivedBatches++;
    }

    public synchronized void send(int bytes, long now) {
        advance(now);
        outgoing += bytes;
        sent += bytes;
        sentBatches++;
    }

    public synchronized Snapshot snapshot(long now) {
        advance(now);
        return new Snapshot(received, sent, receivedBatches, sentBatches, previousIn, previousOut);
    }
}
