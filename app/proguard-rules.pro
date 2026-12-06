# Status Pocket release (R8) rules.
# Libraries used here (AndroidX, Compose, Media3, Coil, ML Kit, Firebase) ship their own rules.

# Keep line numbers so crash reports in Play Console point at the right line.
# Upload app/build/outputs/mapping/release/mapping.txt with each release (Play does this for AAB uploads).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ViewModels are created by reflection through the default factory.
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}
