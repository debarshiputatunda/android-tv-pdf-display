# Android entry points instantiated by the framework.
-keep class com.debarshiputatunda.tvpdfdisplay.TvPdfDisplayApplication { *; }
-keep class com.debarshiputatunda.tvpdfdisplay.MainActivity { *; }
-keep class com.debarshiputatunda.tvpdfdisplay.boot.BootReceiver { *; }

# Room entities and generated database implementation metadata.
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
