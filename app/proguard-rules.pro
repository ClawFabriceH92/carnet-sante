# PDFBox-Android et FontBox chargent des ressources par nom : on garde les paquets.
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
# ML Kit (variante Play Services) : classes instanciées par la tâche Play Services.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text** { *; }
-dontwarn com.google.mlkit.**
# Room génère du code référencé par nom.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn org.bouncycastle.**
# WorkManager instancie les Worker par réflexion à partir de la classe enregistrée.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class com.fabrice.carnetsante.cephalees.sync.** { *; }
