# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.kasho.app.**$$serializer { *; }
-keepclassmembers class com.kasho.app.** { *** Companion; }
-keepclasseswithmembers class com.kasho.app.** { kotlinx.serialization.KSerializer serializer(...); }
# Room entities are referenced by generated code; keep names for backup compatibility.
-keep class com.kasho.app.data.db.entity.** { *; }

# Obfuscation hardening (R8 full mode is on for release):
# hide original source file names in stack traces; keep line numbers so crash
# reports can still be decoded with the private mapping.txt kept by the developer.
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
# Strip debug/verbose logging from release builds, should any be added later.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
