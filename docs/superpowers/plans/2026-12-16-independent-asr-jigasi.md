# Independent ASR Jigasi Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the section 7.1 ASR WebSocket as a selectable alternative to Bailian in Jigasi, converting conference audio to AMR1 PCM frames and feeding final results through the existing transcript lifecycle.

**Architecture:** Keep the `TranscriptionService` abstraction and add an independent streaming implementation selected by the meeting-minutes service plan. Bailian ASR pairs with the existing Bailian-compatible summary/minutes path; meeting-management mode uses independent ASR 7.1 paired with endpoints 7.2/7.3. A single plan is resolved for each new call; existing calls retain their chosen plan. Audio conversion/framing and wire messages receive focused tests, while existing Bailian behavior remains unchanged.

**Tech Stack:** Java, Jigasi `TranscriptionService`, Jetty WebSocket client, JUnit tests, OSGi configuration and Docker property templates.

**Spec:** `docs/superpowers/specs/2026-12-16-independent-asr-ai-provider-design.md` (in cloudmeet-jigasi); wire details: `docs/接口规范-实时语音识别-V1.5.md` §7.1.

## Global Constraints

- The complete service plan is explicitly `BAILIAN` or `MEETING_MANAGEMENT`; ASR cannot be selected independently from its matching summary/minutes provider.
- Default provider remains the current Bailian path; invalid selected-provider configuration fails closed.
- Independent uplink uses `AMR1` + 16-byte header + mono PCM S16LE, with 20 ms frames and 60 ms packet grouping as required by §7.1.
- Header uses little-endian numeric fields: `abs_sample_index` uint64, `sample_rate` uint16, `frame_count` uint8, `flags` uint8; bit masks are FIRST `0x01`, LAST `0x02`, SILENCE `0x04`. Supported sample rates documented in §2.2 are 16000, 44100 and 48000 Hz.
- `partial` is immediate-display-only; only `final` results enter persistence/publishing.
- An unknown speaker label must not be represented as a real CloudMeet participant.
- Current 2026-12-16 direct endpoint tests connected to 7.1 without any token. Do not forward CloudMeet browser/mobile session credentials. Only if the target deployment enables `DIRECT_TOKEN`, inject a separate service credential; because the current protocol accepts it as a query parameter, redact it from all logs and restrict network access.
- Do not log credentials; do not alter production configuration or deploy.

## Review Focus

- Unsupported/mismatched input audio format must fail clearly instead of sending mislabeled PCM; test selected audio format conversion/rejection.
- PCM fragments shorter than 20 ms or not aligned to a sample must not corrupt subsequent frame indexes; test buffering and carry-over.
- WS disconnect/error while stopping must complete once and release resources; test idempotent end/error lifecycle.
- Duplicate `final` segment sequence must not publish duplicate transcript; test `segSeq` deduplication at the mapping boundary or document the API ingest idempotency contract.
- Missing selected-provider endpoint/token must fail closed and never instantiate both services; test provider selection/config validation.

---

## File Structure

- `src/main/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionService.java`: 7.1 WebSocket session and message-to-transcript mapping.
- `src/main/java/org/jitsi/jigasi/transcription/Amr1FrameEncoder.java`: PCM conversion/buffering and AMR1 frame encoding, isolated for deterministic testing.
- `src/main/java/org/jitsi/jigasi/TranscriptionGateway.java`: explicit provider resolution for each new call.
- `docker/rootfs/defaults/sip-communicator.properties`, `jigasi-home/sip-communicator.properties`: provider and independent endpoint/runtime configuration.
- `src/test/java/org/jitsi/jigasi/transcription/Amr1FrameEncoderTest.java`, `IndependentStreamingTranscriptionServiceTest.java`, plus focused gateway selection tests: wire format, lifecycle and exclusivity coverage.

### Task 1: Define and test provider selection

**Files:**
- Modify: `src/main/java/org/jitsi/jigasi/TranscriptionGateway.java`
- Modify: `src/main/java/org/jitsi/jigasi/transcription/BailianStreamingTranscriptionService.java` only if provider construction needs a shared factory seam; do not change Bailian protocol.
- Test: `src/test/java/org/jitsi/jigasi/TranscriptionGatewayProviderTest.java` (or the established closest package)

**Interfaces:**
- Produces a Jigasi consumer for the shared system-level service-plan selection (`BAILIAN` or `MEETING_MANAGEMENT`), default `BAILIAN`. Exact configuration transport must be coordinated with cloudmeet-api after login-token flow design; do not introduce an independent ASR-only switch.

- [ ] **Step 1: Write failing service-plan selection tests** asserting default selects Bailian plan, explicit `MEETING_MANAGEMENT` selects only 7.1, invalid values fail closed, and missing selected-plan endpoint does not fall through to Bailian.
- [ ] **Step 2: Run focused tests and verify they fail for missing selection behavior.** Run the repository's focused JUnit/Maven test command for the new test class.
- [ ] **Step 3: Implement plan resolution in `TranscriptionGateway.createOutgoingCall(CallContext)`** so the resolved plan selects exactly one ASR service; coordinate the setting source with API/auth design and retain current Bailian behavior when Bailian plan is selected.
- [ ] **Step 4: Re-run focused tests and existing Bailian service tests.** Expected: selection tests and `BailianStreamingTranscriptionServiceTest` pass.

### Task 2: Encode PCM as AMR1 frames

**Files:**
- Create: `src/main/java/org/jitsi/jigasi/transcription/Amr1FrameEncoder.java`
- Test: `src/test/java/org/jitsi/jigasi/transcription/Amr1FrameEncoderTest.java`

**Interfaces:**
- Produces a narrow frame API encoding `AMR1`, little-endian `uint64 abs_sample_index`, little-endian `uint16 sample_rate`, `uint8 frame_count`, `uint8 flags`, and PCM payload; consumers rely on exact 16-byte header and payload bytes.

- [ ] **Step 1: Write failing byte-level tests** for magic `AMR1`, offsets 4/12/14/15, little-endian sample index/rate, frame count, FIRST/LAST/SILENCE flags, and PCM payload preservation; include the spec fixture `sampleRate=48000`, first index 0, frame count 3, flags 0x01.
- [ ] **Step 2: Verify RED** with the focused test command.
- [ ] **Step 3: Implement header encoding** using the section 7.1 fixed-width fields and explicit byte order.
- [ ] **Step 4: Add failing buffering tests** for arbitrary PCM chunk boundaries, 20 ms framing, 60 ms grouping, and carry-over bytes; verify RED.
- [ ] **Step 5: Implement buffered frame assembly** and reject rates outside 16000/44100/48000, odd byte count, or impossible frame metadata rather than silently mislabeling audio. Increment sample index by `sampleRate * frameCount * 0.02`; set LAST on the final packet, including a short final packet.
- [ ] **Step 6: Run all encoder tests**; expected: exact wire bytes and boundary cases pass.

### Task 3: Implement independent ASR WebSocket session

**Files:**
- Create: `src/main/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionService.java`
- Test: `src/test/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionServiceTest.java`

**Interfaces:**
- Implements `TranscriptionService` and its `StreamingRecognitionSession`; consumes `Amr1FrameEncoder` and produces existing `TranscriptionResult`/`TranscriptionListener` events.

- [ ] **Step 1: Write failing protocol tests** for `ready`, `partial`, `final`, `done`, `pong`, and `error`; assert partial/final flags and text map correctly and duplicate final sequence is ignored.
- [ ] **Step 2: Verify RED** with the focused test command.
- [ ] **Step 3: Implement WS lifecycle and configuration** for URL, optional deployment service-token injection, connect timeout, protocol message parsing, ping/pong and one-session/one-socket semantics. Default to no token; never reuse CloudMeet user session credentials. Ensure query strings are redacted in client/proxy logs if deployment token is enabled.
- [ ] **Step 4: Write failing stop/error tests** asserting graceful stop drains queued audio, `end()` is idempotent, and disconnect/error notifies completion exactly once.
- [ ] **Step 5: Implement serialized sending and shutdown** without blocking Jigasi's 20 ms audio callback; handle bounded queue/backpressure with an explicit fail signal.
- [ ] **Step 6: Run independent service tests and Bailian regression tests.** Expected: all pass with no duplicate completion or thread leak.

### Task 4: Wire audio format, configuration and lifecycle

**Files:**
- Modify: `src/main/java/org/jitsi/jigasi/TranscriptionGateway.java`
- Modify: `docker/rootfs/defaults/sip-communicator.properties`
- Modify: `jigasi-home/sip-communicator.properties`
- Modify: `src/main/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionService.java` and related audio conversion helper as determined by inspected runtime `AudioFormat` evidence.
- Test: focused gateway and independent service tests.

**Interfaces:**
- Consumes: `IndependentStreamingTranscriptionService` from Task 3 and encoder from Task 2.
- Produces: configuration for selected service plan and WS endpoint, plus optional dedicated `DIRECT_TOKEN`, `sample_rate` and `diarization`; endpoint must be a `ws`/`wss` URI. Default token blank because verified deployment accepted tokenless connection. Never set it to a CloudMeet user session. Set query `sample_rate` to match encoded packets, default 16000; default `diarization=0` so no anonymous speaker is misrepresented as a real participant.

- [ ] **Step 1: Add failing format tests** based on actual `TranscriptionRequest.getFormat()` values reaching stream service; assert 16 kHz mono PCM S16LE output or explicit rejection when conversion is unavailable.
- [ ] **Step 2: Verify RED** and inspect existing audio format test fixtures/runtime construction to ground expected values.
- [ ] **Step 3: Implement required conversion/resampling at the service boundary** (not in the mixer callback); document optional dedicated service-token provisioning and URL-log redaction for deployments that enable `DIRECT_TOKEN`.
- [ ] **Step 4: Run Jigasi transcription test suite** including gateway provider selection, encoder, independent service and Bailian regression classes.
- [ ] **Step 5: Review diff for secret exposure and mutual exclusion.** Expected: default remains Bailian and independent mode creates no Bailian connection.

## Handoff Dependency

The CloudMeet API plan consumes the final transcript contract and must be coordinated with the API ingest idempotency key (`meeting_instance_id`, `segment_id`) and timestamp mapping. No production deployment is included.
