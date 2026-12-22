# Excode for Android — R8 rules.
# The Core Engine is reached over a local socket, so no reflection surface is
# needed beyond Compose and the JSON bridge.

-keep class com.exelyn.excode.core.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-dontwarn org.jetbrains.annotations.**
