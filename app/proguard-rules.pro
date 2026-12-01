# Keep Room and Kotlinx Serialization classes
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
}
