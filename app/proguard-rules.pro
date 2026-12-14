# ProGuard / R8 optimization and obfuscation rules

# Keep WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep annotated members
-keepattributes *Annotation*
-keep @androidx.annotation.Keep class * {*;}
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Retain minimal signature attributes for generic types
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# Aggressive obfuscation of internal security, Firebase, and link classes
-allowaccessmodification
-repackageclasses 'x'
-renamesourcefileattribute s
-overloadaggressively

# Strip debug/verbose logs from release DEX
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Keep Application class name for manifest and integrity check
-keep class com.example.App { *; }

# Keep Firestore data models and wallet/agent lock helpers
-keep class com.example.data.UserWalletProfile { *; }
-keep class com.example.data.UserWithdrawRequest { *; }
-keep class com.example.data.AgentLockDoc { *; }
-keep class com.example.data.AppSettingsDoc { *; }
-keep class com.example.data.BroadcastNoticeDoc { *; }
-keep class com.example.data.UsedPhotoDoc { *; }

# Keep Firestore annotation members
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Keep AndroidViewModel reflection constructor used by by viewModels()
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Suppress harmless warnings for optional third-party references
-dontwarn okhttp3.**
-dontwarn retrofit2.**
