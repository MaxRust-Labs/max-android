"""Reject unexpected APK contents before publishing CI artifacts."""
import sys
import zipfile

from check_repository import SENSITIVE

BRIDGE = "lib/arm64-v8a/libmax_android_ffi.so"


def verify(archive):
    names = archive.namelist()
    if len(set(names)) != len(names):
        raise ValueError("Duplicate APK entries")
    if archive.testzip() is not None:
        raise ValueError("APK CRC check failed")
    for name in names:
        if SENSITIVE.search(name):
            raise ValueError("Private or nested package file in APK")
        if name.startswith("lib/") and not name.startswith("lib/arm64-v8a/"):
            raise ValueError("Unexpected native ABI in APK")
    for required in ("AndroidManifest.xml", "classes.dex", BRIDGE):
        if required not in names or not archive.getinfo(required).file_size:
            raise ValueError(f"Missing or empty {required}")
    with archive.open(BRIDGE) as stream:
        header = stream.read(20)
    # ELF64, little endian, shared object, EM_AARCH64.
    if header[:6] != b"\x7fELF\x02\x01" or header[16:20] != b"\x03\x00\xb7\x00":
        raise ValueError("FFI bridge is not an arm64 shared library")


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as apk:
        verify(apk)
    print("APK contents verified")
