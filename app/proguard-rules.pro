# kotlinx.serialization: keep generated serializers of our models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.anymex.app.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.anymex.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WorkManager creates workers by class name
-keep class com.anymex.app.data.PushWorker { <init>(...); }

# OkHttp optional platform classes
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
