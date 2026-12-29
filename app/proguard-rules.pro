# TDLib Java wrapper is loaded through JNI. Keep native entry points and generated wrapper.
-keep class org.drinkless.tdlib.** { *; }
-keepclasseswithmembernames class * { native <methods>; }
