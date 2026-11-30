# Design Notes: Assumptions & Trade-Offs

## 1. Framing Protocol Assumptions

- **Wire format & bounds:** Frames use a 2-byte big-endian length prefix (`0x0001`–`0x1000`, `1`–`4096` bytes) followed
  by the raw payload. Out-of-range lengths (`0` or `> 4096`) and mid-header or mid-payload EOFs fail with
  `FrameException` (or `ClientException` on the client), while clean EOF at a frame boundary ends the session normally.
- **Sequential clients:** `FramedTcpServer` processes one client connection at a time on its accept loop, trading
  concurrency for simple, deterministic file and database writes.

## 2. `ISO-8859-2` Strictness vs. Replacement Trade-Offs

- **Strict decoding (`CodingErrorAction.REPORT`):** Malformed bytes or unmappable characters throw `FrameException`
  instead of silently replacing characters (`?`/`\uFFFD`), preserving exact Croatian/Central European diacritics (
  `ČĆŽŠĐčćžšđ`) in payments and logs while writing decoded lines to UTF-8.
- **Trade-off:** A single invalid byte aborts frame decoding rather than salvaging partial fields; add a
  quarantine/dead-letter step around `IsoDecoder` if non-conforming frames must be retained rather than dropped.

## 3. Control Messages (`END` / `KRAJ`)

- **Audit trail:** Markers like `END` and `KRAJ` are framed and decoded like regular messages, written to the UTF-8
  sink, and stored in `received_messages` with `raw_message` populated and parsed fields (`tx_type`, `tx_id`, `amount`,
  `currency`) set to `null`.
- **Connection lifetime:** Neither marker closes the server listener or forces client disconnect; connections close on
  EOF or error, leaving the server ready for later clients/batches.

## 4. SQLite vs. Production RDBMS

- **Fit:** Embedded, zero-server setup and simple JDBC access suit local tools and integration tests.
- **Production trade-offs:** Unlike a dedicated RDBMS (e.g., PostgreSQL), SQLite serializes writes via file/database
  locks (risking `SQLITE_BUSY` under concurrent writers and poor behavior over network filesystems), uses looser/dynamic
  typing rather than strict decimal/schema enforcement, and lacks centralized HA/replication. High-throughput
  multi-writer setups should move to a client-server RDBMS with connection pooling or a dedicated writer queue.