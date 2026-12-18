# Meeting-Management ASR PCM Adaptation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert only meeting-management ASR input to configured mono PCM S16LE so conference audio can be framed and sent without changing Bailien behavior.

**Architecture:** Add a focused, stateful PCM adapter and invoke it inside `IndependentStreamingTranscriptionService.Session` before the existing AMR1 encoder. Keep the shared Participant/mixer path, provider selection, Bailien code and configuration untouched.

**Tech Stack:** Java, FMJ `javax.media.format.AudioFormat`, JUnit 4, existing `Amr1FrameEncoder`.

**Spec:** `docs/superpowers/specs/2026-12-17-meeting-asr-pcm-adaptation.md`

## Global Constraints

- Conversion is used only by `IndependentStreamingTranscriptionService`.
- Do not alter Bailien ASR implementation/configuration or shared mixer/Participant audio flow.
- AMR1 continues to receive mono PCM S16LE at the configured sample rate and retains its current framing/lifecycle behavior.
- Do not add third-party dependencies or log audio, credentials, or token-bearing endpoint values.

## Review Focus

- **Stereo downmix clipping/rounding:** assert known positive/negative channel samples average correctly without overflow.
- **Streaming chunk boundaries:** assert feeding arbitrary chunks yields the same PCM as feeding the concatenated samples, without duplicated or lost samples.
- **Resampling duration:** assert 48 kHz → 16 kHz sample count and stable phase over multiple calls.
- **Long-session memory:** assert resampling state retains only the interpolation boundary, not the entire meeting.
- **Byte order and malformed samples:** assert big-endian conversion and rejection of odd-byte payloads/unsupported formats.
- **Provider isolation:** assert the adapter is wired only in the independent service; existing Bailien tests remain unchanged and pass.

---

### Task 1: Add and test the meeting-ASR PCM adapter

**Files:**
- Create: `src/main/java/org/jitsi/jigasi/transcription/MeetingAsrPcmAdapter.java`
- Test: `src/test/java/org/jitsi/jigasi/transcription/MeetingAsrPcmAdapterTest.java`

**Interfaces:**
- Produces: `MeetingAsrPcmAdapter(int targetSampleRate)` and `byte[] convert(byte[] input, AudioFormat format)`; adapter retains resampling state across calls.
- Output: mono signed 16-bit little-endian PCM at `targetSampleRate`.

- [ ] **Step 1: Write failing conversion tests**
  - Test 48 kHz stereo S16LE → 16 kHz mono; assert exact downmix samples for a constant/low-frequency fixture and output duration within one output sample.
  - Test split-vs-whole input equivalence across non-frame-aligned callback boundaries.
  - Test matching-rate mono passthrough semantics and big-endian decoding.
  - Test invalid encoding, sample size, channels, sample rate, null format and odd-byte input rejection.
- [ ] **Step 2: Run the focused test and confirm expected RED**

Run: `mvn -Dtest=MeetingAsrPcmAdapterTest test`

Expected: compilation/test failure because the adapter is not implemented; no unrelated setup failure.
- [ ] **Step 3: Implement the minimal stateful adapter**
  - Decode signed 16-bit samples respecting endian; average two channels using a wider integer intermediate.
  - Use streaming linear interpolation with persistent source position and boundary sample; do not reset state on each call.
  - Emit little-endian samples and reject unsupported/malformed inputs clearly.
- [ ] **Step 4: Run focused tests and confirm GREEN**

Run: `mvn -Dtest=MeetingAsrPcmAdapterTest test`

Expected: all adapter tests pass.
- [ ] **Step 5: Review adapter arithmetic and state invariants**
  - Confirm bounded intermediate values, no array over-read, deterministic chunk handling and bounded resampling memory; add a focused regression test before any correction.

### Task 2: Wire conversion into the independent ASR sender only

**Files:**
- Modify: `src/main/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionService.java`
- Test: `src/test/java/org/jitsi/jigasi/transcription/IndependentStreamingTranscriptionServiceTest.java` (or extend existing focused protocol test if one exists)

**Interfaces:**
- Consumes: `MeetingAsrPcmAdapter.convert(byte[], AudioFormat)` from Task 1.
- Produces: only converted PCM is passed to `Amr1FrameEncoder`; sender remains on the existing serialized executor.

- [ ] **Step 1: Add a regression test for mismatched conference format**
  - Feed a 48 kHz stereo request to a 16 kHz meeting-ASR session and verify the outgoing AMR1 packets advertise 16000 Hz and contain converted mono PCM.
  - Verify an already matching 16 kHz mono request remains accepted.
- [ ] **Step 2: Run the focused integration test and confirm expected RED**

Run: `mvn -Dtest=IndependentStreamingTranscriptionServiceTest test`

Expected: the mismatched-format case fails under current strict rejection.
- [ ] **Step 3: Wire adapter before the existing AMR1 encoder**
  - Construct one adapter per session using `config.sampleRate`.
  - Remove only the format-mismatch rejection that conversion now handles; retain safe validation/failure handling.
  - Keep endpoint, token, connection readiness, AMR1 framing and Bailien branches unchanged.
  - Log only a non-sensitive failure category/type if conversion/send fails; never include audio or endpoint query values.
- [ ] **Step 4: Run the focused test and confirm GREEN**

Run: `mvn -Dtest=IndependentStreamingTranscriptionServiceTest test`

Expected: mismatched and matching formats both pass with valid AMR1 output.

### Task 3: Run provider regression and full verification

**Files:** no additional files unless a failing regression reveals a scoped defect.

- [ ] **Step 1: Run adapter, AMR1, and Bailien regression tests**

Run: `mvn -Dtest=MeetingAsrPcmAdapterTest,Amr1FrameEncoderTest,BailianAsrProtocolTest,TranscriptionGatewayProviderTest test`

Expected: all tests pass; Bailien configuration/provider tests are unchanged.
- [ ] **Step 2: Run the complete project test suite**

Run: `mvn test`

Expected: build/test suite passes. Report any unrelated baseline failures explicitly.
- [ ] **Step 3: Review the final diff for scope isolation**

Run: `git diff --check` and inspect `git diff`.

Expected: changes are restricted to adapter, independent ASR sender, focused tests and this spec/plan; no Bailien config, shared audio path, server or credentials changed.
