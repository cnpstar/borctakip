# VadePlan R8 / ProGuard rules
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Strip all android.util.Log calls in release builds (zero log leakage)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}

# Room entities, DAOs, database & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.model.** { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
    @androidx.room.* <fields>;
}

# WorkManager workers (reflection-instantiated with (Context, WorkerParameters))
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep public class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.notifications.PaymentReminderWorker { *; }
-keep class com.example.notifications.WeeklyDigestWorker { *; }
-keep class com.example.notifications.PaymentActionReceiver { *; }

# App Widget Provider, Application & Security
-keep class com.example.VadePlanApplication { *; }
-keep class com.example.widget.VadePlanWidgetProvider { *; }
-keep class com.example.security.** { *; }

# DataStore & Preferences Protobuf
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Network & JSON models
-keep class com.example.data.network.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Biometric
-keep class androidx.biometric.** { *; }
