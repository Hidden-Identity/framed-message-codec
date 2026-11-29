/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.client;

import com.payments.integration.frame.FrameException;
import com.payments.integration.frame.FrameReader;
import com.payments.integration.frame.FrameWriter;
import com.payments.integration.frame.WireFrame;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

public class FramedTcpClient {

    private static final int CONNECT_TIMEOUT_MS = 5_000;

    private final FrameReader reader;
    private final FrameWriter writer;

    public FramedTcpClient() {
        this(new FrameReader(), new FrameWriter());
    }

    public FramedTcpClient(FrameReader reader, FrameWriter writer) {
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
    }

    public int sendFile(ClientConfig config) throws ClientException {
        Objects.requireNonNull(config, "config must not be null");
        Path inputFile = config.inputFile();

        if (!Files.exists(inputFile)) {
            throw new ClientException("Input file does not exist: " + inputFile);
        }
        if (!Files.isRegularFile(inputFile)) {
            throw new ClientException("Input path is not a regular file: " + inputFile);
        }

        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(config.host(), config.port()), CONNECT_TIMEOUT_MS);
        } catch (IOException exception) {
            throw new ClientException(
                    "Failed to connect to TCP server at " + config.host() + ":" + config.port() + " (" + exception.getMessage() + ")",
                    exception
            );
        }

        try (Socket connectedSocket = socket;
             InputStream fileIn = new BufferedInputStream(Files.newInputStream(inputFile));
             OutputStream socketOut = new BufferedOutputStream(connectedSocket.getOutputStream())) {

            int sentCount = 0;
            while (true) {
                Optional<WireFrame> next;
                try {
                    next = reader.nextFrame(fileIn);
                } catch (FrameException exception) {
                    throw new ClientException(
                            "Malformed or truncated frame in '" + inputFile + "' after " + sentCount + " frame(s): " + exception.getMessage(),
                            exception
                    );
                } catch (IOException exception) {
                    throw new ClientException(
                            "I/O error reading input file '" + inputFile + "' after " + sentCount + " frame(s)",
                            exception
                    );
                }

                if (next.isEmpty()) {
                    break;
                }

                try {
                    writer.write(socketOut, next.get());
                    socketOut.flush();
                } catch (IOException exception) {
                    throw new ClientException(
                            "Failed sending frame #" + (sentCount + 1) + " to " + config.host() + ":" + config.port(),
                            exception
                    );
                }

                sentCount++;
            }

            return sentCount;
        } catch (IOException exception) {
            throw new ClientException(
                    "Error closing client resources while communicating with " + config.host() + ":" + config.port(),
                    exception
            );
        }
    }

    public static void main(String[] args) {
        try {
            ClientConfig config = ClientConfig.fromArgs(args);
            FramedTcpClient client = new FramedTcpClient();
            int sent = client.sendFile(config);
            System.out.println("Sent " + sent + " frame(s) from " + config.inputFile() + " to " + config.host() + ":" + config.port());
        } catch (IllegalArgumentException | ClientException exception) {
            System.err.println("Client error: " + exception.getMessage());
            System.exit(1);
        }
    }
}
