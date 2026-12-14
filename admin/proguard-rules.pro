-keepattributes *Annotation*
-keep @androidx.annotation.Keep class * {*;}
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

-keep class com.rc.admin.AdminApp { *; }
-keep class com.rc.admin.data.AdminAgentDoc { *; }
-keep class com.rc.admin.data.AdminCredentialsDoc { *; }
-keep class com.rc.admin.data.BroadcastNoticeDoc { *; }
-keep class com.rc.admin.data.AppSettingsDoc { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
