# libsu core already bundles its own consumer ProGuard rules.
# Keep Android framework entry points intact.
-keep class com.findx9.touchbooster.TouchBoosterService { *; }
-keep class com.findx9.touchbooster.FloatingMonitorService { *; }
-keep class com.findx9.touchbooster.BootReceiver { *; }

# Google Mobile Ads (AdMob) keep rules for Release R8 minification
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.ads.** { public *; }
-keep class com.google.android.gms.ads.identifier.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn com.google.android.gms.ads.**
