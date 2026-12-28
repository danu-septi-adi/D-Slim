# Panduan opsional `qpdf` (C++ native) untuk PDF lossless

`QpdfLosslessOptimizer.kt` sudah terpasang di alur `PdfCompressor.kt`. Kalau library native-nya belum dibundel di APK, aplikasi tetap jalan memakai `PdfRenderer` + `PdfDocument` bawaan Android, dan PDF bertanda tangan digital (`/Sig`, `/ByteRange`) tetap otomatis dilewati.

## Langkah mengaktifkan `qpdf`

1. Siapkan Android NDK (`26+`) dan CMake (`3.22.1+`).
2. Taruh source atau prebuilt `qpdf` + `zlib` di `app/src/main/cpp/` untuk `arm64-v8a` dan `armeabi-v7a`.
3. Tambahkan wrapper JNI `qpdf_jni.cpp`:

```cpp
#include <jni.h>
#include <qpdf/QPDF.hh>
#include <qpdf/QPDFWriter.hh>

extern "C" JNIEXPORT jint JNICALL
Java_com_dslim_storageslimmer_domain_engine_QpdfLosslessOptimizer_nativeOptimizePdf(
    JNIEnv* env, jclass, jstring jIn, jstring jOut) {
    const char* inPath = env->GetStringUTFChars(jIn, nullptr);
    const char* outPath = env->GetStringUTFChars(jOut, nullptr);
    int result = 1;
    try {
        QPDF qpdf;
        qpdf.processFile(inPath);
        QPDFWriter writer(qpdf, outPath);
        writer.setStreamDataMode(qpdf_s_compress);
        writer.setRecompressFlate(true);
        writer.setObjectStreamMode(qpdf_o_generate);
        writer.setLinearization(true);
        writer.write();
        result = 0;
    } catch (...) {
        result = 1;
    }
    env->ReleaseStringUTFChars(jIn, inPath);
    env->ReleaseStringUTFChars(jOut, outPath);
    return result;
}
```

4. Aktifkan `externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }` di `app/build.gradle.kts`.
5. Setelah APK dibangun ulang, `QpdfLosslessOptimizer.isAvailable()` akan mengembalikan `true` sehingga teks di PDF hasil kompresi tetap bisa diseleksi.
