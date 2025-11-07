-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keep class com.taxihub.models.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
