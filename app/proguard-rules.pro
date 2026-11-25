# kotlinx.serialization: keep generated serializers for the widget schema.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class dev.widgetmaker.model.**$$serializer { *; }
-keepclassmembers class dev.widgetmaker.model.** { *** Companion; }
-keepclasseswithmembers class dev.widgetmaker.model.** { kotlinx.serialization.KSerializer serializer(...); }
