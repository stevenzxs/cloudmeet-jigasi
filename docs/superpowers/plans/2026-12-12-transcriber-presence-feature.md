# Advertise Transcriber Presence Feature Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ensure transcription-only Jigasi sessions advertise `http://jitsi.org/protocol/transcriber` in their MUC presence, while ordinary Jigasi sessions do not.

**Architecture:** `JvbConference` currently advertises gateway features before joining the MUC. Make the transcriber feature conditional on whether its owning `gatewaySession` is a `TranscriptionGatewaySession`, and add the feature through the same Jitsi Meet tools operation set. Test the feature selection without changing unrelated gateway behavior.

**Tech Stack:** Java, Maven, existing Jigasi JUnit/Mockito test suite.

**Spec:** Approved in conversation on 2026-12-12: local Jigasi source and tests only; no Jicofo configuration edits, release, or deployment.

## Global Constraints

- Add exactly `http://jitsi.org/protocol/transcriber` for transcription gateway sessions.
- Ordinary Jigasi gateway sessions must not advertise the transcriber feature.
- Preserve existing Jigasi, DTMF, ICE, RTCP-mux, and bundle feature behavior.
- Do not modify production server configuration or deploy/publish artifacts.

## Review Focus

- Ordinary SIP/gateway sessions must not be misclassified as transcribers — assert absence of the transcriber URI.
- Transcription sessions must include the exact Jicofo-recognized feature URI — assert exact feature value.
- Existing base feature advertisement must remain intact — assert `protocol/jigasi` remains present.
- Transcriber feature must be registered before MUC join/presence — verify the call path invokes feature setup before `joinAs`.
- Jicofo trusted-domain validation remains a separate deployment prerequisite; no trust config changes are part of this plan.

---

### Task 1: Add conditional transcriber capability and focused tests

**Files:**
- Modify: `src/main/java/org/jitsi/jigasi/JvbConference.java`
- Test: `src/test/java/org/jitsi/jigasi/JvbConferenceTest.java`
- Test: `src/test/java/org/jitsi/jigasi/CallsHandlingTest.java`

**Interfaces:**
- Consumes: existing `gatewaySession` field and `OperationSetJitsiMeetTools.addSupportedFeature(String)`.
- Produces: public feature constant `TRANSCRIBER_FEATURE_NAME` and package-visible predicate `shouldAdvertiseTranscriberFeature(Class<?>)`, used to conditionally add the feature before MUC join.

- [ ] **Step 1: Write focused tests** asserting the predicate returns true for `TranscriptionGatewaySession` and false for `SipGatewaySession`; add a regression assertion for the real SIP integration test.
- [ ] **Step 2: Run the focused tests and confirm they fail** because the transcriber feature is not currently added.
- [ ] **Step 3: Implement the conditional feature registration** in `JvbConference` before MUC join, preserving all existing feature registration behavior.
- [ ] **Step 4: Run `mvn -q -Dtest=JvbConferenceTest test` and `mvn -q test`.** Expected result is both commands exit 0 and the full test suite has no failures.
- [ ] **Step 5: Review the diff and verify scope** contains only the local Jigasi implementation/test changes and this plan; do not commit, publish, or deploy unless separately requested.
