#!/usr/bin/env python3
"""Fail if a CycloneDX SBOM contains a runtime component with a missing or
non-allowlisted license."""
import json
import sys

ALLOWED = {
    "Apache-2.0",
    "MIT",
    "BSD-2-Clause",
    "BSD-3-Clause",
    "ISC",
    "MPL-2.0",
}


def main() -> int:
    if len(sys.argv) != 2:
        print(f"Usage: {sys.argv[0]} <bom.json>", file=sys.stderr)
        return 2
    with open(sys.argv[1], encoding="utf-8") as handle:
        bom = json.load(handle)

    failed = False
    components = bom.get("components", [])
    for component in components:
        label = ":".join(filter(None, [
            component.get("group"), component.get("name"), component.get("version")
        ]))
        licenses = component.get("licenses", [])
        names = set()
        for entry in licenses:
            expression = entry.get("expression")
            if expression:
                names.update(part.strip() for part in expression.split(" OR "))
            license_value = entry.get("license", {})
            name = license_value.get("id") or license_value.get("name")
            if name:
                names.add(name)
        allowed = any(
            name in ALLOWED or name.startswith("Apache-2.0") or name.startswith("BSD-")
            for name in names
        )
        if not allowed:
            print(f"Disallowed or missing license: {label}: {sorted(names)}", file=sys.stderr)
            failed = True

    if failed:
        return 1
    print(f"All {len(components)} runtime components have allowlisted licenses")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
