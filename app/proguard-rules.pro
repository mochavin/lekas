# Glance membuat ActionCallback widget dari nama kelasnya (reflection).
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Enum disimpan sebagai nama di DataStore / state widget (valueOf / name).
-keepclassmembers enum app.lekas.** { *; }
