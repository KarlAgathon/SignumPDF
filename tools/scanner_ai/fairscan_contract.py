"""Offline validation of the pinned FairScan model; no signing credentials required."""
import hashlib
import pathlib
import tempfile
import time
import urllib.request
import numpy as np
from ai_edge_litert.interpreter import Interpreter

URL = "https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite"
SHA256 = "96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2"

def main():
    with tempfile.TemporaryDirectory() as tmp:
        path = pathlib.Path(tmp) / "model.tflite"
        urllib.request.urlretrieve(URL, path)
        assert hashlib.sha256(path.read_bytes()).hexdigest() == SHA256
        engine = Interpreter(model_path=str(path), num_threads=2)
        engine.allocate_tensors()
        inp, out = engine.get_input_details()[0], engine.get_output_details()[0]
        assert tuple(inp["shape"]) == (1, 256, 256, 3)
        assert tuple(out["shape"]) == (1, 256, 256, 1)
        assert inp["dtype"] == out["dtype"] == np.float32
        scenes = (
            ("dark", 45, 240, (35, 40, 220, 210)),
            ("light", 190, 235, (70, 25, 180, 230)),
            ("landscape", 110, 205, (25, 85, 230, 170)),
            ("textured_receipt", 155, (222, 213, 183), (103, 26, 150, 233)),
            ("empty", 160, 0, None),
        )
        timings = []
        yy, xx = np.indices((256, 256))
        for name, bg, fg, rect in scenes:
            rgb = np.full((256, 256, 3), bg, dtype=np.uint8)
            if name == "textured_receipt":
                pattern = bg + 18 * np.sin(xx / 3) * np.sin(yy / 4)
                rgb[:] = pattern[:, :, None].astype(np.uint8)
            truth = np.zeros((256, 256), dtype=bool)
            if rect is not None:
                x0, y0, x1, y1 = rect
                truth[y0:y1, x0:x1] = True
                rgb[truth] = fg
                for y in range(y0 + 12, y1 - 8, 12):
                    rgb[y:y + 2, x0 + 8:x1 - 8] = 65
            engine.set_tensor(inp["index"], (rgb.astype(np.float32)[None] - 127.5) / 127.5)
            for _ in range(5):
                start = time.perf_counter()
                engine.invoke()
                timings.append((time.perf_counter() - start) * 1000)
            logits = engine.get_tensor(out["index"])[0, :, :, 0]
            assert np.isfinite(logits).all()
            for threshold in (0.0, 0.5):
                mask = logits >= threshold
                if rect is None:
                    print(f"{name} threshold={threshold} foreground_fraction={mask.mean():.3f}")
                else:
                    iou = np.count_nonzero(mask & truth) / max(1, np.count_nonzero(mask | truth))
                    print(f"{name} threshold={threshold} IoU={iou:.3f} mask_fraction={mask.mean():.3f}")
        p50, p95 = np.percentile(timings[1:], [50, 95])
        print(f"Linux inference only: p50={p50:.1f} ms, p95={p95:.1f} ms")
        print("Synthetic probe complete; printed IoU is diagnostic, not an accuracy certification.")

if __name__ == "__main__":
    main()
