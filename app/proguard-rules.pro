# Keep ConsumerIrManager and reflection-based APIs
-keep class android.hardware.ConsumerIrManager { *; }
-keep class com.dilson.remoteir.core.ir.** { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
}


# kotlinx.serialization: conservar serializadores generados
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.dilson.remoteir.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dilson.remoteir.**$$serializer { *; }

# Room
-keep class androidx.room.** { *; }
-dontwarn androidx.room.paging.**

# El monitor usa FrameMetrics por reflexión indirecta del framework
-keep class android.view.FrameMetrics { *; }
