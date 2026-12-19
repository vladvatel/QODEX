# Preserve line numbers for stack traces while obscuring source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# AndroidX JavaScriptEngine (uses Chromium/WebView IPC & annotations)
-keep class androidx.javascriptengine.** { *; }
-dontwarn androidx.javascriptengine.**

# DataStore preferences (protobuf / reflection internals)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# JNI bridge placeholder contract (when nativeLibraryDir .so is linked)
-keepclasseswithmembernames class com.example.qodex.engine.runtime.QodexNativeBridge {
    native <methods>;
}

# Optional third-party compilers probed reflectively via Class.forName
-dontwarn com.chaquo.python.**
-dontwarn org.eclipse.jdt.**
-dontwarn org.jetbrains.kotlin.cli.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Keep enum values for DataStore / theme / language serialization by name
-keepclassmembers enum com.example.qodex.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
