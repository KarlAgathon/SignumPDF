"""Check the exact native libraries in the built Android application."""
import hashlib
import struct
import sys
import zipfile

import os
# beta builds are arm64 only (owner phone, delivery size limit); every release build keeps all four ABIs
abis = {"arm64-v8a"} if os.environ.get("GITHUB_REF", "").startswith("refs/heads/beta-") else {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}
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
