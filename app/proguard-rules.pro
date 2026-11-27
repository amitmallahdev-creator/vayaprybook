-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.example.data.local.** { *; }
-keep,includedescriptorclasses class com.example.data.remote.** { *; }
-keep,includedescriptorclasses class com.example.domain.model.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
}
-dontwarn kotlinx.serialization.**
