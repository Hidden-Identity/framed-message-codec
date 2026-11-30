/**
 * @author Luka Baturić
 * @date 30/11/2026
 */

package com.payments.integration;

import com.payments.integration.client.ClientConfig;
import com.payments.integration.client.ClientException;
import com.payments.integration.client.FramedTcpClient;
import com.payments.integration.server.FramedTcpServer;
import com.payments.integration.server.ServerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EndToEndIntegrationTest {

    private FramedTcpServer server;
    private ExecutorService serverExecutor;

    @AfterEach
    void tearDown() throws Exception {
        stopServer();
    }

    @Test
    void streamsAsciiSampleEndToEndToUtf8FileAndSqlite(@TempDir Path tempDir) throws Exception {
        Path sampleBin = resolveSampleResource("sample-input-ascii.bin");
        Path outputFile = tempDir.resolve("ascii-out.utf8.txt");
        Path dbFile = tempDir.resolve("ascii.db");

        int port = startServer(outputFile, dbFile);
        FramedTcpClient client = new FramedTcpClient();
        int sent = client.sendFile(new ClientConfig("127.0.0.1", port, sampleBin));

        assertEquals(3, sent);
        awaitLineCount(outputFile, 3);
        stopServer();

        assertTrue(Files.exists(outputFile));
        List<String> lines = Files.readAllLines(outputFile, StandardCharsets.UTF_8);
        assertEquals(3, lines.size());
        assertEquals("END", lines.get(2));

        List<DbRow> rows = readRows(dbFile);
        assertEquals(3, rows.size());

        DbRow first = rows.getFirst();
        assertEquals(lines.getFirst(), first.rawMessage());
        assertNotNull(first.txType());
        assertFalse(first.txType().isBlank());
        assertNotNull(first.txId());
        assertFalse(first.txId().isBlank());
        assertNotNull(first.amount());
        assertNotNull(first.currency());
        assertNotNull(first.receivedAt());

        DbRow controlRow = rows.get(2);
        assertEquals("END", controlRow.rawMessage());
        assertNull(controlRow.txType());
        assertNull(controlRow.txId());
        assertNull(controlRow.amount());
        assertNull(controlRow.currency());
        assertNotNull(controlRow.receivedAt());
    }

    @Test
    void streamsCroatianSamplePreservingDiacriticsAcrossUtf8AndSqlite(@TempDir Path tempDir) throws Exception {
        Path sampleBin = resolveSampleResource("sample-input-hr.bin");
        Path outputFile = tempDir.resolve("hr-out.utf8.txt");
        Path dbFile = tempDir.resolve("hr.db");

        int port = startServer(outputFile, dbFile);
        FramedTcpClient client = new FramedTcpClient();
        int sent = client.sendFile(new ClientConfig("127.0.0.1", port, sampleBin));

        assertEquals(3, sent);
        awaitLineCount(outputFile, 3);
        stopServer();

        List<String> lines = Files.readAllLines(outputFile, StandardCharsets.UTF_8);
        assertEquals(List.of("UPLATA|ČĆŽŠĐ|100.50|HRK", "STORNO|žćčšđ|42.00|EUR", "KRAJ"), lines);

        List<DbRow> rows = readRows(dbFile);
        assertEquals(3, rows.size());

        assertEquals("UPLATA|ČĆŽŠĐ|100.50|HRK", rows.getFirst().rawMessage());
        assertEquals("UPLATA", rows.getFirst().txType());
        assertEquals("ČĆŽŠĐ", rows.getFirst().txId());
        assertEquals(0, rows.get(0).amount().compareTo(new java.math.BigDecimal("100.50")));
        assertEquals("HRK", rows.get(0).currency());

        assertEquals("STORNO|žćčšđ|42.00|EUR", rows.get(1).rawMessage());
        assertEquals("STORNO", rows.get(1).txType());
        assertEquals("žćčšđ", rows.get(1).txId());
        assertEquals(0, rows.get(1).amount().compareTo(new java.math.BigDecimal("42.00")));
        assertEquals("EUR", rows.get(1).currency());

        assertEquals("KRAJ", rows.get(2).rawMessage());
        assertNull(rows.get(2).txType());
        assertNull(rows.get(2).amount());
    }

    @Test
    void rejectsTruncatedAndOversizedFramesWithoutCrashingServer(@TempDir Path tempDir) throws Exception {
        Path outputFile = tempDir.resolve("bad-out.utf8.txt");
        Path dbFile = tempDir.resolve("bad.db");

        int port = startServer(outputFile, dbFile);
        FramedTcpClient client = new FramedTcpClient();

        Path truncatedHeader = tempDir.resolve("truncated-len.bin");
        Files.write(truncatedHeader, new byte[]{0x00});
        assertThrows(ClientException.class, () -> client.sendFile(new ClientConfig("127.0.0.1", port, truncatedHeader)));

        Path zeroLengthFrame = tempDir.resolve("zero-len.bin");
        Files.write(zeroLengthFrame, new byte[]{0x00, 0x00});
        assertThrows(ClientException.class, () -> client.sendFile(new ClientConfig("127.0.0.1", port, zeroLengthFrame)));

        Path validSample = resolveSampleResource("sample-input-hr.bin");
        int sentAfterErrors = client.sendFile(new ClientConfig("127.0.0.1", port, validSample));
        assertEquals(3, sentAfterErrors);
        awaitLineCount(outputFile, 3);
        stopServer();

        List<String> lines = Files.readAllLines(outputFile, StandardCharsets.UTF_8);
        assertEquals(3, lines.size());
        assertEquals("UPLATA|ČĆŽŠĐ|100.50|HRK", lines.getFirst());
    }

    private int startServer(Path outputFile, Path dbFile) throws Exception {
        int freePort = findFreePort();
        ServerConfig config = new ServerConfig(freePort, outputFile, dbFile);
        this.server = new FramedTcpServer(config);
        AtomicReference<Throwable> startupError = new AtomicReference<>();

        this.serverExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "integration-tcp-server");
            t.setDaemon(true);
            return t;
        });

        serverExecutor.submit(() -> {
            try {
                server.start();
            } catch (Throwable t) {
                if (server != null) {
                    startupError.compareAndSet(null, t);
                }
            }
        });

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Throwable err = startupError.get();
            if (err != null) {
                throw new IllegalStateException("Server failed during startup: " + err.getMessage(), err);
            }
            if (server.boundPort() == freePort) {
                return freePort;
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
        throw new IllegalStateException("Server did not start listening on port " + freePort);
    }

    private void stopServer() throws Exception {
        if (server != null) {
            server.close();
            server = null;
        }
        if (serverExecutor != null) {
            serverExecutor.shutdownNow();
            if (!serverExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Server executor did not terminate within timeout");
            }
            serverExecutor = null;
        }
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static Path resolveSampleResource(String fileName) throws IOException {
        Path direct = Path.of("src/test/resources").resolve(fileName);
        if (Files.exists(direct)) {
            return direct;
        }
        try (InputStream in = EndToEndIntegrationTest.class.getResourceAsStream("/" + fileName)) {
            if (in == null) {
                throw new IOException("Sample resource not found: " + fileName);
            }
            Path temp = Files.createTempFile("sample-", "-" + fileName);
            Files.write(temp, in.readAllBytes());
            temp.toFile().deleteOnExit();
            return temp;
        }
    }

    private static List<DbRow> readRows(Path dbFile) throws Exception {
        String url = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        List<DbRow> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("""
                     SELECT raw_message, tx_type, tx_id, amount, currency, received_at
                     FROM received_messages
                     ORDER BY id ASC
                     """)) {
            while (rs.next()) {
                rows.add(new DbRow(
                        rs.getString("raw_message"),
                        rs.getString("tx_type"),
                        rs.getString("tx_id"),
                        rs.getBigDecimal("amount"),
                        rs.getString("currency"),
                        rs.getString("received_at")
                ));
            }
        }
        return rows;
    }

    private static void awaitLineCount(Path file, int expectedLines) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (Files.exists(file)) {
                List<String> current = Files.readAllLines(file, StandardCharsets.UTF_8);
                if (current.size() >= expectedLines) {
                    return;
                }
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
    }

    private record DbRow(
            String rawMessage,
            String txType,
            String txId,
            java.math.BigDecimal amount,
            String currency,
            String receivedAt
    ) {
    }
}
