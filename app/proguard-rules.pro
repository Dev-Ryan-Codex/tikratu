# Punto de entrada Xposed (assets/xposed_init) y el self-check que hookea el propio modulo.
-keep class dev.ryan.tikratu.Xposed.Module { *; }
-keep class dev.ryan.tikratu.utils.StatusChecker { *; }

# API de Xposed: compileOnly, la provee LSPosed en runtime.
-dontwarn de.robv.android.xposed.**

# Mensajes de log legibles en el log de LSPosed.
-keepattributes SourceFile,LineNumberTable
-dontobfuscate
-dontwarn io.github.libxposed.**
