# KIN ProGuard / R8 rules

# Keep WorkManager CoroutineWorkers instantiated via reflection
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Android components declared in AndroidManifest.xml
-keep class app.kin.services.ScrollDetectorService
-keep class app.kin.services.BootReceiver
-keep class app.kin.services.BreakTimerService
-keep class app.kin.services.FloatingCompanionService
-keep class app.kin.services.OverlayPreviewService

# Keep enum values serialized by name in Room/DataStore/BackupCodec
-keepclassmembers enum app.kin.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable
