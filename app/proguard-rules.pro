# Keep model classes and serialized fields
-keep class com.profess0rpay.companion.model.** { *; }

# Keep Volley & JSON classes
-keep class com.android.volley.** { *; }
-dontwarn org.apache.http.**

# Keep Firebase Messaging service
-keep class com.profess0rpay.companion.service.PaymentAlertService { *; }

# Keep WorkManager workers
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep ZXing QR scanner
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
