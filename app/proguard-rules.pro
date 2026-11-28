# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.fengkao.timetable.**$$serializer { *; }
-keepclassmembers class com.fengkao.timetable.** { *** Companion; }
-keepclasseswithmembers class com.fengkao.timetable.** { kotlinx.serialization.KSerializer serializer(...); }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# PDFBox（题库 PDF 导入）
# JPXFilter 引用了可选的 JPEG2000 解码器 com.gemalto.jp2.JP2Decoder，
# 我们没有引入该库；缺失的只是「解码 JPEG2000 图片」这条分支，
# 提取文字完全不经过它，忽略即可。
-dontwarn com.gemalto.jp2.**
-dontwarn com.tom_roush.pdfbox.filter.JPXFilter
# PDFBox 内部有反射与资源加载，整体保留避免运行时找不到类
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.fontbox.**
-dontwarn com.tom_roush.harmony.**
