# Preserve kotlinx.serialization generated classes for rule models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.silkworm.rule.**$$serializer { *; }
-keepclassmembers class com.silkworm.rule.** {
    *** Companion;
}
-keepclasseswithmembers class com.silkworm.rule.** {
    kotlinx.serialization.KSerializer serializer(...);
}
