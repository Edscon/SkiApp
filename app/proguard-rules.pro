# kotlinx.serialization: conserva los serializadores generados del estado de la partida.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.skiapp.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.skiapp.**$$serializer { *; }

# WorkManager 2.7.0 y Room 2.2.5, que trae AdMob, crean clases por su nombre, con reflexión: la base de
# datos (WorkDatabase_Impl) al abrir la app y los InputMerger en cada trabajo. Sus reglas dicen
# `-keep class X` sin `{ <init>(); }`, y R8 en modo completo ya no guarda por eso el constructor vacío:
# lo quitaba y la versión release se cerraba nada más abrirse («Failed to create an instance of
# androidx.work.impl.WorkDatabase»). La tarea checkReleaseR8 (app/build.gradle.kts) lo vigila.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
