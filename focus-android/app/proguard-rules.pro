# Keep Kotlin & kotlinx.serialization metadata
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.shivam.focus.data.db.** { *; }
-keep,includedescriptorclasses class com.shivam.focus.data.prefs.** { *; }
-keep,includedescriptorclasses class com.shivam.focus.domain.** { *; }

# Keep Room database & DAO implementations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Android OS manifest components (Services, Receivers, Activities, Glance Widgets)
-keep public class * extends android.accessibilityservice.AccessibilityService
-keep public class * extends android.service.notification.NotificationListenerService
-keep public class * extends android.app.admin.DeviceAdminReceiver
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.Service
-keep public class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
-keep class com.shivam.focus.widget.** { *; }
