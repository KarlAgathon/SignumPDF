"""Check the exact native libraries in the built Android application."""
import hashlib
import struct
import sys
import zipfile

import os
# beta builds are arm64 only only when built with SIGNUM_ARM64_ONLY=true; the full owner update (14.12.2026,
# "full update od 400+ mb") and every release build keep all four ABIs
abis = {"arm64-v8a"} if os.environ.get("SIGNUM_ARM64_ONLY", "") == "true" else {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}
# 1.4.4: per-processor APKs (SIGNUM_ABIS=arm64-v8a or armeabi-v7a) carry exactly that ABI
if os.environ.get("SIGNUM_ABIS", "").strip():
    abis = {a.strip() for a in os.environ["SIGNUM_ABIS"].split(",") if a.strip()}
with zipfile.ZipFile(sys.argv[1]) as apk:
    files = [name for name in apk.namelist() if name.startswith("lib/") and name.endswith(".so")]
    assert {name.split("/")[1] for name in files} == abis
    model = apk.read("assets/ocr/srp.traineddata")
    assert hashlib.sha256(model).hexdigest() == "b090f9bb22366d9b4b0cb6baa2136c4f75e992ddba01ecb78240896e359e4072"
    for abi in abis:
        for lib in ("libopencv_java4.so", "libc++_shared.so", "libtesseract.so", "libleptonica.so", "libjpeg.so", "libpngx.so", "libtensorflowlite_jni.so"):
            assert files.count(f"lib/{abi}/{lib}") == 1
    for name in sorted(files):
        header = apk.read(name)
        assert header[:4] == b"\x7fELF" and header[5] == 1
        wide = header[4] == 2
        offset = struct.unpack_from("<Q" if wide else "<I", header, 32 if wide else 28)[0]
        size, count = struct.unpack_from("<HH", header, 54 if wide else 42)
        loads = [i for i in range(offset, offset + size * count, size)
                 if struct.unpack_from("<I", header, i)[0] == 1]
        alignment = min(struct.unpack_from("<Q" if wide else "<I", header, i + (48 if wide else 28))[0] for i in loads)
        print(name, "minimum LOAD alignment", alignment)
        if wide and alignment < 16384:
            raise ValueError(f"{name} cannot load on a 16 KB Android device")
