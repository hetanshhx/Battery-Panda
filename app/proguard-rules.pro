-dontwarn com.android.internal.os.PowerProfile
-keepclassmembers class com.android.internal.os.PowerProfile {
    public <init>(android.content.Context);
    public double getBatteryCapacity();
}
