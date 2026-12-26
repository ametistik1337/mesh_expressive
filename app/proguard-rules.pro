# Keep Kotlin metadata and runtime annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# Gson
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class * extends com.google.gson.TypeAdapter
-keep class sun.misc.Unsafe { *; }
-keep class com.google.gson.stream.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep all data models, AI models, remote DTOs and local cached structures used by Gson/TypeToken
-keep class ru.mesh.expressive.data.model.** { *; }
-keep class ru.mesh.expressive.data.ai.** { *; }
-keep class ru.mesh.expressive.data.remote.** { *; }
-keep class ru.mesh.expressive.data.local.** { *; }
-keep class ru.mesh.expressive.data.repository.** { *; }

# Retrofit 2
-keepattributes Exceptions
-keepclasseswithmembers interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }

# OkHttp 3 / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Security Crypto / Tink
-dontwarn androidx.security.crypto.**
-keep class androidx.security.crypto.** { *; }
-dontwarn com.google.crypto.tink.**
-keep class com.google.crypto.tink.** { *; }

# Coil / Glance / ZXing
-dontwarn coil.**
-dontwarn com.google.zxing.**

# Prevent R8 from inlining API 31+/33+ graphics classes into lower-API callers
# (avoids NoClassDefFoundError for RuntimeShader / RenderEffect on Android 10-12)
-keep class ru.mesh.expressive.ui.components.LiquidGlassAgslApi33 { *; }
-keep class ru.mesh.expressive.ui.components.LiveBackdropBlurApi31 { *; }
-keep class ru.mesh.expressive.feature.wrapped.WrappedSmokeShaderApi33 { *; }
-keep class ru.mesh.expressive.feature.wrapped.WrappedSmokeShaderApi33$Handle { *; }
