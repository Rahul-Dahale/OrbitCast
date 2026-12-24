# Ktor server pulls in optional JVM-only classes that don't exist on Android.
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
-dontwarn io.netty.**
-dontwarn reactor.blockhound.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.orbitcast.**$$serializer { *; }
-keepclassmembers class com.orbitcast.** { *** Companion; }
-keepclasseswithmembers class com.orbitcast.** { kotlinx.serialization.KSerializer serializer(...); }
