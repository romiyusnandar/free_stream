# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.freestream.app.data.remote.**$$serializer { *; }
-keepclassmembers class com.freestream.app.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.freestream.app.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Retrofit & OkHttp
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
