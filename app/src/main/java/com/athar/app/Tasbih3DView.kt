package com.athar.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Tasbih3DView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val count = 33
    private var rotation = -PI.toFloat() / 2f
    private var counter = 0
    private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD9BE80.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
    }
    private val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFE6A0.toInt()
        style = Paint.Style.FILL
    }

    var onBeadPressed: (() -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "مسبحة ثلاثية الأبعاد، المس الخرز للتسبيح"
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            moveOneBead()
            onBeadPressed?.invoke()
        }
    }

    fun setCounter(value: Int) {
        counter = value.coerceAtLeast(0)
        invalidate()
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun moveOneBead() {
        val start = rotation
        val end = start + (2f * PI.toFloat() / count.toFloat())
        ValueAnimator.ofFloat(start, end).apply {
            duration = 270
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                rotation = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radiusX = (width * 0.36f).coerceAtMost(dp(138f))
        val radiusY = (height * 0.34f).coerceAtMost(dp(82f))
        if (radiusX <= 0f || radiusY <= 0f) return

        // Soft shadow below the strand.
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66202A21
            style = Paint.Style.STROKE
            strokeWidth = dp(14f)
        }
        canvas.drawOval(cx - radiusX, cy - radiusY + dp(7f), cx + radiusX, cy + radiusY + dp(7f), shadow)
        canvas.drawOval(cx - radiusX, cy - radiusY, cx + radiusX, cy + radiusY, stringPaint)

        // Draw far beads first and near beads last for real depth ordering.
        val beads = (0 until count).map { index ->
            val angle = rotation + index * 2f * PI.toFloat() / count.toFloat()
            Triple(index, angle, sin(angle))
        }.sortedBy { it.third }

        beads.forEach { (index, angle, depth) ->
            val perspective = 0.67f + 0.33f * ((depth + 1f) / 2f)
            val beadRadius = dp(8.2f) * perspective
            val x = cx + cos(angle) * radiusX
            val y = cy + depth * radiusY
            val gold = index == (counter % count)
            val light = if (gold) 0xFFFFE2A0.toInt() else 0xFFB7D4B7.toInt()
            val mid = if (gold) 0xFFD09D4F.toInt() else 0xFF397A5C.toInt()
            val dark = if (gold) 0xFF684323.toInt() else 0xFF0A2B21.toInt()
            beadPaint.shader = RadialGradient(
                x - beadRadius * 0.34f,
                y - beadRadius * 0.42f,
                beadRadius * 1.75f,
                intArrayOf(light, mid, dark),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, beadRadius, beadPaint)
            beadPaint.shader = null
            shinePaint.color = 0x99FFFFFF.toInt()
            canvas.drawCircle(x - beadRadius * 0.34f, y - beadRadius * 0.38f, beadRadius * 0.18f, shinePaint)
            if (gold) {
                markerPaint.alpha = 220
                canvas.drawCircle(x, y, dp(2.1f) * perspective, markerPaint)
            }
        }

        // Decorative imam bead at the top of the loop.
        val nodeX = cx
        val nodeY = cy - radiusY - dp(12f)
        val nodeR = dp(7f)
        beadPaint.shader = RadialGradient(
            nodeX - nodeR * 0.35f, nodeY - nodeR * 0.4f, nodeR * 1.5f,
            intArrayOf(0xFFFFE7B0.toInt(), 0xFFD2A45E.toInt(), 0xFF644323.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(nodeX, nodeY, nodeR, beadPaint)
        beadPaint.shader = null
        canvas.drawCircle(nodeX - nodeR * 0.3f, nodeY - nodeR * 0.35f, nodeR * 0.17f, shinePaint)
    }
}
