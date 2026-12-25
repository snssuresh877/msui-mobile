# Preserve JNI facade and native method signatures
-keep class dev.msui.mobile.core.NativeCore {
    native <methods>;
}

# Preserve kotlinx.serialization models exchanged across JNI and DataStore
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class dev.msui.mobile.core.** {
    *** Companion;
}
-keepclasseswithmembers class dev.msui.mobile.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
