# TokiMusic for Windows — release ProGuard rules (round 0140).
#
# The Compose plugin runs ProGuard with -dontobfuscate; its job here is
# shrinking/joining the release jars, and it fails the build on any unresolved
# reference ("Please correct the above warnings first"). Every rule below maps
# to a warning class actually observed in the proguardReleaseJars log — see
# ~/workspace/work/tokimusic-0140/NOTES.md for the full analysis.
#
# OkHttp's platform layer probes optional TLS providers (Conscrypt,
# BouncyCastle JSSE, OpenJSSE) and Android APIs at runtime; none of them exist
# on desktop and those code paths are never taken there. All 83
# unresolved-reference warnings in the log originate from
# okhttp3.internal.platform.** classes referencing org.conscrypt.**,
# org.bouncycastle.jsse.**, org.openjsse.** and android.**. This is the same
# -dontwarn set OkHttp itself ships in okhttp-4.12.0.jar
# (META-INF/proguard/okhttp3.pro); the android.** references are covered by
# the okhttp3.internal.platform.** rule because every one of them originates
# in that package.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
