# Scaling Architecture

The initial release is a single Spring Boot modular monolith backed by PostgreSQL. It favors operational simplicity and low cost over high-throughput distributed processing: files are processed synchronously, records commit independently, and search uses offset pagination.

At five million records per tenant, first profile queries and ingestion, then add composite tenant-first indexes for every filter and measured partial indexes for open gaps. Use keyset pagination on stable `(priority, mbr_id)` or `(created_at, id)` cursors for deep scans. Consider tenant-aware hash or range partitioning after measuring skew and operational overhead; keep tenant identifiers in every partition key and constraint.

Replace per-record persistence with validated JDBC batch inserts/upserts, while preserving unique constraints and deterministic fingerprints. For large files, accept and checksum the upload, persist batch state, then publish a durable job to a queue. Workers should process bounded chunks, acknowledge only after database commit, apply backpressure when queue depth or database latency rises, and retry transient failures with bounded exponential delay. Route permanently invalid records to a dead-letter store with minimal non-identifying diagnostics.

Scale stateless API instances horizontally behind a load balancer. Use a bounded connection pool sized against PostgreSQL capacity, and add workers only as database throughput permits. Monitor queue lag, pool saturation, transaction retries, ingestion rates, tenant-level latency, and query plans; use slow-query logging and tracing to identify regressions before adding indexes or denormalized read models. Preserve tenant scoping in jobs, cache keys, metrics labels, and partition routing.

Kafka or another durable queue, asynchronous workers, partitioning, keyset cursors, and specialized read models are intentionally deferred until traffic and operational needs justify their cost.
