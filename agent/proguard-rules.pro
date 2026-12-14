-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'x'
-renamesourcefileattribute s
-overloadaggressively
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

-keep @androidx.annotation.Keep class * {*;}
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

-keep class com.rc.agent.AgentApp { *; }
-keep class com.rc.agent.data.AgentSession { *; }
-keep class com.rc.agent.data.OtpRatesDoc { *; }
-keep class com.rc.agent.data.WithdrawRequestDoc { *; }
-keep class com.rc.agent.data.UserBalanceDoc { *; }
-keep class com.rc.agent.data.DailyOtpStatsDoc { *; }
-keep class com.rc.agent.data.AgentNoticeDoc { *; }

-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
