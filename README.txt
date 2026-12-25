uvdoc.onnx: the UVDoc page unwarping network (github.com/tanguymagne/UVDoc, MIT licence beside this file),
exported without changes to its weights from model/best_model.pkl to ONNX (opset 17).
Input: image 1x3x712x488, RGB 0..1. Output: grid 1x2x45x31, where to read each point of the flat page (-1..1).
