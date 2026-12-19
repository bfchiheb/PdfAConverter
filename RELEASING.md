# Releasing to Maven Central

Releases are tag-driven by `.github/workflows/release.yml`. Pushing a tag matching
`v*` (for example `v0.1.0`) builds the native libraries for every supported
platform, signs the Java artifacts, publishes both Maven modules through the
Sonatype Central Portal, and verifies clean-project consumption from Maven
Central.

## Prerequisites

1. **Maven Central namespace:** confirm ownership of groupId `tn.technes` in the
   Sonatype Central Portal. This must be completed before the first release.
2. **GPG signing key:** create a signing key and publish its public key to a
   keyserver such as `keys.openpgp.org` or `keyserver.ubuntu.com`.
3. **GitHub repository secrets:**

   | Secret | Description |
   |---|---|
   | `GPG_PRIVATE_KEY` | ASCII-armored private signing key (`gpg --armor --export-secret-keys <KEY_ID>`) |
   | `GPG_PASSPHRASE` | Passphrase for the signing key |
   | `MAVEN_CENTRAL_USERNAME` | Central Portal user-token username |
   | `MAVEN_CENTRAL_PASSWORD` | Central Portal user-token password |

## Release flow

1. Ensure `develop` is green and the release changes are approved/merged.
2. Update `CHANGELOG.md`, `README.md`, and any version references for the release.
   The release workflow derives the Maven version from the tag and updates the
   module POMs for the publish build automatically; committed POMs remain on
   the current `-SNAPSHOT` development version.
3. Create and push the release tag:

   ```bash
   git tag -a v0.1.0 -m "Release v0.1.0"
   git push origin v0.1.0
   ```

4. Watch the `Release` workflow:
   - **native:** builds Linux x86-64/ARM64 in `manylinux_2_28` containers (glibc
     <= 2.28), macOS Intel/Apple Silicon, and Windows x86-64; uploads all five
     JNA libraries and CLI binaries.
   - **publish:** stages the native libraries into `pdfa-converter`, imports the
     GPG key, configures Central Portal credentials in `~/.m2/settings.xml`,
     updates POM versions to the tag, and publishes `pdfa-converter` followed by
     `pdfa-converter-spring-boot-starter` using the `release` Maven profile.
   - **verify-consumption:** waits for both artifacts to appear on Maven Central,
     then builds and runs `examples/java-basic` and `examples/spring-boot-basic`
     with fresh empty local Maven repositories to confirm clean-project
     consumption of the published artifacts.
   - **github-release:** attaches the five CLI binaries, five native FFI
     libraries, Java JAR artifacts, and `SHA256SUMS` to a GitHub Release for the
     tag.

The separate `.github/workflows/docs.yml` workflow publishes Javadoc for the
Java library and Spring Boot starter to GitHub Pages. Enable **Settings → Pages
→ Build and deployment → GitHub Actions** in the repository before the first
release.

## Recovering GitHub Release creation

If Maven Central publication and consumption verification succeeded but the
GitHub Release asset step failed, **do not re-run the publish job** — released
Maven Central versions are immutable. After the workflow fix is on the default
branch, run **Actions → Recover GitHub Release → Run workflow** with:

- `tag`: the existing release tag, for example `v0.1.0`
- `source_run_id`: the ID of the original `Release` workflow run containing the
  native, CLI, and Java artifacts

The recovery workflow downloads those artifacts, assembles the assets with
`scripts/prepare-github-release-assets.sh`, and creates or updates the GitHub
Release without touching Maven Central.

## Published artifacts

Each Maven module publishes:

- the main JAR (including all five native libraries for `pdfa-converter`)
- `-sources.jar`
- `-javadoc.jar`
- the POM
- GPG `.asc` signatures and Central Portal checksums

Each `v*` tag also creates a GitHub Release containing:

- CLI executables for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64
- native FFI libraries for the same platforms
- `pdfa-converter` JAR, sources JAR, and Javadoc JAR
- `pdfa-converter-spring-boot-starter` JAR
- `SHA256SUMS` for all release assets

## Local release dry run

The `release` profile is opt-in so normal builds do not require a GPG key.
Before tagging, verify the release build locally:

```bash
cargo build --release -p pdfa-ffi

cd bindings/java
mvn -B -Prelease verify -Dgpg.skip=true

cd ../spring-boot-starter
mvn -B -Prelease verify -Dgpg.skip=true
```

The GPG signing and Central Publishing plugins are configured in the `release`
profile of both module POMs. Publishing uses `MAVEN_GPG_PASSPHRASE` for signing
and the `central` server entry in Maven `settings.xml` for authentication.
