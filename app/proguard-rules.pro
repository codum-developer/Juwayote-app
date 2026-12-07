-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.ColumnInfo *;
}
-keep class com.example.data.backup.** { *; }
