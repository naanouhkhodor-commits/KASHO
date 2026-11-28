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
