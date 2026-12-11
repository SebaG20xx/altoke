# WorkManager (lo usa el widget, vía Glance) crea su base de datos Room por reflexión:
# sin esto R8 borra el constructor de WorkDatabase_Impl y la app se cae al abrir.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Glance crea los ActionCallback del widget (botones ⟳ y ⇄) por reflexión.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
