# Framed Message Codec (`framed-message-codec`)

A Java 21 TCP payment message ingestion service and client built around length-prefixed framing (`2`-byte big-endian payload length), `ISO-8859-2` wire payloads, UTF-8 line logging, and SQLite persistence via JDBC.

## Architecture Overview

- **`FramedTcpServer`** (`com.payments.integration.server.FramedTcpServer`): Binds a `ServerSocket`, initializes `SqliteMessageStore` from `/schema.sql`, reads length-prefixed frames with `FrameReader`, decodes payloads using `IsoDecoder`, appends lines to `Utf8FileSink`, and records messages into `SqliteMessageStore`.
- **`FramedTcpClient`** (`com.payments.integration.client.FramedTcpClient`): Connects over TCP to the configured host and port, reads a binary frame stream file, writes each frame with `FrameWriter`, and flushes the socket stream.
- **`FrameReader` / `FrameWriter` / `WireFrame` / `IsoDecoder`**: Enforces frame bounds (`1` to `4096` bytes), big-endian 2-byte length headers, and strict `ISO-8859-2` decoding/encoding.
- **`Utf8FileSink`** (`com.payments.integration.server.Utf8FileSink`): Appends decoded lines in `UTF-8` (`CREATE, APPEND`) with `BufferedWriter` and flushes each line.
- **`SqliteMessageStore` / `ParsedMessage`** (`com.payments.integration.db`): Persists raw and parsed pipe-delimited messages (`TYPE|ID|AMOUNT|CURRENCY`) into SQLite (`received_messages`) with `synchronized` connection access.

## Prerequisites

- **Java 21** (`JAVA_HOME` pointing to a JDK 21 installation)
- **Apache Maven 3.9+** (or Maven Wrapper if present in your workspace)

## Build & Test Commands

Compile the project:

```bash
mvn test-compile
```

Package the application:

```bash
mvn package
```

Run the full test suite (including `EndToEndIntegrationTest`):

```bash
mvn test
```

Run only `EndToEndIntegrationTest` or a single test method:

```bash
mvn test -Dtest=EndToEndIntegrationTest
mvn test -Dtest=EndToEndIntegrationTest#streamsCroatianSamplePreservingDiacriticsAcrossUtf8AndSqlite
```

## Running the Server and Client

### Server (`com.payments.integration.server.FramedTcpServer`)

Run via `mvn exec:java` (if configured in `pom.xml`) or directly from `target/classes` and `target/dependency/*` (after running `mvn dependency:copy-dependencies` if needed):

```bash
java -cp "target/classes;target/dependency/*" com.payments.integration.server.FramedTcpServer --port 9000 --output received-messages.utf8.txt --db received-messages.db
```

*(On Linux/macOS, use `:` instead of `;` in `-cp`.)*

Positional arguments are also supported in order `[port] [output-file] [db-file]`:

```bash
java -cp "target/classes;target/dependency/*" com.payments.integration.server.FramedTcpServer 9000 received-messages.utf8.txt received-messages.db
```

### Client (`com.payments.integration.client.FramedTcpClient`)

If `FramedTcpClient` has a `main` method using `ClientConfig.fromArgs(args)`, pass an input file path via `--input`, positional argument, or `CLIENT_INPUT`:

```bash
java -cp "target/classes;target/dependency/*" com.payments.integration.client.FramedTcpClient --host 127.0.0.1 --port 9000 --input src/test/resources/sample-input-hr.bin
```

*(Note: Verify `FramedTcpClient.main` in your codebase before running standalone CLI commands; `EndToEndIntegrationTest` invokes `FramedTcpClient.sendFile(ClientConfig)` directly.)*

## Configuration

### Server Configuration (`ServerConfig`)

Precedence order (highest to lowest): **CLI flags** (`--port`, `--output`, `--db`) -> **positional arguments** (`[port] [output-file] [db-file]`) -> **environment variables** -> **defaults**.

| Option / Env Var | CLI Flag | Positional Index | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `SERVER_PORT` | `--port <1..65535>` | `0` (`args[0]`) | `9000` | TCP port the server binds to |
| `SERVER_OUTPUT` | `--output <path>` | `1` (`args[1]`) | `received-messages.utf8.txt` | Output file path for UTF-8 lines |
| `SERVER_DB` | `--db <path>` | `2` (`args[2]`) | `received-messages.db` | SQLite database file path |

### Client Configuration (`ClientConfig`)

Precedence order: **CLI flags** (`--host`, `--port`, `--input`) -> **positional arguments** -> **environment variables** (`CLIENT_HOST`, `CLIENT_PORT`, `CLIENT_INPUT`) -> **defaults** (`127.0.0.1`, `9000`). `--input`, `CLIENT_INPUT`, or a positional input path is required.

| Option / Env Var | CLI Flag | Default | Description |
| :--- | :--- | :--- | :--- |
| `CLIENT_HOST` | `--host <host>` | `127.0.0.1` | Target server hostname or IP |
| `CLIENT_PORT` | `--port <1..65535>` | `9000` | Target server TCP port |
| `CLIENT_INPUT` | `--input <path>` | *(required)* | Path to binary framed input file |