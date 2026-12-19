#!/usr/bin/env bash
# Fail if a Linux shared library requires a GLIBC symbol version newer than the
# allowed portability baseline.
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 ]]; then
    echo "Usage: $0 <shared-library> [max-glibc-version, default 2.28]" >&2
    exit 2
fi

library=$1
max_allowed=${2:-2.28}

if [[ ! -f "$library" ]]; then
    echo "Shared library not found: $library" >&2
    exit 1
fi

if ! command -v objdump >/dev/null 2>&1; then
    echo "objdump is required to inspect GLIBC symbol versions" >&2
    exit 1
fi

highest=$(
    objdump -T "$library" \
        | grep -o 'GLIBC_[0-9][0-9.]*' \
        | sed 's/^GLIBC_//' \
        | sort -V \
        | tail -n 1
)

if [[ -z "$highest" ]]; then
    echo "No GLIBC symbol versions found in $library"
    exit 0
fi

echo "GLIBC baseline for $library: $highest (allowed <= $max_allowed)"

if [[ "$(printf '%s\n%s\n' "$max_allowed" "$highest" | sort -V | tail -n 1)" != "$max_allowed" ]]; then
    echo "ERROR: $library requires GLIBC_$highest, newer than baseline GLIBC_$max_allowed" >&2
    exit 1
fi
