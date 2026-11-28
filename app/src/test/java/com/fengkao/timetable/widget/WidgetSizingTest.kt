package com.fengkao.timetable.widget

import org.junit.Assert.*
import org.junit.Test

class WidgetSizingTest {
    @Test fun portraitUsesPortraitWidthDespiteWideLandscapeRange() {
        val size = WidgetSizing.resolve(146, 310, 130, 275, false, false)
        assertEquals(146, size.width)
        assertEquals(275, size.height)
        assertFalse(size.medium)
    }
    @Test fun landscapeUsesLandscapeWidthAndHeight() {
        val size = WidgetSizing.resolve(146, 310, 130, 275, true, false)
        assertEquals(310, size.width)
        assertEquals(130, size.height)
        assertTrue(size.medium)
    }
    @Test fun missingOptionsUseProviderDefaults() {
        assertFalse(WidgetSizing.resolve(0, 0, 0, 0, false, false).medium)
        assertTrue(WidgetSizing.resolve(0, 0, 0, 0, false, true).medium)
    }
    @Test fun tallLauncherCardsHaveBoundedHeight() {
        assertEquals(168, WidgetSizing.cardHeight(146, 275, false))
        assertEquals(180, WidgetSizing.cardHeight(360, 300, true))
    }
    @Test fun ordinaryResizingAndUnknownHeightRemainUnrestricted() {
        assertNull(WidgetSizing.cardHeight(180, 180, false))
        assertNull(WidgetSizing.cardHeight(360, 200, true))
        assertNull(WidgetSizing.cardHeight(360, 0, true))
    }

    // ---------------------------------------------------------- 2×2 正方形

    @Test fun squareSideUsesSmallerDimension() {
        // 竖长单元格：取宽度做边长
        assertEquals(146, WidgetSizing.squareSide(146, 275))
        // 横宽单元格：取高度做边长（避免被拉宽）
        assertEquals(146, WidgetSizing.squareSide(155, 146))
    }

    @Test fun squareSideKeepsAlreadySquare() {
        assertEquals(180, WidgetSizing.squareSide(180, 180))
    }

    @Test fun squareSideReturnsNullWhenUnknown() {
        assertNull(WidgetSizing.squareSide(0, 200))
        assertNull(WidgetSizing.squareSide(200, 0))
        assertNull(WidgetSizing.squareSide(0, 0))
        assertNull(WidgetSizing.squareSide(-5, 200))
    }
}
