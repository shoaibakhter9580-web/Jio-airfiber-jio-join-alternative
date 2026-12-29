# The Linphone SDK's Java classes are called from native (JNI) code, so R8
# must not rename or remove them even though nothing in our own Kotlin code
# references most of their members directly.
-keep class org.linphone.core.** { *; }
-keep interface org.linphone.core.** { *; }
-dontwarn org.linphone.**
