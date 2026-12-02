# Phase 0 — Environment check

This document has two assessments: the original assessment (§A), kept for traceability, and the revalidation after remediation (§B). The before-and-after comparison is in §C, Java 25 compatibility and recommended versions are in §D, and the final readiness assessment is in §E.

Personal paths, usernames and machine identifiers are sanitized: `%USERPROFILE%` stands for the user's home directory and `<project-root>` for the working directory.

| Field | Value |
|---|---|
| Phase | 0. Environment check (plan v0.4, §7) |
| Performed by | Claude Code 2.1.334 (model: Claude Opus 5.5) |
| Method | Non-destructive commands from Git Bash and Windows PowerShell 5.1, plus a throwaway PostgreSQL container in §B (removed afterwards). Claude Code installed no software and changed no system configuration. |
| Final result | **READY to proceed to Phase 1** (see §E). No blocking issues remain. |

---

## A. Original assessment (before remediation)

**Started:** 2026-12-02 04:09:50 CST (local machine clock). *Correction: the first version of this file gave the end as "04:15". The end time was not actually captured, so it is now recorded as unknown.*
**Result at the time:** NOT READY. One blocking failure (Docker) and one human decision (JDK 21 vs JDK 25).

### A.1 Results

| # | Component | Installed version | Status | Verification evidence (actual output, abbreviated) | Recommended remediation |
|---|---|---|---|---|---|
| 1 | Operating system | Windows 11 Home, build 10.0.26200.9974, x86_64 | PASS (with note) | `cmd /c ver` → `Microsoft Windows [Version 10.0.26200.9974]`; 8 logical CPUs, 15.2 GB RAM, 792 GB free on C:; `VirtualizationFirmwareEnabled = True` | None. Note: on the **Home** edition, Docker Desktop can only use the WSL 2 backend. |
| 2 | Terminal / shell | Git Bash 5.3.15 (MSYS2), Windows PowerShell 5.1.26100.9818 | PASS | `bash --version`, `$PSVersionTable.PSVersion` | None. |
| 3 | Java JDK | Oracle JDK 25.0.5.0.3 LTS (only JDK on the machine) | WARNING | `java -version` → `java version "25.0.5.0.3" 2026-10-25 LTS`; `javac 25.0.5.0.3`. The plan targets Java 21, and no JDK 21 was found. | Human decision: install JDK 21, or keep JDK 25. |
| 4 | JAVA_HOME | `C:\Program Files\Java\jdk-25.0.5.0.3` | PASS (consistent) | Matches the `java` on PATH; there is also an Oracle `javapath` shim. | Only needed if JDK 21 is installed. |
| 5 | IntelliJ project SDK | `.idea/misc.xml`: `project-jdk-name="25"`, `languageLevel="JDK_25"` | WARNING | Read from `.idea/misc.xml` | Align after the JDK decision. |
| 6 | Maven (on PATH) | Not installed | WARNING | `mvn: command not found` | Not needed if the Maven wrapper is used. |
| 7 | Maven (IntelliJ bundled) | Apache Maven 3.9.16 | PASS | `…\IntelliJ IDEA 2026.2.4\plugins\maven-plugin\lib\maven3\bin\mvn.cmd -version` → `Apache Maven 3.9.16`, runtime JDK 25.0.5.0.3 | Can be used to generate the wrapper. |
| 8 | Maven wrapper (`./mvnw`) | Does not exist yet | DEFERRED | `ls mvnw*` → no such file | Create during scaffolding (Phase 2/3). |
| 9 | Git | 2.56.1.windows.1 | PASS (with note) | Git Credential Manager 2.9.1 (`credential.helper=manager`); `core.autocrlf=true`; `init.defaultBranch=master` | Set global `user.name`/`user.email` (**not set**); add a `.gitattributes` for `mvnw` and `*.sh`. |
| 10 | Working directory Git status | Not a Git repository | INFO | Expected; the guardrail says not to initialize yet. | Initialize in Phase 2. |
| 11 | GitHub CLI (`gh`) | Not installed | WARNING | `gh: command not found` | Optional. |
| 12 | GitHub access / auth | Not verified | WARNING | No `gh` and no remote | Verify in Phase 2. |
| 13 | Docker CLI | Not installed | **FAIL (blocking)** | `docker: command not found`; no Docker Desktop installation; no Docker service | Install Docker Desktop (WSL 2 backend). |
| 14 | Docker engine running | Not applicable | **FAIL (blocking)** | No Docker service present | Start Docker Desktop, then run `docker info`. |
| 15 | Docker Compose | Not installed | **FAIL (blocking)** | `docker compose` / `docker-compose`: not found | Included with Docker Desktop. |
| 16 | WSL 2 | Not installed | **FAIL (blocking prerequisite)** | `wsl.exe --status` → "The Windows Subsystem for Linux is not installed." | `wsl --install` (admin, reboot). |
| 17 | Docker readiness for PostgreSQL | Not possible | **FAIL (blocking)** | Depends on #13–16 | Run a throwaway `postgres` container after installing. |
| 18 | Testcontainers readiness | No engine; no tests yet | **FAIL (engine)** / DEFERRED (tests) | No Docker engine; no `~/.testcontainers.properties` | Re-check after Docker; the real test comes in Phase 3. |
| 19 | Claude Code | 2.1.334 | PASS | `claude --version` → `2.1.334 (Claude Code)`; installed under `%USERPROFILE%\.local\bin` | None. |
| 20 | Project files | `docs/URL_Shortener_Execution_Plan_v0.4.md`, `.idea/` | PASS | `ls -la` of `<project-root>` and `docs/` | Git-ignore per-user IDE files in Phase 2. |

---

## B. Revalidation (after remediation)

### B.1 Human decisions (after independent review with ChatGPT)
1. **Keep Java 25 LTS** instead of Java 21, to avoid extra installation and configuration. This is an **approved deviation** from plan v0.4 §5 ("Java 21"). The plan file itself is unchanged.
2. Keep Docker, PostgreSQL and Testcontainers as planned.
3. Install WSL 2 **without** a separate Ubuntu distribution.
4. Execution plan v0.4 stays the baseline.

### B.2 Remediation performed by the human owner (as reported)
- Installed WSL 2 and Docker Desktop. Reported versions: CLI 29.10.1, Compose 5.8.1, Engine 29.10.1.
- **The first Docker daemon connectivity test failed.** A later connectivity test passed. The cause and the exact error text were not recorded. Claude Code did not observe this failure.
- `hello-world` was pulled and ran successfully; Docker is running Linux containers on the WSL 2 backend.
- Exact time: not recorded. The remediation, plus the review with ChatGPT, happened between the start of §A (04:09:50 CST) and the start of §B (04:32:25 CST), so it took **at most about 22 minutes** of wall-clock time.

### B.3 Independent revalidation by Claude Code
**Performed:** 2026-12-02 04:32:25 – 04:34:11 CST for the checks (machine clock). Documentation and the version research followed.

| # | Component | Version | Status | Verification evidence (actual output) |
|---|---|---|---|---|
| R1 | WSL | WSL 2, default version 2 | PASS | `wsl --status` → `Default Distribution: docker-desktop`, `Default Version: 2`; `wsl -l -v` → `* docker-desktop  Running  2`. There is no Ubuntu distribution, which matches decision 3. |
| R2 | Docker CLI | 29.10.1 (API 1.57) | PASS (with note) | `docker version` → `Client=29.10.1 API=1.57`. **Note:** the CLI is installed per user at `%USERPROFILE%\AppData\Local\Programs\DockerDesktop\resources\bin`. That folder is on the user PATH, but this Claude Code session started before the install, so `docker` was not on its PATH and was called by full path. New terminals and sessions will pick it up. |
| R3 | Docker Engine | 29.10.1, linux/amd64 | PASS | `docker version` → `Server=29.10.1 API=1.57`; `docker info` → `OSType=linux`, `OS=Docker Desktop`, `Kernel=6.18.58.1-microsoft-standard-WSL2`, 8 CPUs, about 7.4 GiB memory available to the VM, `Driver=overlayfs`, cgroup v2 |
| R4 | Docker Compose | v5.8.1 | PASS | `docker compose version` → `Docker Compose version v5.8.1` |
| R5 | Docker contexts | `desktop-linux` (current), `default` | PASS | `desktop-linux → npipe:////./pipe/dockerDesktopLinuxEngine`; `default → npipe:////./pipe/docker_engine` |
| R6 | hello-world | — | PASS | `docker run --rm hello-world` → `Hello from Docker!` |
| R7 | PostgreSQL container | `postgres:18-alpine` → **PostgreSQL 18.7** | PASS | `pg_isready` → `accepting connections` (about 2 s after start); `select version()` → `PostgreSQL 18.7 on x86_64-pc-linux-musl, compiled by gcc (Alpine 15.2.0) 15.2.0, 64-bit`; `CREATE TABLE`, `INSERT 0 1`, `count = 1`. Image digest `sha256:0115267ab5a5…7e71`. |
| R8 | PostgreSQL persistence on a named volume | — | PASS | Row read back as `persisted` after `docker restart`, and again after `docker rm -f` plus a new container on the same volume. This is an early sign that FR-04 and NFR-02 are achievable, **not** application evidence. |
| R9 | Cleanup | — | PASS | Throwaway container and volume removed; `docker ps -a` and `docker volume ls` filters both returned 0. Whole PostgreSQL check: **20 s** elapsed. The `postgres:18-alpine` image remains cached (434 MB). |
| R10 | Testcontainers engine readiness | Default pipe API 1.57 (minimum 1.40) | PASS (engine) / DEFERRED (tests) | `docker -H npipe:////./pipe/docker_engine version` → `Server=29.10.1 API=1.57 MinAPI=1.40`. Testcontainers on Windows uses this default pipe. Testcontainers 2.0.x requests API 1.44, which is inside the 1.40–1.57 range. `DOCKER_HOST` is unset and there is no `~/.testcontainers.properties`, so defaults apply. **An actual Testcontainers run is deferred** until the first integration test in Phase 3. |
| R11 | Java | Oracle JDK 25.0.5.0.3 LTS | PASS (approved deviation) | Unchanged from §A #3. |
| R12 | IntelliJ project SDK | 25 / language level 25 | PASS | Now matches the Java 25 decision. |
| R13 | Maven | 3.9.16 (IntelliJ bundled), not on PATH | PASS (with note) | Unchanged. `mvn -version` runs on JDK 25. The wrapper will be the project's Maven entry point. |
| R14 | Git, GitHub CLI, Claude Code | Unchanged | See §A | Git identity is still not set; `gh` is still not installed. |

Other observation: a `postgres:16-alpine` image (420 MB) is also cached locally. Claude Code did not pull it. It is harmless and can be removed later with `docker image rm postgres:16-alpine` if not needed.

---

## C. Before and after

| Component | Before (§A) | After (§B) |
|---|---|---|
| WSL 2 | FAIL: not installed | **PASS**: WSL 2, `docker-desktop` distribution only |
| Docker CLI | FAIL | **PASS**: 29.10.1 |
| Docker Engine | FAIL | **PASS**: 29.10.1, Linux containers, WSL 2 backend |
| Docker Compose | FAIL | **PASS**: v5.8.1 |
| PostgreSQL in Docker | FAIL | **PASS**: 18.7 runs, SQL works, data persists across restart and recreate |
| Testcontainers | FAIL (engine) / DEFERRED | **PASS (engine API compatible)** / DEFERRED (first real test in Phase 3) |
| Java | WARNING: 25, plan says 21 | **PASS**: 25 approved as a deviation |
| IntelliJ SDK | WARNING: 25 | **PASS**: matches decision |
| `./mvnw` | DEFERRED | DEFERRED (no project yet) |
| Maven on PATH | WARNING | Unchanged; non-issue with the wrapper |
| Git | PASS (identity unset) | Unchanged: identity still unset |
| GitHub CLI / auth | WARNING | Unchanged: not installed, not verified |

---

## D. Java 25 compatibility and recommended versions (for Phase 1 approval)

**How this was verified.** Latest released versions were read on 2026-12-02 directly from Maven Central `maven-metadata.xml`, and the versions Spring Boot manages were read from the `spring-boot-dependencies` BOM POMs. Java 25 support claims come from vendor release notes or issue trackers, with sources listed below. **No project build has run yet**, so the only stack-level Java 25 compatibility actually run on this machine is Maven 3.9.16. Everything else gets proven by the first `./mvnw verify` in Phase 2/3.

### D.1 Recommended baseline

| Component | Recommended | Java 25 status | Notes |
|---|---|---|---|
| JDK | Oracle JDK 25.0.5 LTS (local); Temurin 25 in CI | Approved | Compile with `<java.version>25</java.version>` (Boot property → `maven.compiler.release=25`). The vendor difference between local and CI is minor; record it in the README. |
| **Spring Boot** | **4.1.3** (parent). Alternative: 4.2.0 | Java 25 is first-class since Boot 4.0 | 4.1.x is on its third patch release. 4.2.0 came out on 2026-11-19, only about two weeks ago. For a timeboxed prototype, prefer the patched line; 4.2.0 is acceptable if the human prefers the newest. Boot 3.5 OSS support has ended, so it is not recommended. |
| Spring Framework | 7.0.11 (managed by Boot 4.1.3) | Yes | 7.1.0 if Boot 4.2.0 is chosen. |
| Hibernate ORM | 7.4.15.Final (managed) | Yes | Same in 4.1.3 and 4.2.0. |
| JUnit Jupiter | 6.0.3 (managed by Boot 4.1.3) | Yes (JUnit 6 needs Java 17+) | 6.1.3 with Boot 4.2.0. Do not use 6.2.0-M1 (milestone). |
| **Testcontainers** | **2.0.5** (managed by both Boot lines) | Yes | Version 2.x is required for Docker Engine 29 compatibility; 1.x before 1.21.4 fails against Engine 29. In 2.x the module artifacts are renamed (for example `org.testcontainers:testcontainers-postgresql`), so prompts and docs must use the 2.x names. |
| Flyway | 12.4.0 (managed by Boot 4.1.3) + `flyway-database-postgresql` | Yes | 12.11.0 with Boot 4.2.0. The latest standalone release is 13.13.0, but **use the Boot-managed version**. PostgreSQL 18 support in Flyway has existed since 11.13.x (community sources) and Redgate's docs list PostgreSQL 18. |
| PostgreSQL JDBC | 42.7.14 (managed) | Yes | — |
| **PostgreSQL server** | **`postgres:18-alpine` (18.7)** | Not applicable | Verified in §B. PostgreSQL 19.0 is newer (Nov 2026), but Flyway 12.x support for 19 has not been confirmed, so 18 is lower risk. Use the same tag in Compose and Testcontainers. |
| springdoc-openapi | 3.1.1 for Boot 4.1.x (its parent is Boot 4.1.0); 3.2.1 if Boot 4.2.0 | Yes | Not managed by Boot; the version must be pinned. New dependency, so it needs approval (plan §8). |
| Maven (wrapper) | Maven **3.9.16**, wrapper 3.3.4 | **Verified locally**: `mvn -version` runs on JDK 25 | 3.10.2 exists but was only released on 2026-11-18. 3.9.16 is the version already proven on this machine. |
| JaCoCo | **0.8.16** | Official Java 25 support since 0.8.14 | Latest on Maven Central. |
| Static analysis | **SpotBugs 4.10.5** via `spotbugs-maven-plugin 4.10.5.0` | Java 25 class files supported since 4.9.7/4.9.8 | Recommended instead of Error Prone (see D.2). |
| Formatting | **Spotless maven plugin 3.12.0** with **google-java-format pinned explicitly** (start with 2.0.0) | Older Spotless 2.x fails on JDK 25 (`NoSuchMethodError` in javac internals) | Community reports on gjf 2.0.0 compatibility with older Spotless 3.x are mixed. Run `spotless:check` in Phase 2 and fall back to a recent 1.x gjf if it fails. **Risk to watch.** |
| Trivy, gitleaks, k6 | Run as Docker images and CI actions | Not affected by the JDK | Versions chosen in Phase 2 and Phase 6. |

### D.2 Compatibility risks and recommendations
1. **Error Prone is not recommended for this timebox.** It plugs into javac internals, needs `--add-exports` and compiler-policy flags, and older versions were reported incompatible with JDK 25's javac. The plan allows "SpotBugs **or** Error Prone", so choose SpotBugs. It analyzes bytecode and needs no compiler coupling.
2. **Spotless / google-java-format** is the most likely tool to break on JDK 25. Pin the formatter version and verify it early, in Phase 2 with the CI skeleton.
3. **Mockito / Byte Buddy on JDK 21+** prints dynamic-agent-loading warnings (JEP 451). The documented fix is to configure Mockito as a `-javaagent` in Surefire. This is a known consideration, not observed yet; verify in Phase 3.
4. **Testcontainers 2.x renames**: AI-generated code often uses 1.x artifact and package names. Check them during review.
5. **Spring Boot 4 is a major-version change** from the Boot 3.x examples common in training data. Expect differences such as Jackson 3 and modularized starters, and verify generated code against Boot 4 docs.

### D.3 Sources
- Maven Central metadata and BOMs (primary): `repo1.maven.org/maven2/…/maven-metadata.xml`; `spring-boot-dependencies-4.1.3.pom`, `-4.2.0.pom`; `springdoc-openapi-3.1.1.pom`, `-3.2.1.pom`.
- [Spring Boot 4.0.0 available now (spring.io)](https://spring.io/blog/2025/11/20/spring-boot-4-0-0-available-now/) and [Spring Boot release table (endoflife.date)](https://endoflife.date/spring-boot)
- [Testcontainers Java releases](https://github.com/testcontainers/testcontainers-java/releases), [issue #11212 (Docker 29)](https://github.com/testcontainers/testcontainers-java/issues/11212), [Migrating to Testcontainers 2.0](https://ankurm.com/migrating-to-testcontainers-2-0-artifact-renames-package-moves-junit-6/)
- [JaCoCo 0.8.14 release (Java 25)](https://github.com/jacoco/jacoco/releases/tag/v0.8.14)
- [SpotBugs repository](https://github.com/spotbugs/spotbugs), [Pulsar PR on SpotBugs and JDK 25](https://github.com/apache/pulsar/pull/24768)
- [Spotless Maven plugin README](https://github.com/diffplug/spotless/blob/main/plugin-maven/README.md), [Camunda PR: Spotless on JDK 25](https://github.com/camunda/connectors/pull/9097)
- [Error Prone releases](https://github.com/google/error-prone/releases), [Error Prone installation](https://errorprone.info/docs/installation)
- [Flyway supported databases (Redgate)](https://documentation.red-gate.com/fd/supported-databases-and-versions-143754067.html)

---

## E. Final Phase 0 readiness assessment

**Overall: READY to proceed to Phase 1.** No blocking issues remain.

| Phase 0 exit criterion (plan §7) | State |
|---|---|
| JDK (21 → **25, approved deviation**) | Met |
| Docker | Met |
| Testcontainers | Engine compatibility met; real test **deferred** to Phase 3 |
| `./mvnw` | **Deferred** to scaffolding (Phase 2/3) |
| Git | Met |
| GitHub access | **Not verified**; needed by Phase 2 |

### Remaining issues
**Blocking:** none.

**Non-blocking, to resolve in Phase 2 (before the first commit or push):**
1. Git `user.name` / `user.email` not set globally.
2. GitHub access not verified; `gh` not installed (optional). One PR per scenario is easier with `gh`, which needs approval to install.
3. `core.autocrlf=true` and default branch `master`: add a `.gitattributes` (`mvnw`, `*.sh` → `eol=lf`) and pick a branch name.
4. The Docker CLI is missing from this Claude Code session's PATH. Restart Claude Code (or open a new terminal) so `docker` resolves without a full path.

**Deferred checks:**
- `./mvnw -v` and `./mvnw verify` on JDK 25 (Phase 2/3).
- First Testcontainers PostgreSQL integration test (Phase 3).
- Spotless/gjf and SpotBugs runs on JDK 25 (Phase 2 CI skeleton).
- GitHub remote access (Phase 2).

### Elapsed time (where known)
| Activity | Time |
|---|---|
| Original assessment (§A) | Started 04:09:50 CST; end not captured |
| Human remediation + ChatGPT review | Not recorded; at most about 22 min wall-clock (04:09:50 → 04:32:25), including the §A run |
| Revalidation checks (§B) | 04:32:25 → 04:34:11 CST (about 2 min); PostgreSQL check alone 20 s |
| Version research and documentation | After 04:34:11 CST; end recorded in AI-007 |
| Plan timebox for Phase 0 | 10 min. Total Phase 0 wall-clock was about 25+ min, mostly the Docker/WSL installation. |

### Recommendation
Proceed to **Phase 1 (requirements and decisions)** after explicit human approval, and include these items for approval:
1. Java 25 as an approved deviation (record it in `docs/requirements.md` decisions).
2. Spring Boot **4.1.3** (or 4.2.0), with the managed versions in D.1.
3. PostgreSQL **18** (`postgres:18-alpine`).
4. SpotBugs instead of Error Prone.
5. Spotless with an explicitly pinned google-java-format, verified early.
6. New dependencies to approve: springdoc-openapi, Testcontainers PostgreSQL module, `flyway-database-postgresql`.
