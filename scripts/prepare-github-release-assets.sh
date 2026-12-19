#!/usr/bin/env bash
# Assemble GitHub Release assets from downloaded workflow artifacts.
#
# Usage: prepare-github-release-assets.sh <version-without-v> [artifact-root]
#
# Expected layout under artifact-root (default: release):
#   cli/<platform artifact dirs>/
#   native/<platform artifact dirs>/
#   java/<Java JARs, possibly nested in artifact directories>/
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 ]]; then
    echo "Usage: $0 <version-without-v> [artifact-root]" >&2
    exit 2
fi

version="${1#v}"
root="${2:-release}"
cli_root="${root}/cli"
native_root="${root}/native"
java_root="${root}/java"
assets="${root}/assets"

mkdir -p "$assets"

for platform in linux-x86-64 linux-aarch64 darwin-x86-64 darwin-aarch64 win32-x86-64; do
    dir="${cli_root}/pdfa-cli-${platform}"
    if [[ "$platform" == "win32-x86-64" ]]; then
        src="$(find "$dir" -type f -name 'pdfa.exe' | head -n 1)"
        test -n "$src"
        cp "$src" "${assets}/pdfa-${version}-${platform}.exe"
    else
        src="$(find "$dir" -type f -name 'pdfa' | head -n 1)"
        test -n "$src"
        cp "$src" "${assets}/pdfa-${version}-${platform}"
        chmod +x "${assets}/pdfa-${version}-${platform}"
    fi
done

for platform in linux-x86-64 linux-aarch64 darwin-x86-64 darwin-aarch64 win32-x86-64; do
    dir="${native_root}/pdfa-native-${platform}"
    case "$platform" in
        linux-*) lib="libpdfa_ffi.so"; ext="so" ;;
        darwin-*) lib="libpdfa_ffi.dylib"; ext="dylib" ;;
        win32-*) lib="pdfa_ffi.dll"; ext="dll" ;;
    esac
    src="$(find "$dir" -type f -name "$lib" | head -n 1)"
    test -n "$src"
    cp "$src" "${assets}/pdfa_ffi-${version}-${platform}.${ext}"
done

for jar in \
    "pdfa-converter-${version}.jar" \
    "pdfa-converter-${version}-sources.jar" \
    "pdfa-converter-${version}-javadoc.jar" \
    "pdfa-converter-spring-boot-starter-${version}.jar"; do
    src="$(find "$java_root" -type f -name "$jar" | head -n 1)"
    if [[ -z "$src" ]]; then
        echo "Missing Java artifact: $jar (searched under $java_root)" >&2
        find "$java_root" -type f -print >&2 || true
        exit 1
    fi
    cp "$src" "${assets}/"
done

# Smoke test that the Linux x86-64 CLI artifact actually runs.
"${assets}/pdfa-${version}-linux-x86-64" --version

(
    cd "$assets"
    sha256sum -- * > SHA256SUMS
)

find "$assets" -maxdepth 1 -type f -printf '%f\n' | sort
