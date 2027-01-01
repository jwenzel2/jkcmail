# R8/ProGuard rules for the release build.
#
# The app uses only org.json (framework) + HttpURLConnection for networking, so there are
# no reflection-based serializers to keep. Compose, Firebase Messaging, AndroidX Navigation,
# and Browser ship their own consumer rules, and manifest-declared components
# (JmailApplication, MainActivity, JmailMessagingService) are kept automatically by AGP.
#
# OpenPGP does use reflection: Bouncy Castle's provider looks up its algorithms by class name.
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }

# Parts of Bouncy Castle and slf4j that Android doesn't have and the app never reaches.
-dontwarn javax.naming.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

# Keep line numbers and source file names for readable crash reports (the .mapping file is
# generated automatically and bundled for Play deobfuscation).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
