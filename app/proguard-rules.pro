# Copyright (c) 2026 En. Youssef Reda — All Rights Reserved.
-keepattributes *Annotation*,InnerClasses,Signature,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# App data models & reflection-free safety
-keep class com.ipvio.remote.pro.data.** { *; }
-keep class com.ipvio.remote.pro.notifications.** { *; }
-keep class com.ipvio.remote.pro.workers.** { *; }
-keep class com.ipvio.remote.pro.widgets.** { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ZXing pure-JVM QR decoder
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Coil image loader
-keep class coil.** { *; }
-dontwarn coil.**

# WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
