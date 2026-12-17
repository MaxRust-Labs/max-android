"""Install a debug APK on a dedicated test device and check offline startup."""
import argparse
import hashlib
from pathlib import Path
import subprocess
import time
import xml.etree.ElementTree as ET
import zipfile


PACKAGE = "dev.maxgram.app.debug"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--serial", required=True, help="Dedicated test device with no saved account")
    args = parser.parse_args()

    def adb(*cmd):
        return subprocess.check_output(
            ["adb", "-s", args.serial, *cmd], timeout=120
        ).decode("utf-8", errors="replace").strip()

    with zipfile.ZipFile(args.apk) as archive:
        archive.getinfo("lib/arm64-v8a/libmax_android_ffi.so")
    checksum = args.apk.with_suffix(".apk.sha256")
    with args.apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if checksum.exists() and digest != checksum.read_text().split()[0]:
        raise SystemExit("APK checksum mismatch")
    print("SHA-256", digest)
    if "arm64-v8a" not in adb("shell", "getprop", "ro.product.cpu.abilist").split(","):
        raise SystemExit("Device cannot run arm64-v8a")
    if adb("shell", "getprop", "sys.boot_completed") != "1":
        raise SystemExit("Wait for device boot")
    print(adb("install", "-r", str(args.apk)))
    for run in range(2):
        adb("shell", "am", "start", "-S", "-W", "-n", PACKAGE + "/dev.maxgram.app.MainActivity")
        for _ in range(8):
            time.sleep(2)
            # Inspect only in memory. Never print the UI tree or save account data.
            output = adb("exec-out", "uiautomator", "dump", "/dev/tty")
            start = output.find("<hierarchy")
            end = output.rfind("</hierarchy>")
            if start < 0 or end < 0:
                continue
            tree = ET.fromstring(output[start:end + len("</hierarchy>")])
            labels = {n.get("text") for n in tree.iter("node") if n.get("package") == PACKAGE}
            if "Получить код" in labels and "Телефон" in labels:
                print("Login screen OK, launch", run + 1)
                break
        else:
            raise SystemExit("Login form not found on the test device")


if __name__ == "__main__":
    main()
