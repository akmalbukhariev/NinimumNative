# kotlinx.serialization keeps its generated serializers.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class uz.ninimum.shared.**$$serializer { *; }
-keepclassmembers class uz.ninimum.shared.** { *** Companion; }
-keepclasseswithmembers class uz.ninimum.shared.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**
