# QSC Battery companion
-dontwarn io.github.libxposed.annotation.**
-dontwarn io.github.libxposed.service.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep,allowoptimization public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}
-keep class com.qsc.battery.xposed.** { *; }
-keep class io.github.libxposed.service.XposedProvider { *; }

# libsu：仅 Shell.Initializer 子类会被反射实例化，其余交给 R8 按引用裁剪
-keepclassmembers class * extends com.topjohnwu.superuser.Shell$Initializer {
    public <init>();
}
-dontwarn com.topjohnwu.superuser.**

# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class **$$serializer {
    *** INSTANCE;
}
