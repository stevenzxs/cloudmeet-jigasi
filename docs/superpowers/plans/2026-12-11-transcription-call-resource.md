# Transcription Call Resource Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ensure Rayo transcription requests handled by the Jigasi XMPP account receive a generated call resource by configuring its `DOMAIN_BASE`.

**Architecture:** Reuse the domain expression already used by the SIP account and apply it to the XMPP account properties in the Docker template. No Java behavior changes are needed because `RayoIqHandler` already reads `DOMAIN_BASE` from its account.

**Tech Stack:** Docker template (`sip-communicator.properties`), Maven project validation.

**Spec:** `docs/superpowers/specs/2026-12-11-transcription-call-resource-design.md`

## Global Constraints

- Keep the existing SIP `DOMAIN_BASE` expression unchanged.
- XMPP account `DOMAIN_BASE` must use `{{ .Env.JIGASI_DOMAIN_BASE | default .Env.XMPP_DOMAIN }}`.
- Do not expose or modify secrets; do not deploy or change production configuration in this plan.

## Review Focus

- XMPP account property key must be exactly `org.jitsi.jigasi.xmpp.acc.DOMAIN_BASE`; verify rendered template/config includes it.
- Fallback behavior must preserve existing domain precedence: `JIGASI_DOMAIN_BASE`, then `XMPP_DOMAIN`; verify the exact expression matches the SIP account expression.
- Ensure the change does not accidentally move or remove the existing SIP property; inspect both entries after editing.

---

### Task 1: Provide the base domain to the Jigasi XMPP account

**Files:**
- Modify: `docker/rootfs/defaults/sip-communicator.properties:60-72`

**Interfaces:**
- Consumes: the existing deployment environment variables `JIGASI_DOMAIN_BASE` and `XMPP_DOMAIN`.
- Produces: rendered property `org.jitsi.jigasi.xmpp.acc.DOMAIN_BASE` for the XMPP account.

- [ ] **Step 1: Add the XMPP account property**

Add `org.jitsi.jigasi.xmpp.acc.DOMAIN_BASE={{ .Env.JIGASI_DOMAIN_BASE | default .Env.XMPP_DOMAIN }}` within the XMPP account block, adjacent to `SERVER_ADDRESS`/`SERVER_PORT`. Do not change the existing SIP account property.

- [ ] **Step 2: Verify the template contract**

Run: `rg -n 'DOMAIN_BASE|USER_ID|SERVER_ADDRESS' docker/rootfs/defaults/sip-communicator.properties`

Expected: the SIP account retains its existing `DOMAIN_BASE` line and the XMPP account contains the exact matching value expression under `org.jitsi.jigasi.xmpp.acc.DOMAIN_BASE`.

- [ ] **Step 3: Run project validation**

Run: `mvn -q test`

Expected: exit code 0. This config-only change must not regress the Java test suite.

- [ ] **Step 4: Review the final diff**

Run: `git diff --check` and `git diff -- docker/rootfs/defaults/sip-communicator.properties`

Expected: no whitespace errors; diff contains only the added XMPP account property.
