# Hilt, Room, WorkManager, DataStore and Compose ship their own rules.
# Manifest components are kept by the Android build. Enum names are stored in the database,
# and the default rules keep valueOf().

# Readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
