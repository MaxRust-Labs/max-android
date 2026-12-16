-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-dontwarn com.sun.jna.**

-keep class dev.maxgram.app.core.rust.uniffi.** { *; }
-keepclassmembers class dev.maxgram.app.core.rust.uniffi.** { *; }
