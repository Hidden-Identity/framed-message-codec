/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.frame;

import java.util.Arrays;

public final class WireFrame {

    private final byte[] payload;

    public WireFrame(byte[] payload) {
        this.payload = Arrays.copyOf(payload, payload.length);
    }

    public int size() {
        return payload.length;
    }

    public byte[] payload() {
        return Arrays.copyOf(payload, payload.length);
    }
}
