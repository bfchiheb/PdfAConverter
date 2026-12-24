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
   - skips any module whose release POM is already visible on Maven Central,
     publishes the core library and then the Spring Boot starter using Central
     auto-publishing, and returns as soon as each bundle is uploaded,
   - waits for Maven Central synchronization and verifies clean consumption of
     both published artifacts with plain Java and Spring Boot examples,
   - attaches the Java JARs, sources, Javadocs and `SHA256SUMS` to the GitHub
     Release.

`conformance-tests` is test-only and is never deployed.

## Recovering an interrupted publication

Maven Central deployments are immutable once published. If the publish job
fails after uploading a bundle, check the deployment ID logged by Maven on the
[Central Portal deployments page](https://central.sonatype.com/publishing/deployments):

- `PUBLISHED`: wait until the artifacts appear on Maven Central, then re-run the
  Release workflow. Modules already on Maven Central are skipped and only the
  missing module is published.
- `FAILED`: inspect and fix the validation error, drop the failed deployment,
  then re-tag a fixed commit and re-run the Release workflow.
- `PENDING`, `VALIDATING`, or `PUBLISHING`: do not re-upload; wait for the
  deployment to reach a terminal state before re-running.

The workflow waits up to two hours for published artifacts to synchronize to
Maven Central before failing the consumption verification.

## Local release dry run

```bash
./mvnw -B -f bindings/java/pom.xml -Prelease verify -Dgpg.skip=true
./mvnw -B -f bindings/spring-boot-starter/pom.xml -Prelease verify -Dgpg.skip=true
```

Publishing uses `MAVEN_GPG_PASSPHRASE` and the `central` server entry in Maven
`settings.xml` for authentication.
