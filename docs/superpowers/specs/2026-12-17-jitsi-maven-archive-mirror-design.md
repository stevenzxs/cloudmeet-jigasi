# Jitsi Maven Archive Mirror Design

## Intent

Restore Jigasi builds by keeping `ghproxy.stevenzxs.cn` as the transport while directing Jitsi release and snapshot requests to the official `jitsi-maven-repository-archive` paths, where the legacy artifacts used by this project are available.

## Goals and constraints

- Change only the release and snapshot mirror URLs in `docker/maven-settings.xml`.
- Keep the existing `ghproxy.stevenzxs.cn` transport and Central mirror unchanged.
- Verify with the full Maven install build.
- Do not push, trigger a release, or deploy as part of this change.

## Approaches

- **Keep current URL:** rejected because the equivalent current-repository artifact path returns 404 upstream and HubProxy responds `403 Content type not allowed`.
- **Use archive URLs directly:** previously resolved dependencies locally, but bypasses the existing acceleration proxy.
- **Recommended: archive paths through ghproxy:** preserves the current proxy while using the verified archive source; make only the two URL changes and run the full build.

## Verification

Run `mvn -s docker/maven-settings.xml -Dmaven.wagon.http.retryHandler.count=1 --batch-mode -DskipTests -Dassembly.skipAssembly=false install`. Success requires Maven to report `BUILD SUCCESS`, including resolving legacy release and timestamped snapshot artifacts through ghproxy.
