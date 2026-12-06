# Keep ConsumerIrManager and reflection-based APIs
-keep class android.hardware.ConsumerIrManager { *; }
-keep class com.dilson.remoteir.core.ir.** { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
}
