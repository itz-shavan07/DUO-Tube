# Matrix Rust SDK (UniFFI / JNA) consumer rules.
# The published sdk-android AAR ships an empty proguard.txt, so keep its FFI bridge classes explicitly.
-keep class org.matrix.rustcomponents.sdk.** { *; }
-keep class uniffi.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.Structure { public *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

# Rustls platform verifier and Matrix Android JNI bootstrap are invoked from native code.
-keep, includedescriptorclasses class org.rustls.platformverifier.** { *; }
-keep class org.matrix.rustsdk.Android { *; }

# LiveKit Android / WebRTC consumer rules
-keep class io.livekit.android.** { *; }
-keep class livekit.org.webrtc.** { *; }
-keep class org.webrtc.** { *; }
-dontwarn io.livekit.android.**
-dontwarn livekit.org.webrtc.**
