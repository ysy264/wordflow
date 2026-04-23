package com.wordflow

import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import kotlin.math.abs

class FloatingStripView(context: Context) : FrameLayout(context) {

    var onStripClick: (() -> Unit)? = null
    var onStripPullOut: (() -> Unit)? = null

    private val strip: StripDrawView

    // 视觉宽度（细条本身）
    private val visibleWidth = dp(6)
    // 触摸热区宽度（比视觉宽，方便手指点）
    private val totalWidth = dp(32)
    private val stripHeight = dp(56)

    // 拉出阈值
    private val pullThreshold = dp(60)

    init {
        strip = StripDrawView(context, visibleWidth, totalWidth, stripHeight)
        addView(strip, LayoutParams(totalWidth, stripHeight))
    }

    fun updateBadge(count: Int) {
        strip.wordCount = count
        strip.invalidate()
    }

    fun playPulse() {
        // 脉冲发光
        strip.pulseAlpha = 1f
        ObjectAnimator.ofFloat(strip, "pulseAlpha", 1f, 0f).apply {
            duration = 500
            start()
        }

        // 横向膨胀 → 收回（像吸进去）
        val scaleXUp = ObjectAnimator.ofFloat(strip, "scaleX", 1f, 2f).apply { duration = 100 }
        val scaleXDown = ObjectAnimator.ofFloat(strip, "scaleX", 2f, 0.6f).apply { duration = 120 }
        val scaleXRecover = ObjectAnimator.ofFloat(strip, "scaleX", 0.6f, 1f).apply {
            duration = 300
            interpolator = OvershootInterpolator(3f)
        }

        // 纵向配合：微缩再弹回
        val scaleYDown = ObjectAnimator.ofFloat(strip, "scaleY", 1f, 0.8f).apply { duration = 120 }
        val scaleYRecover = ObjectAnimator.ofFloat(strip, "scaleY", 0.8f, 1f).apply {
            duration = 350
            interpolator = OvershootInterpolator(2.5f)
        }

        AnimatorSet().apply {
            playSequentially(scaleXUp, scaleXDown, scaleXRecover)
            start()
        }
        AnimatorSet().apply {
            play(scaleYDown).after(100)
            play(scaleYRecover).after(scaleYDown)
            start()
        }
    }

    fun enableDrag(windowManager: WindowManager, params: WindowManager.LayoutParams) {
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var mode = MODE_NONE  // 0=未定, 1=上下拖, 2=左拉, 3=点击

        strip.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    mode = MODE_NONE
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX  // 负数=向左
                    val dy = event.rawY - initialTouchY

                    if (mode == MODE_NONE) {
                        // 判断意图
                        if (abs(dy) > dp(8) && abs(dy) > abs(dx)) {
                            mode = MODE_DRAG_Y
                        } else if (dx < -dp(8)) {
                            mode = MODE_PULL
                        }
                    }

                    when (mode) {
                        MODE_DRAG_Y -> {
                            params.y = initialY + dy.toInt()
                            windowManager.updateViewLayout(this, params)
                        }
                        MODE_PULL -> {
                            // 视觉反馈：条被拉出来一点
                            val pull = (-dx).coerceIn(0f, pullThreshold * 1.5f)
                            strip.pullOffset = pull
                            strip.invalidate()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    when (mode) {
                        MODE_PULL -> {
                            val dx = event.rawX - initialTouchX
                            if (-dx > pullThreshold) {
                                onStripPullOut?.invoke()
                            }
                            // 弹回
                            strip.pullOffset = 0f
                            strip.invalidate()
                        }
                        MODE_NONE -> {
                            // 没有移动=点击
                            onStripClick?.invoke()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    strip.pullOffset = 0f
                    strip.invalidate()
                    true
                }
                else -> false
            }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val MODE_NONE = 0
        private const val MODE_DRAG_Y = 1
        private const val MODE_PULL = 2
    }

    class StripDrawView(
        context: Context,
        private val visibleW: Int,
        private val totalW: Int,
        private val h: Int
    ) : View(context) {

        var wordCount = 0
        var pullOffset = 0f   // 被拉出的距离

        var pulseAlpha = 0f
            set(value) {
                field = value
                invalidate()
            }

        // 空=半透明蓝灰，满=橙色
        private val emptyColor = Color.parseColor("#554A90D9")
        private val fullColor = Color.parseColor("#E0E8752A")
        private val pulseWhite = Color.parseColor("#FFFFFF")

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        override fun onDraw(canvas: Canvas) {
            // 绘制宽度 = 露出部分 + 拉出偏移
            val drawW = visibleW + pullOffset
            val radius = visibleW / 2f

            // 只画左半边圆角（右边贴屏幕边缘是直角）
            val rect = RectF(totalW - drawW, 0f, totalW.toFloat(), h.toFloat())

            // 颜色插值
            val ratio = (wordCount.coerceAtMost(5) / 5f)
            paint.color = lerpColor(emptyColor, fullColor, ratio)
            canvas.drawRoundRect(rect, radius, radius, paint)

            // 脉冲层
            if (pulseAlpha > 0f) {
                pulsePaint.color = Color.argb((pulseAlpha * 180).toInt(), 255, 255, 255)
                canvas.drawRoundRect(rect, radius, radius, pulsePaint)
            }
        }

        private fun lerpColor(from: Int, to: Int, t: Float): Int {
            return Color.argb(
                lerp(Color.alpha(from), Color.alpha(to), t),
                lerp(Color.red(from), Color.red(to), t),
                lerp(Color.green(from), Color.green(to), t),
                lerp(Color.blue(from), Color.blue(to), t)
            )
        }

        private fun lerp(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).toInt()
    }
}
