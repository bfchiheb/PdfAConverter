#!/usr/bin/env python3
"""Query the OSV API using Maven coordinates from a CycloneDX SBOM."""
import json
import sys
import urllib.request


def post_json(url, payload):
    request = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def main() -> int:
    if len(sys.argv) != 2:
        print(f"Usage: {sys.argv[0]} <bom.json>", file=sys.stderr)
        return 2
    with open(sys.argv[1], encoding="utf-8") as handle:
        bom = json.load(handle)
    components = [
        component for component in bom.get("components", [])
        if component.get("group") and component.get("name") and component.get("version")
    ]
    if not components:
        print(f"No Maven components found in {sys.argv[1]}", file=sys.stderr)
        return 1

    payload = {
        "queries": [
            {
                "package": {
                    "ecosystem": "Maven",
                    "name": f"{component['group']}:{component['name']}",
                },
                "version": component["version"],
            }
            for component in components
        ]
    }
    response = post_json("https://api.osv.dev/v1/querybatch", payload)
    findings = []
    for component, result in zip(components, response.get("results", [])):
        for vulnerability in result.get("vulns", []):
            findings.append((component, vulnerability.get("id", "unknown")))
    if findings:
        for component, vulnerability_id in findings:
            print(
                f"Vulnerability {vulnerability_id}: "
                f"{component['group']}:{component['name']}:{component['version']}",
                file=sys.stderr,
            )
        return 1
    print(f"No known OSV vulnerabilities for {len(components)} components")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
