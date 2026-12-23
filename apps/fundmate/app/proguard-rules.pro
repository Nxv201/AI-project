# Navigation routes are @Serializable classes; kotlinx.serialization ships its own consumer rules.

# Guava, which CameraX brings along, names an annotation that only matters when Java is translated for iOS.
-dontwarn com.google.j2objc.annotations.RetainedWith
