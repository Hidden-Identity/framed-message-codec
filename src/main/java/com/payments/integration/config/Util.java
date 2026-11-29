/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.config;

public final class Util {

    private Util() {}

    public static String requireValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    public static int parsePort(String rawPort) {
        try {
            return Integer.parseInt(rawPort.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid port number: " + rawPort, ex);
        }
    }

    public static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
