# Jitsi Maven Archive Mirror Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Keep ghproxy as the transport while resolving legacy Jitsi dependencies from the official archive.

**Architecture:** Update only the release and snapshot mirror base URLs in Maven settings to pass the official archive paths through the existing ghproxy URL form. Validate with the same full Maven install lifecycle used by the Docker build.

**Tech Stack:** Maven 3, XML Maven settings, ghproxy.stevenzxs.cn.

**Spec:** `docs/superpowers/specs/2026-12-17-jitsi-maven-archive-mirror-design.md`

## Global Constraints

- Keep `ghproxy.stevenzxs.cn` as the transport.
- Only change the two Jitsi mirror URLs in `docker/maven-settings.xml`.
- Do not push, trigger a release, or deploy.

## Review Focus

- URL nesting must follow the proxy's accepted `/https://github.com/<owner>/<repo>/raw/<branch>/<path>` form; verify Maven log shows archive paths and successful legacy release/snapshot downloads.
- Both release and timestamped snapshot mirror routes must continue to resolve; verify the complete install build, not dependency resolution alone.
- Central resolution must remain unchanged; ensure the Central mirror entry has no diff.

---

### Task 1: Route Jitsi Maven mirrors through the archive

**Files:**
- Modify: `docker/maven-settings.xml`

**Interfaces:**
- Consumes: current Maven mirror ids `jitsi-maven-repository-releases` and `jitsi-maven-repository-snapshots`.
- Produces: the same mirror ids using the archive as upstream via ghproxy.

- [ ] **Step 1: Update only the two Jitsi mirror URLs**

Set the release URL to `https://ghproxy.stevenzxs.cn/https://github.com/jitsi/jitsi-maven-repository-archive/raw/master/releases/` and snapshot URL to `https://ghproxy.stevenzxs.cn/https://github.com/jitsi/jitsi-maven-repository-archive/raw/master/snapshots/`. Leave mirror ids, `mirrorOf` values, and Central mirror unchanged.

- [ ] **Step 2: Check the diff**

Run: `git diff --check` and inspect `git diff -- docker/maven-settings.xml`.
Expected: only the two Jitsi URL lines change; no whitespace errors.

- [ ] **Step 3: Run full Maven install verification**

Run: `mvn -s docker/maven-settings.xml -Dmaven.wagon.http.retryHandler.count=1 --batch-mode -DskipTests -Dassembly.skipAssembly=false install`
Expected: Maven resolves legacy release and timestamped snapshot artifacts using ghproxy archive URLs and ends with `BUILD SUCCESS`.

- [ ] **Step 4: Report verification and stop before publication**

Report the build result and changed file. Do not commit, push, start a workflow, or deploy.
