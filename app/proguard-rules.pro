# Uygulama yansıma (reflection) kullanmıyor; manifestteki bileşenler R8 tarafından otomatik korunur.
-keepattributes SourceFile,LineNumberTable
# ONNX Runtime: JNI yerel koddan sınıf ve alanlara adla erişir
-keep class ai.onnxruntime.** { *; }
