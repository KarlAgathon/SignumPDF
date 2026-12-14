# PdfBox-Android loads resources and font/encoding tables by name; keep the whole engine.
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn com.gemalto.jp2.**
-dontwarn javax.xml.**
-dontwarn org.w3c.dom.**
# ML Kit ships its own consumer rules; keep text recognition entry points defensively.
-keep class com.google.mlkit.vision.text.** { *; }
-dontwarn com.google.mlkit.**

# Java names are part of the OpenCV JNI interface.
-keep class org.opencv.** { native <methods>; }

# beta.25 (owner crash 14.12.2026, "JNI DETECTED ERROR: java_class == null" in OrtSession.run): ONNX Runtime's native
# code looks up its Java classes and fields by name, so R8 must not rename or remove any of them.
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
