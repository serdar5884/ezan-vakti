# Uygulama yansıma (reflection) kullanmıyor; manifestteki bileşenler R8 tarafından otomatik korunur.
-keepattributes SourceFile,LineNumberTable
# ONNX Runtime: JNI yerel koddan sınıf ve alanlara adla erişir
-keep class ai.onnxruntime.** { *; }

# Google ile giriş (Credential Manager)
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
