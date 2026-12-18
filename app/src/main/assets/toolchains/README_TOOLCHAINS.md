# QODEX Offline Toolchains — Ghid de integrare Android Studio / NDK

Această mapă este pregătită pentru resursele locale ale compilatoarelor și interpretoarelor:

1. **TypeScript (`assets/toolchains/typescript.js`)**:
   - Copiază bundle-ul oficial `typescript.js` aici; modulul `TypeScriptRuntimeModule` îl încarcă automat și rulează transpilarea în `JavaScriptSandbox`.

2. **C & C++ (`app/src/main/jniLibs/arm64-v8a/` + `assets/toolchains/`)**:
   - `libqodex_clang.so`, `libqodex_clangpp.so`, `libc++_shared.so` în `jniLibs/arm64-v8a/`
   - Headerele standard în `assets/toolchains/c_sysroot/` și `assets/toolchains/cpp_sysroot/`
   - Activează `externalNativeBuild` în `app/build.gradle.kts` pentru `src/main/cpp/CMakeLists.txt`.

3. **Python (`Chaquopy` sau `libqodex_python3.so`)**:
   - Fie adaugi pluginul Gradle `com.chaquo.python` în Android Studio, fie plasezi `libqodex_python3.so` + stdlib în `jniLibs/arm64-v8a/`.

4. **PHP (`libqodex_php8.so`)**:
   - Plasează binarul PHP 8.x ARM64 cross-compilat în `app/src/main/jniLibs/arm64-v8a/`.

5. **Java & Kotlin (`libs.ecj`, `r8/d8`, `kotlin-compiler-embeddable`)**:
   - Decomentează `ecj` în `gradle/libs.versions.toml` și `app/build.gradle.kts` și leagă `D8` + runner-ul izolat în Android Studio.
