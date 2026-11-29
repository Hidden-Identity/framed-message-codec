/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.server;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

public class Utf8FileSink implements AutoCloseable {

    private final BufferedWriter writer;

    public Utf8FileSink(Path outputFile) throws IOException {
        Objects.requireNonNull(outputFile, "outputFile must not be null");
        Path parent = outputFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        this.writer = Files.newBufferedWriter(
                outputFile,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    public synchronized void appendLine(String message) throws IOException {
        Objects.requireNonNull(message, "message must not be null");
        writer.write(message);
        writer.newLine();
        writer.flush();
    }

    @Override
    public void close() throws IOException {
        writer.close();
    }
}
