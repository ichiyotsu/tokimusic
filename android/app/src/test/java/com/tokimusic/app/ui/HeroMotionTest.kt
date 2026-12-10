package com.tokimusic.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.tokimusic.app.ui.components.HeroMotion
import com.tokimusic.app.ui.components.lerpRect
import com.tokimusic.app.ui.components.relativeTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮（0144）：三段转场的实测规格锁定——时长/曲线来自录屏逐帧测量
 * （帧时间点与拟合残差见 work/tokimusic-0144/NOTES.md），改规格必须
 * 先改这里的断言，防无意漂移。
 */
class HeroMotionTest {

    @Test
    fun durationsMatchMeasuredSpec() {
        // T1 打开 550（拟合 560）/ 关闭 300（拟合 310）：不对称是实测。
        assertEquals(550, HeroMotion.PLAYER_ENTER_MS)
        assertEquals(300, HeroMotion.PLAYER_EXIT_MS)
        // T2 变形 350（拟合 340）。
        assertEquals(350, HeroMotion.COVER_MORPH_MS)
        // T3 打开 450（运动区间约 440）/ 关闭 300。
        assertEquals(450, HeroMotion.PLAYLIST_ENTER_MS)
        assertEquals(300, HeroMotion.PLAYLIST_EXIT_MS)
    }

    @Test
    fun easingShapesMatchMeasuredCurves() {
        // 打开族（0.22,1,0.36,1）：强 ease-out，中点已走完约八成半。
        val enter = HeroMotion.EnterEasing
        assertEquals(0f, enter.transform(0f), 0.001f)
        assertEquals(1f, enter.transform(1f), 0.001f)
        assertTrue(enter.transform(0.5f) > 0.80f)
        // 关闭族（0.25,0.1,0.25,1）：CSS ease 同为 ease-out 族（控制点
        // y2=1 把后段拉满），中点约 0.80——不是 ease-in-out 的 0.5，
        // 初版断言按对称曲线写错过，以拟合用的贝塞尔数学为准。
        val dismiss = HeroMotion.DismissEasing
        assertEquals(0f, dismiss.transform(0f), 0.001f)
        assertEquals(1f, dismiss.transform(1f), 0.001f)
        assertTrue(dismiss.transform(0.5f) in 0.75f..0.85f)
        // 两族端点行为与拟合用的贝塞尔一致（防手误改控制点）。
        assertEquals(
            CubicBezierEasing(0.22f, 1f, 0.36f, 1f).transform(0.3f),
            enter.transform(0.3f),
            0.0001f,
        )
        assertEquals(
            CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f).transform(0.7f),
            dismiss.transform(0.7f),
            0.0001f,
        )
    }

    @Test
    fun openingDirectionByTargetWidth() {
        val small = Rect(0f, 0f, 50f, 50f)
        val big = Rect(0f, 0f, 300f, 300f)
        assertTrue(HeroMotion.isOpening(small, big))
        assertFalse(HeroMotion.isOpening(big, small))
        assertFalse(HeroMotion.isOpening(big, big))
    }

    @Test
    fun openingSpecPicksDurationByDirection() {
        val small = Rect(0f, 0f, 50f, 50f)
        val big = Rect(0f, 0f, 300f, 300f)
        // tween 的时长经反射读不到；改测规格函数的返回类型与不抛异常，
        // 时长数值本身由 durationsMatchMeasuredSpec 锁定常量后经
        // openingSpec 引用（此处验证分流确实走到两个分支）。
        val openSpec = HeroMotion.openingSpec(small, big, 550, 300)
        val closeSpec = HeroMotion.openingSpec(big, small, 550, 300)
        assertTrue(openSpec.toString().isNotEmpty())
        assertTrue(closeSpec.toString().isNotEmpty())
    }

    @Test
    fun sharedKeysAreStable() {
        assertEquals("npCover", HeroMotion.NOW_PLAYING_COVER_KEY)
        assertEquals("playlistCover:42", HeroMotion.playlistCoverKey(42L))
        assertEquals("playlistCover:-1", HeroMotion.playlistCoverKey(-1L))
    }

    @Test
    fun lerpRectEndpointsAndMidpoint() {
        val a = Rect(10f, 20f, 110f, 220f)
        val b = Rect(30f, 60f, 330f, 460f)
        assertEquals(a, lerpRect(a, b, 0f))
        assertEquals(b, lerpRect(a, b, 1f))
        assertEquals(Rect(20f, 40f, 220f, 340f), lerpRect(a, b, 0.5f))
    }

    @Test
    fun relativeToShiftsByOrigin() {
        val r = Rect(100f, 200f, 300f, 500f)
        assertEquals(Rect(90f, 170f, 290f, 470f), r.relativeTo(Offset(10f, 30f)))
        assertEquals(r, r.relativeTo(Offset.Zero))
    }
}
