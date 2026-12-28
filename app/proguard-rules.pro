# ProGuard / R8 rules for FinanceApp

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# kotlinx.serialization (requerido para WorkspaceSnapshot y WorkerSyncClient)
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hectorzaga.financeapp.domain.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.hectorzaga.financeapp.data.remote.**$$serializer { *; }
-keepclassmembers class com.hectorzaga.financeapp.domain.model.** {
    *** Companion;
}
-keepclassmembers class com.hectorzaga.financeapp.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.hectorzaga.financeapp.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.hectorzaga.financeapp.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities y DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**
