/**
 * @author Luka Baturić
 * @date 29/11/2026
 */

package com.payments.integration.server;

import com.payments.integration.db.MessageStore;
import com.payments.integration.db.SqliteMessageStore;
import com.payments.integration.frame.FrameException;
import com.payments.integration.frame.FrameReader;
import com.payments.integration.frame.IsoDecoder;
import com.payments.integration.frame.WireFrame;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class FramedTcpServer implements AutoCloseable {

    private final ServerConfig config;
    private final FrameReader reader;
    private final IsoDecoder decoder;
    private final Utf8FileSink fileSink;
    private final MessageStore messageStore;
    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile ServerSocket serverSocket;

    public FramedTcpServer(ServerConfig config) throws IOException {
        this(
            config,
            new FrameReader(),
            new IsoDecoder(),
            new Utf8FileSink(config.outputFile()),
            new SqliteMessageStore(config.dbFile())
        );
    }

    public FramedTcpServer(
            ServerConfig config,
            FrameReader reader,
            IsoDecoder decoder,
            Utf8FileSink fileSink,
            MessageStore messageStore
    ) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
        this.decoder = Objects.requireNonNull(decoder, "decoder must not be null");
        this.fileSink = Objects.requireNonNull(fileSink, "fileSink must not be null");
        this.messageStore = Objects.requireNonNull(messageStore, "messageStore must not be null");
    }

    public int boundPort() {
        ServerSocket socket = this.serverSocket;
        return (socket != null && socket.isBound() && !socket.isClosed()) ? socket.getLocalPort() : -1;
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }

        try {
            messageStore.initialize();
        } catch (SQLException exception) {
            running.set(false);
            throw new IOException("Failed to initialize database schema: " + exception.getMessage(), exception);
        }

        try (ServerSocket listener = new ServerSocket(config.port())) {
            this.serverSocket = listener;
            System.out.println(
                "Server listening on port " + listener.getLocalPort()
                    + ", writing UTF-8 output to " + config.outputFile()
                    + " and SQLite DB " + config.dbFile());

            while (running.get()) {
                try {
                    Socket clientSocket = listener.accept();
                    handleClient(clientSocket, fileSink, messageStore);
                } catch (SocketException exception) {
                    if (!running.get()) {
                        break;
                    }
                    System.err.println("Socket error accepting client connection: " + exception.getMessage());
                }
            }
        } finally {
            this.serverSocket = null;
            running.set(false);
        }
    }

    private void handleClient(Socket clientSocket, Utf8FileSink sink, MessageStore store) {
        String peer = clientSocket.getRemoteSocketAddress().toString();
        int framesReceived = 0;

        try (Socket socket = clientSocket;
             InputStream in = new BufferedInputStream(socket.getInputStream())) {

            while (running.get()) {
                Optional<WireFrame> frameOpt;
                try {
                    frameOpt = reader.nextFrame(in);
                } catch (FrameException exception) {
                    System.err.println(
                        "Invalid frame from " + peer + " after " + framesReceived + " frame(s): " + exception.getMessage()
                    );
                    break;
                }

                if (frameOpt.isEmpty()) {
                    break;
                }

                String decoded;
                try {
                    decoded = decoder.decode(frameOpt.get().payload());
                } catch (FrameException exception) {
                    System.err.println(
                        "Encoding error on frame #" + (framesReceived + 1) + " from " + peer + ": " + exception.getMessage()
                    );
                    break;
                }

                sink.appendLine(decoded);
                try {
                    store.recordMessage(decoded);
                } catch (SQLException exception) {
                    System.err.println("Database persistence error on frame #" + (framesReceived + 1)
                            + " from " + peer + ": " + exception.getMessage());
                    exception.printStackTrace(System.err);
                    break;
                }
                framesReceived++;
            }
        } catch (IOException exception) {
            System.err.println(
                "I/O error while reading from " + peer + " after " + framesReceived + " frame(s): " + exception.getMessage()
            );
        }
    }

    @Override
    public synchronized void close() throws IOException {
        running.set(false);
        ServerSocket socket = this.serverSocket;
        this.serverSocket = null;
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
        IOException sinkFailure = null;
        try {
            fileSink.close();
        } catch (IOException exception) {
            sinkFailure = exception;
        }
        try {
            messageStore.close();
        } catch (SQLException exception) {
            if (sinkFailure != null) {
                sinkFailure.addSuppressed(exception);
                throw sinkFailure;
            }
            throw new IOException("Failed to close message store", exception);
        }
        if (sinkFailure != null) {
            throw sinkFailure;
        }
    }

    public static void main(String[] args) {
        try {
            ServerConfig config = ServerConfig.fromArgs(args);
            try (FramedTcpServer server = new FramedTcpServer(config)) {
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        server.close();
                    } catch (IOException ignored) {
                    }
                }));
                server.start();
            }
        } catch (IllegalArgumentException | IOException exception) {
            System.err.println("Server failed: " + exception.getMessage());
            System.exit(1);
        }
    }
}
