# Keep application domain, Room entities, and Hilt injection metadata
-keep class com.nfcbusinspector.data.local.db.** { *; }
-keep class com.nfcbusinspector.nfc.** { *; }
-keep class com.nfcbusinspector.domain.models.** { *; }
-keep class com.nfcbusinspector.features.diagnostics.** { *; }
-dontwarn org.json.**
