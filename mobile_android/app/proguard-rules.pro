# Room
-keep class ****_Impl { *; }
-keep class ****_Table { *; }
-keep class ****_View { *; }
-keep class ****_ColumnAdapter { *; }

# Retrofit / Moshi
-keep class com.squareup.moshi.** { *; }
-keep interface com.squareup.moshi.** { *; }
-keep class com.taskplanner.mobile.data.remote.model.** { *; }

# OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Kotlin Coroutines
-keep class kotlinx.coroutines.** { *; }
-keep class kotlinx.coroutines.flow.** { *; }

# Koin
-keep class org.koin.** { *; }

# WorkManager
-keep class androidx.work.** { *; }

# Gson (used in SyncQueue)
-keep class com.google.gson.** { *; }

# DataStore
-keep class androidx.datastore.** { *; }

# Material Components
-keep class com.google.android.material.** { *; }

# Navigation
-keep class androidx.navigation.** { *; }

# Lifecycle
-keep class androidx.lifecycle.** { *; }

# ViewBinding
-keep class com.taskplanner.mobile.databinding.** { *; }

# Serialization
-keep class kotlinx.serialization.** { *; }