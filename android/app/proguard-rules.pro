# Keep kotlinx.serialization serializers for DiagnosticReport contract
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nfctagworkbench.diagnostic.**$$serializer { *; }
-keepclassmembers class com.nfctagworkbench.diagnostic.** {
    *** Companion;
}
-keepclasseswithmembers class com.nfctagworkbench.diagnostic.** {
    kotlinx.serialization.KSerializer serializer(...);
}
