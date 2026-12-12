# Transcriber MUC Presence Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make transcription-only Jigasi sessions advertise the transcriber capability in their MUC join presence so Jicofo recognizes them.

**Architecture:** Add a small nested packet extension using the existing `AbstractPacketExtension` base, then attach it to `ChatRoomJabberImpl` before `joinAs` only for transcription sessions. Keep the current service-discovery registration and all dependency versions unchanged.

**Tech Stack:** Java, JUnit 4, Smack 4.2, `jitsi-xmpp-extensions` 1.0-20190605.124131-5.

**Spec:** `docs/superpowers/specs/2026-12-12-transcriber-muc-presence-design.md`

## Global Constraints

- Keep Jigasi's pinned 2019 XMPP-extension dependency and Smack/Jitsi protocol versions unchanged.
- Transcriber XML: `<features xmlns="jabber:client"><feature var="http://jitsi.org/protocol/transcriber"/></features>`.
- Add the extension only for `TranscriptionGatewaySession`; do not change ordinary SIP Jigasi presence.
- Local source and tests only; no release, production deployment, container rebuild, or meeting-data cleanup.

## Review Focus

- XML element/namespace/attribute mismatch: test exact serialized `features` and nested `feature` XML, including the transcriber URI.
- Non-transcription sessions accidentally marked: test session type selection for `SipGatewaySession` and `TranscriptionGatewaySession`.
- Extension attached after MUC join, so initial presence misses it: code review and regression test of the helper/predicate wiring used before `joinAs`.
- Existing Nick and Region presence extensions displaced: preserve their existing attachment code and inspect join setup diff.
- Unexpected dependency drift: verify the POM dependency lines remain unchanged and run `git diff --check`.

---

### Task 1: Build and test the nested transcriber packet extension

**Files:**
- Create: `src/main/java/org/jitsi/jigasi/xmpp/TranscriberFeaturesExtension.java`
- Test: `src/test/java/org/jitsi/jigasi/xmpp/TranscriberFeaturesExtensionTest.java`

**Interfaces:**
- Produces: public no-argument `TranscriberFeaturesExtension extends AbstractPacketExtension`, serializing `<features xmlns="jabber:client"><feature var="http://jitsi.org/protocol/transcriber"/></features>`.

- [ ] **Step 1: Write failing serialization tests**

Add tests asserting `toXML()` contains exactly one `features` root in namespace `jabber:client`, one nested `feature` child in that namespace, and `var="http://jitsi.org/protocol/transcriber"`.

- [ ] **Step 2: Run the focused test to verify it fails**

Run: `mvn -q -Dtest=TranscriberFeaturesExtensionTest test`
Expected: compilation/test failure because `TranscriberFeaturesExtension` is not implemented.

- [ ] **Step 3: Implement the packet extension**

Create an `AbstractPacketExtension` subclass for `features` and a small nested child extension for `feature`; use `addChildExtension` and `setAttribute("var", JvbConference.TRANSCRIBER_FEATURE_NAME)` or the exact URI constant without introducing a JvbConference dependency into the extension package. Set both namespaces to `jabber:client`.

- [ ] **Step 4: Run focused serialization tests**

Run: `mvn -q -Dtest=TranscriberFeaturesExtensionTest test`
Expected: PASS; serialized XML has the exact nested shape and URI.

### Task 2: Attach the extension to transcription-only MUC join presence

**Files:**
- Modify: `src/main/java/org/jitsi/jigasi/JvbConference.java`
- Modify: `src/test/java/org/jitsi/jigasi/JvbConferenceTest.java`
- Consumes: `TranscriberFeaturesExtension` from Task 1.

**Interfaces:**
- Reuse: `JvbConference.shouldAdvertiseTranscriberFeature(Class<?>)`.
- Behavior: attach `TranscriberFeaturesExtension` to the found `ChatRoomJabberImpl` before `joinAs` if and only if the gateway session class is transcription-only.

- [ ] **Step 1: Add regression tests for session selection**

Extend `JvbConferenceTest` to assert the extension selection/helper returns the transcriber extension for `TranscriptionGatewaySession.class` and no extension for `SipGatewaySession.class`.

- [ ] **Step 2: Run the focused test to verify it fails**

Run: `mvn -q -Dtest=JvbConferenceTest test`
Expected: test compilation or assertion failure because the presence-selection helper/wiring is absent.

- [ ] **Step 3: Implement pre-join attachment**

In `joinConferenceRoom()`, add `new TranscriberFeaturesExtension()` via `ChatRoomJabberImpl.addPresencePacketExtensions(...)` within the existing transcription-session conditional, before `joinAs`. Preserve existing Nick and Region extension behavior and keep `addSupportedFeature(TRANSCRIBER_FEATURE_NAME)` unchanged.

- [ ] **Step 4: Run focused Jigasi tests**

Run: `mvn -q -Dtest=JvbConferenceTest,TranscriberFeaturesExtensionTest test`
Expected: PASS for both transcription and non-transcription cases and exact XML shape.

### Task 3: Full verification and diff review

**Files:**
- Verify: `src/main/java/org/jitsi/jigasi/xmpp/TranscriberFeaturesExtension.java`
- Verify: `src/main/java/org/jitsi/jigasi/JvbConference.java`
- Verify: tests from Tasks 1–2.

- [ ] **Step 1: Run the complete Jigasi test suite**

Run: `mvn test`
Expected: exit code 0 and no test failures.

- [ ] **Step 2: Check whitespace and scope**

Run: `git diff --check` and inspect `git diff --stat` / `git diff`.
Expected: no whitespace errors, no dependency or unrelated changes, and no production/deployment actions.
