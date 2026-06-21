# R8/ProGuard rules for the release build.
#
# The app uses only org.json (framework) + HttpURLConnection for networking, so there are
# no reflection-based serializers to keep. Compose, Firebase Messaging, AndroidX Navigation,
# and Browser ship their own consumer rules, and manifest-declared components
# (JmailApplication, MainActivity, JmailMessagingService) are kept automatically by AGP.
#
# Add app-specific keep rules below if you introduce reflection (e.g. a JSON mapper) later.

# Keep line numbers and source file names for readable crash reports (the .mapping file is
# generated automatically and bundled for Play deobfuscation).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
