# Matrix Rust SDK (UniFFI / JNA) consumer rules.
# The published sdk-android AAR ships an empty proguard.txt, so keep its FFI bridge classes explicitly.
-keep class org.matrix.rustcomponents.sdk.** { *; }
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.Structure { public *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
