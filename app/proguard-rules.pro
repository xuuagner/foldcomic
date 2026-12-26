# FoldComic release keep rules for R8.
# Preserve Kotlin metadata, Compose, kotlinx.serialization JSON models,
# bundled/downloaded issue assets access, and reader classes.

-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault,SourceFile,LineNumberTable
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.**

# Compose / coroutines: libraries ship consumer rules; keep reader-facing runtime
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**

# kotlinx.serialization
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.foldcomic.reader.**$$serializer { *; }
-keepclassmembers class com.foldcomic.reader.** {
    *** Companion;
}
-keepclasseswithmembers class com.foldcomic.reader.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# App, JSON models, data layer, and Compose reader
-keep class com.foldcomic.reader.** { *; }
-keep class com.foldcomic.reader.model.** { *; }
-keep class com.foldcomic.reader.data.** { *; }
-keep class com.foldcomic.reader.ui.** { *; }
-keep class com.foldcomic.reader.MainActivity { *; }

# Coil, Media3, Window, and DataStore ship consumer rules; keep public APIs used by the reader
-keep class coil.** { *; }
-keep class androidx.media3.** { *; }
-keep class androidx.window.** { *; }
-keep class androidx.datastore.** { *; }
-dontwarn coil.**
-dontwarn androidx.media3.**
-dontwarn androidx.window.**
