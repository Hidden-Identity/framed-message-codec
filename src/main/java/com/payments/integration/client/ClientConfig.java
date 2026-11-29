/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.client;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

public record ClientConfig(String host, int port, Path inputFile) {

    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 9000;

    public ClientConfig {
        Objects.requireNonNull(host, "host must not be null");
        if (host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535, got " + port);
        }
        Objects.requireNonNull(inputFile, "inputFile must not be null");
    }

    public static ClientConfig fromArgs(String[] args) {
        String host = envOrDefault("CLIENT_HOST", DEFAULT_HOST);
        int port = parsePort(envOrDefault("CLIENT_PORT", String.valueOf(DEFAULT_PORT)));
        String inputPath = System.getenv("CLIENT_INPUT");

        int positionalIndex = 0;
        String[] positional = new String[3];

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--host" -> {
                    requireValue(args, ++i, "--host");
                    host = args[i];
                }
                case "--port" -> {
                    requireValue(args, ++i, "--port");
                    port = parsePort(args[i]);
                }
                case "--input" -> {
                    requireValue(args, ++i, "--input");
                    inputPath = args[i];
                }
                default -> {
                    if (arg.startsWith("--")) {
                        throw new IllegalArgumentException("Unknown option: " + arg);
                    }
                    if (positionalIndex >= positional.length) {
                        throw new IllegalArgumentException("Too many positional arguments; expected [host] [port] <input-file>");
                    }
                    positional[positionalIndex++] = arg;
                }
            }
        }

        if (positionalIndex == 1) {
            inputPath = positional[0];
        } else if (positionalIndex == 2) {
            host = positional[0];
            port = parsePort(positional[1]);
        } else if (positionalIndex == 3) {
            host = positional[0];
            port = parsePort(positional[1]);
            inputPath = positional[2];
        }

        if (inputPath == null || inputPath.isBlank()) {
            throw new IllegalArgumentException(
                    "Input file is required via --input <path>, CLIENT_INPUT, or positional argument"
            );
        }

        return new ClientConfig(host, port, Paths.get(inputPath));
    }

    private static void requireValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
    }

    private static int parsePort(String rawPort) {
        try {
            return Integer.parseInt(rawPort.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid port number: " + rawPort, ex);
        }
    }

    private static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
