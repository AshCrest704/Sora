# Sora R8 规则

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.ashcrest.sora.** {
    *** Companion;
}
-keepclasseswithmembers class com.ashcrest.sora.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil3 ServiceLoader（保留接口与实现类名，避免 R8 折叠为同名导致 META-INF/services 内容错误）
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
-keep interface coil3.util.FetcherServiceLoaderTarget
-keep interface coil3.util.DecoderServiceLoaderTarget

# WebView JS bridge（仅保留受控 GM 桥接类）
-keepclassmembers class com.ashcrest.sora.scripts.** {
    @android.webkit.JavascriptInterface <methods>;
}
