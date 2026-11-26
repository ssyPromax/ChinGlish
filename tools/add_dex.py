#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Insert classes.dex into an APK produced by aapt2, preserving zip entry compression."""
import sys
import zipfile


def main():
    if len(sys.argv) != 4:
        print("usage: add_dex.py in.apk classes.dex out.apk")
        return 2
    src, dex_path, out = sys.argv[1], sys.argv[2], sys.argv[3]
    dex_bytes = open(dex_path, "rb").read()
    with zipfile.ZipFile(src, "r") as zin, zipfile.ZipFile(out, "w") as zout:
        for info in zin.infolist():
            if info.filename.endswith("/"):
                continue
            if info.filename == "classes.dex":
                continue
            data = zin.read(info.filename)
            new_info = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            new_info.compress_type = info.compress_type
            new_info.external_attr = info.external_attr
            new_info.internal_attr = info.internal_attr
            new_info.create_system = info.create_system
            new_info.flag_bits = info.flag_bits
            zout.writestr(new_info, data)
        dex_info = zipfile.ZipInfo("classes.dex", date_time=(2026, 1, 1, 0, 0, 0))
        dex_info.compress_type = zipfile.ZIP_DEFLATED
        dex_info.external_attr = 0o644 << 16
        zout.writestr(dex_info, dex_bytes)
    print("wrote", out, "with classes.dex (%d bytes)" % len(dex_bytes))
    return 0


if __name__ == "__main__":
    sys.exit(main())
