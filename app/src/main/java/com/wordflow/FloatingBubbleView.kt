package com.wordflow

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class FloatingBubbleView(context: Context) : FrameLayout(context) {

    var onBubbleClick: (() -> Unit)? = null

    private val bubble: View
    private var card: ViewGroup? = null
    private val bubbleSize = dp(48)
    private val accentColor = Color.parseColor("#4A90D9")

    init {
        bubble = BubbleCircle(context, accentColor, bubbleSize)
        bubble.setOnClickListener { onBubbleClick?.invoke() }
        addView(bubble, LayoutParams(bubbleSize, bubbleSize))
    }

    fun showCard(
        word: String,
        phonetic: String,
        definition: String,
        onSave: () -> Unit,
        onDismiss: () -> Unit
    ) {
        // 先移除旧卡片
        card?.let { removeView(it) }

        val cardView = buildCard(word, phonetic, definition, onSave = {
            onSave()
            vibrate()
            hideCard()
        }, onDismiss = {
            onDismiss()
            hideCard()
        })

        card = cardView
        addView(cardView)

        // 让悬浮球高亮
        (bubble as? BubbleCircle)?.setHighlight(true)
    }

    private fun hideCard() {
        card?.let { removeView(it) }
        card = null
        (bubble as? BubbleCircle)?.setHighlight(false)
    }

    private fun buildCard(
        word: String,
        phonetic: String,
        definition: String,
        onSave: () -> Unit,
        onDismiss: () -> Unit
    ): LinearLayout {
        val cardWidth = dp(280)
        val padding = dp(16)

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)

            background = CardBackground(context)
            elevation = 8f

            val params = LayoutParams(cardWidth, LayoutParams.WRAP_CONTENT)
            params.gravity = Gravity.END
            params.topMargin = bubbleSize + dp(8)
            params.marginEnd = dp(4)
            layoutParams = params

            // 单词
            addView(TextView(context).apply {
                text = word
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setTextColor(Color.parseColor("#1A1A1A"))
                paint.isFakeBoldText = true
            })

            // 音标
            if (phonetic.isNotBlank()) {
                addView(TextView(context).apply {
                    text = "/$phonetic/"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(Color.parseColor("#888888"))
                    setPadding(0, dp(4), 0, 0)
                })
            }

            // 释义
            addView(TextView(context).apply {
                text = definition
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(Color.parseColor("#333333"))
                setPadding(0, dp(12), 0, 0)
                maxLines = 4
            })

            // 按钮行
            val buttonRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(0, dp(16), 0, 0)
            }

            buttonRow.addView(Button(context).apply {
                text = "取消"
                setTextColor(Color.parseColor("#666666"))
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { onDismiss() }
            })

            buttonRow.addView(Button(context).apply {
                text = "存入词池"
                setTextColor(Color.WHITE)
                setBackgroundColor(accentColor)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener { onSave() }
            })

            addView(buttonRow)
        }
    }

    fun enableDrag(windowManager: WindowManager, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (initialTouchX - event.rawX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) isDragging = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(this, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        onBubbleClick?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun vibrate() {
        val manager = context.getSystemService(VibratorManager::class.java)
        manager.defaultVibrator.vibrate(
            VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    // 悬浮球圆形绘制
    private class BubbleCircle(context: Context, private val color: Int, private val size: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var highlight = false
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            textSize = size * 0.4f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }

        fun setHighlight(on: Boolean) {
            highlight = on
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val radius = size / 2f
            paint.color = if (highlight) Color.parseColor("#E8752A") else color
            canvas.drawCircle(radius, radius, radius - 2, paint)
            val yPos = radius - (textPaint.descent() + textPaint.ascent()) / 2
            canvas.drawText("W", radius, yPos, textPaint)
        }
    }

    // 卡片圆角背景
    private class CardBackground(context: Context) : android.graphics.drawable.Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private val radius = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 16f, context.resources.displayMetrics
        )

        override fun draw(canvas: Canvas) {
            canvas.drawRoundRect(
                RectF(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat()),
                radius, radius, paint
            )
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }
}
