# Only what R8 cannot see from the code; crash-fix rules name the crash they fix.

# Without this a release build starts with default settings and drops every write.
-keep class androidx.datastore.*.** { *; }

# Stored enum names must survive R8, or every setting falls back after an update.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Hardening: one flat package hides the source tree. Logs stay: the Pixel turn trace needs d/i.
-repackageclasses ''
