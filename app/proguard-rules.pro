# Keep Android manifest-registered services
-keep class com.zenith.launcher.service.ZenithAccessibilityService { *; }
-keep class com.zenith.launcher.service.ZenithNotificationListenerService { *; }

# Keep enum names and valueOf/values for DataStore & JSON backup enumValueOf<T>()
-keepclassmembers enum com.zenith.launcher.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.zenith.launcher.model.** { *; }
