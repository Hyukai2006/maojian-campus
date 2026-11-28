package com.fengkao.timetable.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 自定义头像的本地存储：从相册选图 → 居中裁剪成正方形 → 缩放到 512px → 圆形 → 存为 PNG。
 *
 * 只保存在应用私有目录 `filesDir/avatars/`，不上传任何服务器。
 * 换图时会删除旧文件；恢复默认时清空整个目录。
 */
object AvatarStore {

    private const val DIR = "avatars"
    private const val MAX_SIZE = 512

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { mkdirs() }

    /** 当前头像文件的绝对路径；不存在返回 null。 */
    fun path(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val f = File(dir(context), fileName)
        return f.takeIf { it.isFile }
    }

    /**
     * 把相册图片存为头像，返回新文件名。
     * 失败返回 null（文件损坏 / 不是图片 / IO 错误）。
     */
    fun save(context: Context, source: Uri): String? = runCatching {
        val src = decodeScaled(context, source) ?: return null
        val round = toCircle(src)
        val name = "avatar_${UUID.randomUUID()}.png"
        FileOutputStream(File(dir(context), name)).use { out ->
            round.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        clearExcept(context, name)
        name
    }.getOrNull()

    /** 清除所有头像文件（恢复默认）。 */
    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    private fun clearExcept(context: Context, keep: String) {
        dir(context).listFiles()?.forEach { if (it.name != keep) it.delete() }
    }

    /** 先按 EXIF 方向解码并缩放，避免超大图 OOM。 */
    private fun decodeScaled(context: Context, source: Uri): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null

        var sample = 1
        while (opts.outWidth / (sample * 2) >= MAX_SIZE && opts.outHeight / (sample * 2) >= MAX_SIZE) {
            sample *= 2
        }
        val load = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, load)
        } ?: return null

        // 居中裁成正方形
        val side = minOf(raw.width, raw.height)
        val left = (raw.width - side) / 2
        val top = (raw.height - side) / 2
        val square = Bitmap.createBitmap(raw, left, top, side, side)
        if (square !== raw) raw.recycle()

        // 缩放到 512
        val finalSize = minOf(side, MAX_SIZE)
        return if (square.width == finalSize) {
            square
        } else {
            Bitmap.createScaledBitmap(square, finalSize, finalSize, true).also {
                if (it !== square) square.recycle()
            }
        }
    }

    /** 裁成圆形，边缘抗锯齿。 */
    private fun toCircle(src: Bitmap): Bitmap {
        val size = src.width
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawOval(rect, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, Rect(0, 0, size, size), rect, paint)
        return out
    }
}
