# Keep Room Database generated classes and entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep domain models & Media3 playback classes
-keep class com.audiofolder.player.data.model.** { *; }
-keep class com.audiofolder.player.database.entity.** { *; }
