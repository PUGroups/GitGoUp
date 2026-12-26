#!/usr/bin/env python3
"""Fails when a native library in an APK or AAB cannot run on a device with 16 KB memory pages (Google Play rule)."""
import struct
import sys
import zipfile

PT_LOAD = 1
NEEDED = 16384
bad = []
checked = 0

with zipfile.ZipFile(sys.argv[1]) as z:
    for name in z.namelist():
        if not name.endswith(".so"):
            continue
        # Only the 64 bit ABIs matter for 16 KB devices.
        if "arm64-v8a" not in name and "x86_64" not in name:
            continue
        data = z.read(name)
        if data[:4] != b"\x7fELF" or data[4] != 2:
            continue
        phoff, = struct.unpack_from("<Q", data, 0x20)
        phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
        aligns = []
        for i in range(phnum):
            base = phoff + i * phentsize
            p_type, = struct.unpack_from("<I", data, base)
            if p_type == PT_LOAD:
                aligns.append(struct.unpack_from("<Q", data, base + 48)[0])
        checked += 1
        ok = bool(aligns) and min(aligns) >= NEEDED
        print(("ok   " if ok else "FAIL ") + name + "  align=" + ",".join(hex(a) for a in aligns))
        if not ok:
            bad.append(name)

print(f"{checked} native 64-bit libraries checked" if checked else "No native libraries: nothing to align")
if bad:
    print("Not 16 KB aligned:", *bad, sep="\n  ")
    sys.exit(1)
