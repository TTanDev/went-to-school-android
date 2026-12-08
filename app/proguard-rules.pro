# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ttandev.wenttoschool.**$$serializer { *; }
-keepclassmembers class com.ttandev.wenttoschool.** {
    *** Companion;
}
-keepclasseswithmembers class com.ttandev.wenttoschool.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep app data models annotated with @Serializable
-keep @kotlinx.serialization.Serializable class com.ttandev.wenttoschool.** { *; }

# Keep Glance widgets, receivers, and foreground service
-keep class com.ttandev.wenttoschool.widget.** { *; }
-keep class com.ttandev.wenttoschool.shower.ShowerForegroundService { *; }
-keep class com.ttandev.wenttoschool.shower.ShowerActionReceiver { *; }

# Keep Kyant0 Backdrop runtime shaders / modifiers
-keep class com.kyant.backdrop.** { *; }

# OkHttp / Okio optional platform dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
