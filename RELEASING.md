# Releasing to Maven Central

Releases are tag-driven by `.github/workflows/release.yml`. Pushing a `v*` tag
(for example `v0.2.0`) signs and publishes `pdfa-converter` and
`pdfa-converter-spring-boot-starter` to Maven Central, verifies clean consumption
from Maven Central, and creates a GitHub Release with the Java artifacts.

## Prerequisites

1. Confirm ownership of `tn.technes` in the Sonatype Central Portal.
2. Publish the GPG signing key and configure repository secrets:
   - `GPG_PRIVATE_KEY`
   - `GPG_PASSPHRASE`
   - `MAVEN_CENTRAL_USERNAME`
   - `MAVEN_CENTRAL_PASSWORD`

## Release flow

1. Ensure `develop` is green, including the veraPDF conformance job.
2. Update `CHANGELOG.md`, `README.md`, and version references for the release.
3. Create and push the tag:

   ```bash
   git tag -a v0.2.0 -m "Release v0.2.0"
   git push origin v0.2.0
   ```

4. The release workflow:
   - runs release preflight checks (core verify/japicmp, integration tests,
     starter tests, veraPDF conformance, SBOM license and OSV scans) before
     publication; publishing is blocked if preflight fails,
   - sets Maven versions from the tag (committed POMs remain on snapshots),
   - publishes the core library and then the Spring Boot starter,
   - attaches the Java JARs, sources, Javadocs and `SHA256SUMS` to the GitHub
     Release,
   - verifies clean consumption of both published artifacts with plain Java and
     Spring Boot examples.

`conformance-tests` is test-only and is never deployed.

## Local release dry run

```bash
./mvnw -B -f bindings/java/pom.xml -Prelease verify -Dgpg.skip=true
./mvnw -B -f bindings/spring-boot-starter/pom.xml -Prelease verify -Dgpg.skip=true
```

Publishing uses `MAVEN_GPG_PASSPHRASE` and the `central` server entry in Maven
`settings.xml` for authentication.
