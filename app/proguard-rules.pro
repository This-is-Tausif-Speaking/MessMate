# Project-specific R8 / ProGuard rules for MessMate.
#
# Release builds are minified (see app/build.gradle.kts). The rules below keep everything that is
# reached by reflection at runtime; everything else can be shrunk and obfuscated freely.

# --- Firestore document models -------------------------------------------------------------
# Firestore maps documents onto these classes with reflection and matches fields by name, so the
# classes, their fields, constructors and accessors must keep their original names. Without this,
# release builds would silently read and write different document keys than debug builds.
-keep class com.example.data.UserProfile { *; }
-keep class com.example.data.InviteCodeInfo { *; }
-keep class com.example.data.MessWorkspace { *; }
-keep class com.example.data.MessMember { *; }
-keep class com.example.data.DepositEntry { *; }
-keep class com.example.data.ShoppingEntry { *; }
-keep class com.example.data.DailyMealEntry { *; }
-keep class com.example.data.MealRequest { *; }
-keep class com.example.data.BalanceAlert { *; }
-keep class com.example.data.PublishedMemberSummary { *; }
-keep class com.example.data.PublishedMonthReport { *; }
-keep class com.example.data.MonthReview { *; }
-keep class com.example.data.AppUpdateInfo { *; }

# Enums are stored in Firestore by constant name.
-keep class com.example.data.LoginRole { *; }
-keep class com.example.data.MealRequestAction { *; }
-keep class com.example.data.MealRequestStatus { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Room ----------------------------------------------------------------------------------
# Room instantiates the generated *_Impl class by name.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# --- Attributes ----------------------------------------------------------------------------
# Generic signatures are needed to map List<T> / Map<K, V> fields; annotations drive
# @DocumentId, @ServerTimestamp and @IgnoreExtraProperties.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep line numbers so release crash reports stay readable, but hide original file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Optional transitive dependencies ------------------------------------------------------
# gRPC / protobuf / Guava reference a few classes that are not packaged in the APK. They are
# never reached at runtime, so silence the warnings instead of failing the release build.
-dontwarn com.google.common.**
-dontwarn com.google.protobuf.**
-dontwarn io.grpc.**
-dontwarn io.perfmark.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.jetbrains.annotations.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn sun.misc.**
