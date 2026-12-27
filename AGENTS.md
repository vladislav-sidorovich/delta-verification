# Delta-verification - Agent Instructions

Instructions and repository invariants for AI coding agents.

## 1. Repository Overview 

The goal of the repository is to cover all Delta Lake table invariants allowed by the [Delta protocol](https://github.com/delta-io/delta/blob/master/PROTOCOL.md) 
for read conformance and integration testing across 
Delta Lake implementations (Apache Iceberg, Delta Kernel, Delta Standalone, Spark, Flink, Trino, DuckDB, `delta-rs`, etc.).

`delta-verification` contains 2 main logical parts. The first is static [Delta Lake](https://delta.io/) golden/reference tables, 
and the second is a lightweight Java helper (`io.github.vladislav-sidorovich:delta-verification`) published
into a Maven Central JAR to simplify testing in Delta readers.

The Delta protocol takes precedence over known writers: if a table invariant is allowed by the protocol - even if no known writer produces it - it is still a valid scenario in this repository. Consult the Delta protocol
whenever creating, inspecting, or validating `_delta_log/` commits, checkpoints, protocol versions (`minReaderVersion`, `minWriterVersion`), 
or table features (`readerFeatures`, `writerFeatures`).

## 2. Repository Structure

```text
.
├── .github/workflows/
│   ├── ci.yml                                        # CI matrix (Java 17 & 21): ./gradlew check publishToMavenLocal
│   └── publish.yml                                   # Tag (v*.*.*) & manual Maven Central release workflow
├── build.gradle                                      # Gradle build, Java 8/17 compilation, validateFixtures, publishing
├── gradle.properties                                 # GROUP, POM_ARTIFACT_ID, VERSION_NAME, JVM args
├── settings.gradle                                   # Gradle settings (preserves ._*.crc & %/# partition paths)
├── dev/
│   ├── generate_index.py                             # Regenerates src/main/resources/delta-verification/index.json
│   └── validate_fixtures.py                          # Validates index.json matches golden/ 1:1
├── src/
│   ├── main/
│   │   ├── java/io/github/vladislavsidorovich/deltaverification/
│   │   │   ├── DeltaTableInfo.java                   # Immutable fixture metadata model
│   │   │   ├── DeltaVerificationTables.java          # Zero-dependency discovery & extraction API
│   │   │   └── JsonIndexParser.java                  # Minimal stdlib-only parser for index.json
│   │   └── resources/
│   │       ├── delta-verification/index.json         # Generated machine-readable fixture catalog
│   │       └── golden/                               # Static Delta Lake golden tables & negative fixtures
│   └── test/
│       └── java/io/github/vladislavsidorovich/deltaverification/
│           └── DeltaVerificationTablesTest.java      # Discovery, metadata, license & byte-exact JAR extraction tests
├── CONTRIBUTING.md                                   # Contributor workflow for adding/updating fixtures
├── LICENSE                                           # MIT License + Apache-2.0 text for upstream golden tables
├── NOTICE                                            # Upstream Delta Lake & Apache Spark attribution notices
└── README.md                                         # User-facing documentation & Maven/Gradle coordinates
```

### Build & Verification Toolchain

- **Gradle Wrapper (`./gradlew`):** Gradle `8.14.5` (`gradle/wrapper/gradle-wrapper.properties`). Always use `./gradlew`, not a system `gradle` binary.
- **Java:**
  - Build toolchain is **JDK 17** (`build.gradle`); CI (`.github/workflows/ci.yml`) validates on **JDK 17** and **JDK 21**.
  - Production code (`src/main/java`) compiles with **`options.release = 8`** and must have **zero runtime dependencies**. Do not add third-party libraries to `implementation`/`api` or use Java 9+ APIs in `src/main/java` (JSON parsing is intentionally implemented via the custom `JsonIndexParser`).
  - Test code (`src/test/java`) compiles with **`options.release = 17`** and uses JUnit Jupiter (`org.junit:junit-bom:5.14.4`).
- **Python 3 (stdlib only; 3.12 in CI):** Used by `dev/generate_index.py` and `dev/validate_fixtures.py`. The Gradle `validateFixtures` task invokes `python3 dev/validate_fixtures.py` automatically during `./gradlew check`.
- **Publishing Plugin:** `com.vanniktech.maven.publish` (`0.34.0`) targeting the Sonatype Central Portal (`publishAndReleaseToMavenCentral`).
- **Archive & Resource Invariants (`settings.gradle`, `build.gradle`):**
  - `settings.gradle` removes Ant's default excludes (`**/._*`, `**/%*%`, `**/#*#`) so Hadoop checksum files (e.g., `._last_checkpoint.crc`) and partition directories with `%` or `#` are never stripped from the JAR. **Do not remove these lines.**
  - `build.gradle` enforces reproducible JARs (`preserveFileTimestamps = false`, `reproducibleFileOrder = true`) and embeds root `LICENSE` and `NOTICE` under `META-INF/` (verified by unit tests).

### Key Paths & Rules

- **`src/main/resources/delta-verification/index.json`**
  - Machine-readable catalog (`schemaVersion: 1`) consumed by both `DeltaVerificationTables` and non-JVM clients.
  - **Do not hand-edit generated fields** (`files`, protocol versions, features, checkpoint flags). Always regenerate via:
    ```bash
    python3 dev/generate_index.py
    ```
- **`src/main/resources/golden/`**
  - Existing tables in `delta-io/delta` are immutable: you may add or remove tables, but do not edit existing ones.
  - When adding/removing fixtures, update hardcoded counts in `DeltaVerificationTablesTest.java` (Delta tables, total fixtures, min file count) and `README.md`, then run `./gradlew check`.

## 3. Building & Publishing to Maven Central

### Local Build & Verification

Run the full verification suite before committing or releasing:

```bash
# Compile (Java 8 main / Java 17 test), build JAR, run JUnit + isolated JAR byte-for-byte extraction tests, and validate index.json
./gradlew check

# Install artifact locally to ~/.m2/repository for downstream testing
./gradlew publishToMavenLocal
```

### Preparing a Release

1. If fixtures changed, regenerate the index and update fixture counts in `DeltaVerificationTablesTest.java` and `README.md`:
   ```bash
   python3 dev/generate_index.py
   ./gradlew check
   ```
2. Update the version in:
   - `gradle.properties` (`VERSION_NAME=X.Y.Z`)
   - `README.md` (Maven, Gradle Groovy DSL, and Gradle Kotlin DSL dependency snippets)
3. Commit and push to `main`, and confirm `.github/workflows/ci.yml` passes on both Java 17 and Java 21.

### Publishing to Maven Central

Publishing is automated via `.github/workflows/publish.yml` to the [Sonatype Central Portal](https://central.sonatype.com/) under coordinates `io.github.vladislav-sidorovich:delta-verification`.

- **Release via Git tag:**
  ```bash
  git tag vX.Y.Z
  git push origin vX.Y.Z
  ```
  Tags matching `v*.*.*` trigger `.github/workflows/publish.yml`, which strips the leading `v` and runs:
  ```bash
  ./gradlew check publishAndReleaseToMavenCentral -PVERSION_NAME="X.Y.Z" --no-configuration-cache --stacktrace
  ```
