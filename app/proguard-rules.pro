# Trecho R8 rules. Keep services/activities referenced from the manifest (AGP does this automatically).
# kotlinx.serialization: keep generated serializers.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class org.trecho.app.** { kotlinx.serialization.KSerializer serializer(...); }
