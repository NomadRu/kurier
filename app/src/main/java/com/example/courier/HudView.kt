package com.example.courier

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Неинтерактивный слой HUD: деньги, рейтинг, время, текущий заказ,
 * таймер и стрелка-компас к активной цели.
 */
class HudView(
    context: Context,
    private val gs: GameState,
    private val player: PlayerController
) : View(context) {

    private val density = resources.displayMetrics.density

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
        textSize = 18f * density
    }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD0D0D0.toInt()
        textSize = 13f * density
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFD040.toInt()
    }
    private val arrowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x55000000
    }

    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    private var insetApplied = false

    override fun onApplyWindowInsets(insets: android.view.WindowInsets): android.view.WindowInsets {
        insetLeft = insets.systemWindowInsetLeft
        insetTop = insets.systemWindowInsetTop
        insetRight = insets.systemWindowInsetRight
        insetBottom = insets.systemWindowInsetBottom
        insetApplied = true
        invalidate()
        return insets
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (gs.paused || gs.showOrderComplete) return

        drawStats(canvas)
        drawTime(canvas)
        drawOrderInfo(canvas)
        drawArrow(canvas)

        postInvalidateOnAnimation()
    }

    private fun drawStats(canvas: Canvas) {
        val x = insetLeft + 20f * density
        val y0 = insetTop + 130f * density

        textPaint.color = 0xFF80FF80.toInt()
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 20f * density
        canvas.drawText("${gs.money.toInt()} ₽", x, y0, textPaint)

        smallPaint.color = 0xFFFFD040.toInt()
        smallPaint.textSize = 16f * density
        val stars = buildString {
            val full = gs.rating.toInt()
            for (i in 0 until 5) {
                append(if (i < full) "★" else "☆")
            }
        }
        canvas.drawText("$stars  ${String.format("%.1f", gs.rating)}", x, y0 + 24f * density, smallPaint)
    }

    private fun drawTime(canvas: Canvas) {
        val cx = width / 2f
        val y = insetTop + 16f * density
        val hh = gs.gameTime.toInt()
        val mm = ((gs.gameTime - hh) * 60f).toInt()
        val timeStr = String.format("%02d:%02d", hh, mm)

        smallPaint.color = 0xFFFFFFFF.toInt()
        smallPaint.textAlign = Paint.Align.CENTER
        smallPaint.textSize = 14f * density
        canvas.drawText(timeStr, cx, y + 14f * density, smallPaint)
    }

    private fun drawOrderInfo(canvas: Canvas) {
        val o = gs.currentOrder
        if (o == null) {
            smallPaint.color = 0xFF909090.toInt()
            smallPaint.textAlign = Paint.Align.CENTER
            smallPaint.textSize = 14f * density
            canvas.drawText("Нет активного заказа", width / 2f, insetTop + 60f * density, smallPaint)
            return
        }

        val cx = width / 2f
        val y = insetTop + 56f * density

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 15f * density
        textPaint.color = 0xFFFFD060.toInt()

        when (gs.orderState) {
            OrderState.ACCEPTED -> {
                val ready = gs.prepTimer <= 0f
                if (ready) {
                    textPaint.color = 0xFF80FF80.toInt()
                    canvas.drawText("Еда готова: ${o.restaurantName}", cx, y, textPaint)
                } else {
                    canvas.drawText("Готовится: ${o.restaurantName}", cx, y, textPaint)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = 20f * density
                    val sec = gs.prepTimer.toInt()
                    canvas.drawText(String.format("%d:%02d", sec / 60, sec % 60), cx, y + 24f * density, textPaint)
                }
            }
            OrderState.PICKED_UP -> {
                canvas.drawText("Доставить: ${o.customerName}", cx, y, textPaint)
                val sec = gs.deliveryTimer.toInt()
                textPaint.color = if (gs.deliveryTimer < 30f) 0xFFFF5050.toInt() else Color.WHITE
                textPaint.textSize = 20f * density
                canvas.drawText(String.format("%d:%02d", sec / 60, sec % 60), cx, y + 24f * density, textPaint)
            }
            else -> {}
        }
    }

    private fun drawArrow(canvas: Canvas) {
        val target = when (gs.orderState) {
            OrderState.ACCEPTED -> gs.currentOrder?.let { Pair(it.rx, it.rz) }
            OrderState.PICKED_UP -> gs.currentOrder?.let { Pair(it.cx, it.cz) }
            else -> null
        } ?: return

        val dx = target.first - player.posX
        val dz = target.second - player.posZ
        val yaw = player.yaw
        val forward = -dx * sin(yaw) - dz * cos(yaw)
        val right = dx * cos(yaw) - dz * sin(yaw)
        val angleRad = atan2(right, forward)
        val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()

        val cx = width / 2f
        val cy = height * 0.72f
        val radius = 42f * density

        canvas.drawCircle(cx, cy, radius * 1.4f, arrowBgPaint)

        canvas.save()
        canvas.rotate(angleDeg, cx, cy)

        val path = Path()
        path.moveTo(cx, cy - radius)
        path.lineTo(cx - radius * 0.55f, cy + radius * 0.5f)
        path.lineTo(cx, cy + radius * 0.15f)
        path.lineTo(cx + radius * 0.55f, cy + radius * 0.5f)
        path.close()
        canvas.drawPath(path, arrowPaint)

        canvas.restore()
    }
}
