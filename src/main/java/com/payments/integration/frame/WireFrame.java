/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.util.Arrays;
import java.util.Objects;

public final class WireFrame {

    public static int MIN_LENGTH = 1;
    public static int MAX_LENGTH = 4096;

    private final byte[] payload;

    public WireFrame(byte[] payload) {
        Objects.requireNonNull(payload, "Payload must not be null");
        if (payload.length < MIN_LENGTH || payload.length > MAX_LENGTH) {
            throw new IllegalArgumentException(
                "Payload size must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " bytes, got " + payload.length
            );
        }
        this.payload = Arrays.copyOf(payload, payload.length);
    }

    public int size() {
        return payload.length;
    }

    public byte[] payload() {
        return Arrays.copyOf(payload, payload.length);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WireFrame other)) return false;
        return Arrays.equals(payload, other.payload);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(payload);
    }
}
