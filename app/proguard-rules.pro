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

# Coil3 的 Mapper/Fetcher/Decoder/Keyer 通过静态字段与反射注册，R8 会裁掉未直接引用的静态单例
-keep class coil3.map.** { *; }
-keep class coil3.fetch.** { *; }
-keep class coil3.decode.** { *; }
-keep class coil3.key.** { *; }
-keep class coil3.network.** { *; }
-keep class coil3.network.okhttp.internal.** { *; }

# WebView JS bridge（仅保留受控 GM 桥接类）
-keepclassmembers class com.ashcrest.sora.scripts.** {
    @android.webkit.JavascriptInterface <methods>;
}
