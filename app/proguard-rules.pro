# kotpass
-keep class app.keemobile.kotpass.** { *; }
-dontwarn app.keemobile.kotpass.**

# Hilt
-keep class dagger.hilt.** { *; }
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
