-keepattributes *Annotation*

# Room entities and schema are accessed through generated code.
-keep class * extends androidx.room.RoomDatabase { *; }
