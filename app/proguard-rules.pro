# Keep kotlinx.serialization serializers for release builds
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.**
