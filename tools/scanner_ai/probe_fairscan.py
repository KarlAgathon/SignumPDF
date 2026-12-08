"""Run in an isolated Python environment: pip install numpy ai-edge-litert.
No signing credentials or personal documents required. Does not bundle the model.
"""
import hashlib
import pathlib
import urllib.request
import numpy as np
from ai_edge_litert.interpreter import Interpreter

URL = "https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite"
def main():
    path = pathlib.Path("fairscan-segmentation-model.tflite")
    if not path.exists():
        with urllib.request.urlopen(URL, timeout=60) as response:
            data = response.read(4921041)
        if len(data) != 4921040 or data[4:8] != b"TFL3":
            raise ValueError("Unexpected model file")
        path.write_bytes(data)
    data = path.read_bytes()
    if len(data) != 4921040 or data[4:8] != b"TFL3":
        raise ValueError("Unexpected model file")
    print("SHA256:", hashlib.sha256(data).hexdigest())
    interpreter = Interpreter(model_path=str(path), num_threads=2)
    interpreter.allocate_tensors()
    inputs = interpreter.get_input_details()
    outputs = interpreter.get_output_details()
    print("Inputs:", inputs)
    print("Outputs:", outputs)
    for spec in inputs:
        interpreter.set_tensor(spec["index"], np.zeros(spec["shape"], dtype=spec["dtype"]))
    interpreter.invoke()
    for spec in outputs:
        result = interpreter.get_tensor(spec["index"])
        if not np.isfinite(result).all():
            raise ValueError("Nonfinite inference result")
        print("Output:", result.shape, result.dtype, result.min(), result.max())
    print("Runtime smoke test passed; accuracy and preprocessing not yet validated.")

if __name__ == "__main__":
    main()
