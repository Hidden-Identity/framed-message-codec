/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.server;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

import com.payments.integration.config.Util;

public record ServerConfig(int port, Path outputFile) {

    public static final int DEFAULT_PORT = 9000;
    public static final String DEFAULT_OUTPUT = "received-messages.utf8.txt";

    public ServerConfig {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535, got " + port);
        }
        Objects.requireNonNull(outputFile, "outputFile must not be null");
    }

    public static ServerConfig fromArgs(String[] args) {
        int port = Util.parsePort(Util.envOrDefault("SERVER_PORT", String.valueOf(DEFAULT_PORT)));
        String output = Util.envOrDefault("SERVER_OUTPUT", DEFAULT_OUTPUT);

        int positionalIndex = 0;
        String[] positional = new String[2];

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--port" -> {
                    Util.requireValue(args, ++i, "--port");
                    port = Util.parsePort(args[i]);
                }
                case "--output" -> {
                    Util.requireValue(args, ++i, "--output");
                    output = args[i];
                }
                default -> {
                    if (arg.startsWith("--")) {
                        throw new IllegalArgumentException("Unknown option: " + arg);
                    }
                    if (positionalIndex >= positional.length) {
                        throw new IllegalArgumentException("Too many positional arguments; expected [port] [output-file]");
                    }
                    positional[positionalIndex++] = arg;
                }
            }
        }

        if (positionalIndex == 1) {
            port = Util.parsePort(positional[0]);
        } else if (positionalIndex == 2) {
            port = Util.parsePort(positional[0]);
            output = positional[1];
        }

        if (output.isBlank()) {
            throw new IllegalArgumentException("Output file path must not be blank");
        }

        return new ServerConfig(port, Paths.get(output));
    }
}
