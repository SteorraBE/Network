package com.jaiden.steorra.core.network.bedrock;

import java.io.ByteArrayOutputStream;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class BedrockCompression {
    private static final int MAX_DECOMPRESSED_BATCH = 16 * 1024 * 1024;

    private BedrockCompression() {
    }

    public static byte[] compressZlib(byte[] input) {
        Deflater deflater = new Deflater(6, true);

        try {
            deflater.setInput(input);
            deflater.finish();

            byte[] chunk = new byte[8192];
            ByteArrayOutputStream output = new ByteArrayOutputStream(Math.max(64, input.length / 2));

            while (!deflater.finished()) {
                int written = deflater.deflate(chunk);
                if (written > 0) {
                    output.write(chunk, 0, written);
                    continue;
                }
                if (deflater.needsInput()) {
                    break;
                }
                throw new IllegalArgumentException("Bedrock raw-zlib compressor made no progress");
            }
            return output.toByteArray();
        } finally {
            deflater.end();
        }
    }

    public static byte[] decompressZlib(byte[] input) {
        return decompressZlib(input, 0);
    }

    static byte[] decompressZlib(byte[] input, int offset) {
        Inflater inflater = new Inflater(true);

        try {
            inflater.setInput(input, offset, input.length - offset);
            byte[] chunk = new byte[8192];
            ByteArrayOutputStream output = new ByteArrayOutputStream(
                    Math.min(Math.max(input.length * 4, 64), 1 << 20));

            while (!inflater.finished()) {
                int written;
                try {
                    written = inflater.inflate(chunk);
                } catch (DataFormatException exception) {
                    throw new IllegalArgumentException("Invalid Bedrock raw-zlib batch", exception);
                }

                if (written > 0) {
                    if (output.size() + written > MAX_DECOMPRESSED_BATCH) {
                        throw new IllegalArgumentException("Bedrock batch exceeds decompression limit");
                    }
                    output.write(chunk, 0, written);
                    continue;
                }
                if (inflater.needsDictionary()) {
                    throw new IllegalArgumentException("Bedrock zlib batch unexpectedly requires a dictionary");
                }
                if (inflater.needsInput()) {
                    if (!inflater.finished()) {
                        throw new IllegalArgumentException("Truncated Bedrock raw-zlib batch");
                    }
                    break;
                }
                throw new IllegalArgumentException("Bedrock raw-zlib decompressor made no progress");
            }
            if (inflater.getRemaining() != 0) throw new IllegalArgumentException("Trailing compressed batch data");
            return output.toByteArray();
        } finally {
            inflater.end();
        }
    }
}
