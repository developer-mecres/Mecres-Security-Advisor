# kotlinx.serialization: keep generated serializers
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class com.mecres.**$$serializer { *; }
-keepclassmembers class com.mecres.** { *** Companion; }
# Retrofit interfaces
-keep,allowobfuscation interface com.mecres.core.network.WorkerApi
