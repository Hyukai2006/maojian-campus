package com.fengkao.timetable.widget

/** Launcher options describe a portrait/landscape range, not one current maximum size. */
object WidgetSizing {
    data class Size(val width: Int, val height: Int, val medium: Boolean)

    fun resolve(minWidth: Int, maxWidth: Int, minHeight: Int, maxHeight: Int,
        landscape: Boolean, defaultMedium: Boolean): Size {
        val width = (if (landscape) maxWidth else minWidth).takeIf { it > 0 }
            ?: (if (landscape) minWidth else maxWidth).takeIf { it > 0 }
            ?: if (defaultMedium) 360 else 180
        val height = (if (landscape) minHeight else maxHeight).coerceAtLeast(0)
        return Size(width, height, width >= 200)
    }

    /** Preserve normal resizing; cap only abnormally tall launcher allocations. */
    fun cardHeight(width: Int, height: Int, medium: Boolean): Int? {
        if (width <= 0 || height <= 0) return null
        val preferred = (if (medium) width / 2 else width).coerceAtLeast(168)
        return preferred.takeIf { height > preferred * 1.35f }
    }

    /**
     * 2×2 组件的正方形边长。
     *
     * 桌面对 2×2 的单元格常常是「宽高不等」的长方形（例如 146×275 或 155×146），
     * 直接铺满会显得被拉扁/拉长。这里取宽高较小值做成正方形，
     * 再由布局的 layout_gravity=center 居中，视觉上才是正经的方块。
     *
     * 宽或高未知（0）时返回 null，调用方保持原样，避免瞎猜。
     */
    fun squareSide(width: Int, height: Int): Int? {
        if (width <= 0 || height <= 0) return null
        return minOf(width, height)
    }
}
