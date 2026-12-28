# Integrasi Opsional `qpdf` (Native C++) untuk Optimasi PDF Lossless

`QpdfLosslessOptimizer.kt` sudah siap terhubung ke `PdfCompressor.kt`. Tanpa binary native, aplikasi tetap berjalan normal memakai fallback Android Native (`PdfRenderer` + `PdfDocument`) dan tetap mem-block PDF bertanda tangan digital (`/Sig` / `/ByteRange`).

## Langkah Mengaktifkan `qpdf` Native

1. Siapkan Android NDK (`26+`) & CMake (`3.22.1+`).
2. Tambahkan dependensi `qpdf` + `zlib` ke `app/src/main/cpp/` (submodul git atau prebuilt `.a`/`.so` untuk `arm64-v8a` & `armeabi-v7a`).
3. Buat wrapper JNI `qpdf_jni.cpp`:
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
5. Saat APK dijalankan, `QpdfLosslessOptimizer.isAvailable()` akan otomatis bernilai `true` dan menjaga teks PDF tetap *searchable*.
