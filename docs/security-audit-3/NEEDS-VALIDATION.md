# LearningPal Security Audit 3 — Needs Validation Leads

These two resource-exhaustion and concurrency items are source-grounded leads whose runtime severity could not be decisively established under the offline single-JVM H2 `test` profile with `FakeLlmClient`.

## LEAD-NV-001 — Unbounded `CompletableFuture.runAsync` PDF/DOCX extraction contention
- **Source Locations:** `TeacherFileService.java:212-214`, `DocumentExtractionService.java:81-118`
- **Claimed Root Cause:** `TeacherFileService.uploadFile` dispatches asynchronous PDFBox/POI text extraction on `ForkJoinPool.commonPool()` via `CompletableFuture.runAsync(...)` without a bounded worker pool or global concurrent-extraction limit.
- **Existing Mitigations Observed:** Per-file `10 MB` cap, `300`-page PDF cap, `50 MB` DOCX uncompressed ceiling, and `20` uploads/hour per-teacher limit.
- **Blocking Gap:** Existing unit/integration tests upload small single files sequentially; multi-teacher parallel 10 MB PDFBox parsing heap pressure was not profiled.
- **Local Validation Plan:** Benchmark 20 concurrent 10 MB 300-page PDF uploads across separate teacher accounts while monitoring `ForkJoinPool.commonPool()` starvation and JVM peak heap; if saturated, replace `runAsync` with a bounded `ThreadPoolExecutor` (`2..4` workers).

## LEAD-NV-002 — Shared global `Semaphore(1)` & `Thread.interrupt()` on stalled HTTP sockets
- **Source Locations:** `AiGenerationWorkerService.java:37,125-150`, `LmStudioClient.java:94-112`
- **Claimed Root Cause:** Both background question drafting jobs and synchronous teacher essay grade suggestions contend on one global `Semaphore(1)` and a single-threaded executor. On synchronous timeout (`executeExclusiveSynchronous`), `finally` calls `future.cancel(true)` and releases `llmSemaphore`. Whether `java.net.http.HttpClient.send(...)` promptly aborts a stalled TCP stream on `Thread.interrupt()` across OS/TLS stacks (rather than leaving a second call queued against the executor) requires live TCP socket fault injection.
- **Blocking Gap:** Automated tests use `FakeLlmClient` in memory instead of real TCP sockets against a stalled LM Studio peer.
- **Local Validation Plan:** Point `LmStudioClient` at a local blackhole `ServerSocket` that accepts TCP connections without sending headers/body, trigger `executeExclusiveSynchronous` timeout, and measure worker thread release latency and subsequent job execution.
