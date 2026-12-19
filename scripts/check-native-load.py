#!/usr/bin/env python3
"""Smoke-test that the compiled pdfa_ffi shared library loads and runs."""

import ctypes
import os
import platform
import sys


def main() -> int:
    if len(sys.argv) != 2:
        print(f"Usage: {sys.argv[0]} <path-to-pdfa-ffi-library>", file=sys.stderr)
        return 2

    library_path = sys.argv[1]
    lib = ctypes.CDLL(library_path, mode=os.RTLD_NOW | os.RTLD_LOCAL)

    lib.pdfa_converter_version.restype = ctypes.c_void_p
    lib.pdfa_converter_version.argtypes = []
    lib.pdfa_free_string.argtypes = [ctypes.c_void_p]
    lib.pdfa_free_string.restype = None

    version_ptr = lib.pdfa_converter_version()
    if not version_ptr:
        print("pdfa_converter_version returned NULL", file=sys.stderr)
        return 1

    try:
        version = ctypes.string_at(version_ptr).decode("utf-8")
    finally:
        lib.pdfa_free_string(version_ptr)

    if not version:
        print("pdfa_converter_version returned an empty string", file=sys.stderr)
        return 1

    os_name = platform.platform()
    libc_name, libc_version = platform.libc_ver()
    print(f"Loaded pdfa_ffi {version} on {os_name} ({libc_name} {libc_version})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
