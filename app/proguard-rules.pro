# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.notidigest.ai.**$$serializer { *; }
-keepclassmembers class com.notidigest.ai.** {
    *** Companion;
}
-keepclasseswithmembers class com.notidigest.ai.** {
    kotlinx.serialization.KSerializer serializer(...);
}
