# Study Tracker v1 ships minified (R8) with resource shrinking.
#
# Room looks up its generated database implementation by name at runtime
# (AppDatabase_Impl), so the generated classes must keep their names.
-keep class com.arpit.studytracker.data.**_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.arpit.studytracker.data.** { *; }
-keep class com.arpit.studytracker.MainActivity { *; }
-keep class com.arpit.studytracker.StudyApp { *; }
# WorkManager instantiates workers by class name.
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class com.arpit.studytracker.notify.** { *; }
