# The app's own classes stay as they are: Gson fills them by reflection and the system starts some by name.
-keep class com.gitpusher.app.** { *; }

# Gson needs the generic types of fields and the TypeToken classes.
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Optional parts of OkHttp that Android does not have.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
