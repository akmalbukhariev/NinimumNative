# kotlinx.serialization keeps its generated serializers.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class uz.ninimum.shared.**$$serializer { *; }
-keepclassmembers class uz.ninimum.shared.** { *** Companion; }
-keepclasseswithmembers class uz.ninimum.shared.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**
# Device Owner and boot receivers are named in the manifest and by the phone setup (adb dpm set-device-owner).
-keep class com.ninimum.delivery.CourierDeviceAdmin { *; }
-keep class com.ninimum.delivery.CourierBootReceiver { *; }
