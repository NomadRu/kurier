package com.example.courier

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Прозрачный слой: джойстик (левая половина), свайп-камера (правая половина),
 * кнопки «Действие», «Телефон», «Пауза», «Скутер», а также экраны телефона,
 * паузы и завершения заказа.
 */
class TouchControls(
    context: Context,
    private val playerController: PlayerController,
    private val gameState: GameState
) : View(context) {

    // Колбэки, устанавливаются снаружи
    var onInteract: () -> Unit = {}
    var onAcceptOrder: (Int) -> Unit = {}
    var onToggleScooter: () -> Unit = {}
    var onCloseResult: () -> Unit = {}

    private val density = resources.displayMetrics.density

    // Плотности и размеры (в dp)
    private val btnRadiusDp = 52f
    private val joyRadiusDp = 130f
    private val marginDp = 28f

    private val btnRadius = btnRadiusDp * density
    private val joyRadius = joyRadiusDp * density
    private val margin = marginDp * density

    // Инсеты
    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    // Прямоугольники кнопок
    private val actionBtn = RectF()
    private val phoneBtn = RectF()
    private val pauseBtn = RectF()
    private val scooterBtn = RectF()

    // Джойстик
    private var joyTouchId = -1
    private var joyStartX = 0f
    private var joyStartY = 0f
    private var joyKnobX = 0f
    private var joyKnobY = 0f
    private var joyActive = false

    // Свайп камеры
    private var lookTouchId = -1
    private var lookLastX = 0f
    private var lookLastY = 0f

    // Нажатия кнопок
    private var actionPressed = false
    private var phonePressed = false
    private var pausePressed = false

    // Кнопки в экране телефона
    private val orderButtons = ArrayList<Pair<RectF, Int>>()
    private var lastShowPhone = false

    // Paint-объекты
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
        textSize = 16f * density
    }
    private val bigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
        textSize = 34f * density
    }
    private val smallTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = 0xFFCCCCCC.toInt()
        textSize = 13f * density
    }

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        insetLeft = insets.systemWindowInsetLeft
        insetTop = insets.systemWindowInsetTop
        insetRight = insets.systemWindowInsetRight
        insetBottom = insets.systemWindowInsetBottom
        updateLayout()
        return insets
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateLayout()
    }

    private fun updateLayout() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        // Действие: справа снизу
        actionBtn.set(
            w - btnRadius * 2 - margin - insetRight,
            h - btnRadius * 2 - margin - insetBottom,
            w - margin - insetRight,
            h - margin - insetBottom
        )

        // Телефон: справа сверху
        phoneBtn.set(
            w - btnRadius * 2 - margin - insetRight,
            insetTop + margin,
            w - margin - insetRight,
            insetTop + margin + btnRadius * 2
        )

        // Пауза: по центру сверху (маленькая)
        val pr = btnRadius * 0.55f
        pauseBtn.set(
            w / 2 - pr, insetTop + margin,
            w / 2 + pr, insetTop + margin + pr * 2
        )

        // Скутер: слева сверху
        scooterBtn.set(
            insetLeft + margin,
            insetTop + margin,
            insetLeft + margin + btnRadius * 2,
            insetTop + margin + btnRadius * 2
        )

        // Центр джойстика
        val joyCx = insetLeft + joyRadius + margin
        val joyCy = h - joyRadius - margin - insetBottom
        joyCenterX = joyCx
        joyCenterY = joyCy
    }

    private var joyCenterX = 0f
    private var joyCenterY = 0f

    private fun rebuildPhoneLayout() {
        orderButtons.clear()
        if (!gameState.showPhone) return
        val w = width.toFloat()
        val h = height.toFloat()

        val padTop = insetTop + 80f * density
        val padBottom = insetBottom + 80f * density
        val listLeft = insetLeft + 40f * density
        val listRight = w - insetRight - 40f * density
        val listWidth = listRight - listLeft

        val cardMargin = 12f * density
        val availHeight = h - padTop - padBottom - cardMargin * 2
        val cardHeight = min(availHeight / Config.MAX_ORDERS, 240f * density)

        for (i in 0 until Config.MAX_ORDERS) {
            val top = padTop + i * (cardHeight + cardMargin)
            val cardLeft = listLeft
            val cardRight = listLeft + listWidth
            val btnW = 160f * density
            val btnH = 60f * density
            val btn = RectF(
                cardRight - btnW - 20f * density,
                top + cardHeight - btnH - 20f * density,
                cardRight - 20f * density,
                top + cardHeight - 20f * density
            )
            orderButtons.add(btn to i)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Экран завершения заказа
        if (gameState.showOrderComplete) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                onCloseResult()
            }
            return true
        }
        // Пауза
        if (gameState.paused) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                gameState.post { gameState.paused = false }
            }
            return true
        }
        // Экран телефона
        if (gameState.showPhone) {
            handlePhoneTouch(event)
            return true
        }
        // Игровой ввод
        handleGameTouch(event)
        return true
    }

    private fun handlePhoneTouch(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val x = event.x
            val y = event.y
            val canAccept = gameState.currentOrder == null
            for ((rect, idx) in orderButtons) {
                if (rect.contains(x, y)) {
                    if (canAccept && gameState.orders[idx] != null) {
                        onAcceptOrder(idx)
                    }
                    return
                }
            }
            gameState.post { gameState.showPhone = false }
        }
    }

    private fun handleGameTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y

                if (actionBtn.contains(x, y) && gameState.actionPrompt.isNotEmpty()) {
                    actionPressed = true
                    invalidate()
                    return
                }
                if (phoneBtn.contains(x, y)) {
                    phonePressed = true
                    invalidate()
                    return
                }
                if (pauseBtn.contains(x, y)) {
                    pausePressed = true
                    invalidate()
                    return
                }
                if (gameState.nearScooter && scooterBtn.contains(x, y)) {
                    onToggleScooter()
                    invalidate()
                    return
                }

                // Иначе — джойстик или камера
                if (x < width / 2f) {
                    joyTouchId = event.getPointerId(0)
                    joyStartX = x
                    joyStartY = y
                    joyActive = true
                    updateJoystick(x, y)
                } else {
                    lookTouchId = event.getPointerId(0)
                    lookLastX = x
                    lookLastY = y
                }
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val px = event.getX(idx)
                val py = event.getY(idx)
                if (px < width / 2f && joyTouchId == -1) {
                    joyTouchId = pid
                    joyStartX = px
                    joyStartY = py
                    joyActive = true
                    updateJoystick(px, py)
                } else if (px >= width / 2f && lookTouchId == -1) {
                    lookTouchId = pid
                    lookLastX = px
                    lookLastY = py
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val px = event.getX(i)
                    val py = event.getY(i)
                    if (pid == joyTouchId) {
                        updateJoystick(px, py)
                    } else if (pid == lookTouchId) {
                        val dx = px - lookLastX
                        val dy = py - lookLastY
                        playerController.addLook(dx, dy)
                        lookLastX = px
                        lookLastY = py
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                if (pid == joyTouchId) {
                    joyTouchId = -1
                    joyActive = false
                    joyKnobX = 0f
                    joyKnobY = 0f
                    playerController.setMovement(0f, 0f)
                }
                if (pid == lookTouchId) {
                    lookTouchId = -1
                }
                if (actionPressed) {
                    actionPressed = false
                    onInteract()
                }
                if (phonePressed) {
                    phonePressed = false
                    gameState.post { gameState.showPhone = !gameState.showPhone }
                }
                if (pausePressed) {
                    pausePressed = false
                    gameState.post { gameState.paused = true }
                }
            }
        }
        invalidate()
    }

    private fun updateJoystick(x: Float, y: Float) {
        val dx = x - joyStartX
        val dy = y - joyStartY
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1f) return

        val clamped = min(len, joyRadius)
        val nx = dx / len * (clamped / joyRadius)
        val ny = dy / len * (clamped / joyRadius)

        joyKnobX = nx
        joyKnobY = ny

        if (clamped < joyRadius * Config.JOYSTICK_DEADZONE) {
            playerController.setMovement(0f, 0f)
        } else {
            playerController.setMovement(nx, -ny)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (gameState.showPhone != lastShowPhone) {
            lastShowPhone = gameState.showPhone
            if (gameState.showPhone) rebuildPhoneLayout()
        }

        if (!gameState.showPhone && !gameState.paused && !gameState.showOrderComplete) {
            drawJoystick(canvas)
            drawButtons(canvas)
        }
        if (gameState.showPhone) drawPhone(canvas)
        if (gameState.paused) drawPause(canvas)
        if (gameState.showOrderComplete) drawOrderComplete(canvas)

        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

    private fun drawJoystick(canvas: Canvas) {
        val cx = joyCenterX
        val cy = joyCenterY

        fillPaint.color = 0x33FFFFFF
        canvas.drawCircle(cx, cy, joyRadius, fillPaint)
        strokePaint.color = 0x66FFFFFF
        canvas.drawCircle(cx, cy, joyRadius, strokePaint)

        val kx = cx + joyKnobX * joyRadius
        val ky = cy + joyKnobY * joyRadius
        fillPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(kx, ky, joyRadius * 0.35f, fillPaint)
    }

    private fun drawButtons(canvas: Canvas) {
        // Действие
        if (gameState.actionPrompt.isNotEmpty()) {
            drawRoundButton(
                canvas, actionBtn,
                fillColor = if (actionPressed) 0xFFE0A020.toInt() else 0xFFD08820.toInt(),
                label = gameState.actionPrompt,
                labelSize = 15f
            )
        }

        // Телефон
        drawRoundButton(
            canvas, phoneBtn,
            fillColor = if (phonePressed) 0xFF2090E0.toInt() else 0xFF3080C0.toInt(),
            label = "ТЕЛЕФОН",
            labelSize = 14f
        )

        // Пауза (круглая маленькая)
        fillPaint.color = if (pausePressed) 0xFF404040.toInt() else 0xCC202020.toInt()
        canvas.drawCircle(pauseBtn.centerX(), pauseBtn.centerY(), pauseBtn.width() * 0.5f, fillPaint)
        strokePaint.color = 0xFFFFFFFF.toInt()
        strokePaint.strokeWidth = 3f * density
        val cx = pauseBtn.centerX()
        val cy = pauseBtn.centerY()
        val hh = pauseBtn.width() * 0.22f
        val ww = pauseBtn.width() * 0.08f
        canvas.drawRect(cx - hh * 0.6f - ww, cy - hh, cx - hh * 0.6f + ww, cy + hh, strokePaint)
        canvas.drawRect(cx + hh * 0.6f - ww, cy - hh, cx + hh * 0.6f + ww, cy + hh, strokePaint)

        // Скутер
        if (gameState.nearScooter) {
            val label = if (gameState.isOnScooter) "СЛЕЗТЬ" else "СКУТЕР"
            drawRoundButton(
                canvas, scooterBtn,
                fillColor = 0xFF20A050.toInt(),
                label = label,
                labelSize = 14f
            )
        }
    }

    private fun drawRoundButton(
        canvas: Canvas,
        rect: RectF,
        fillColor: Int,
        label: String,
        labelSize: Float
    ) {
        val r = min(rect.width(), rect.height()) * 0.25f
        fillPaint.color = fillColor
        canvas.drawRoundRect(rect, r, r, fillPaint)
        strokePaint.color = 0xFFFFFFFF.toInt()
        strokePaint.strokeWidth = 2f * density
        canvas.drawRoundRect(rect, r, r, strokePaint)

        textPaint.textSize = labelSize * density
        textPaint.color = Color.WHITE
        val tx = rect.centerX()
        val ty = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, tx, ty, textPaint)
    }

    private fun drawPhone(canvas: Canvas) {
        // Затемняем фон
        fillPaint.color = 0xCC000000.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)

        // Заголовок
        bigTextPaint.color = Color.WHITE
        canvas.drawText("ЗАКАЗЫ", width / 2f, insetTop + 56f * density, bigTextPaint)

        val canAccept = gameState.currentOrder == null

        for (i in 0 until Config.MAX_ORDERS) {
            val order = gameState.orders[i]
            val rect = orderButtons.getOrNull(i)?.first ?: continue
            // Позиция карточки: вычисляем ту же, что в rebuildPhoneLayout
            val padTop = insetTop + 80f * density
            val padBottom = insetBottom + 80f * density
            val listLeft = insetLeft + 40f * density
            val listRight = width - insetRight - 40f * density
            val cardMargin = 12f * density
            val availHeight = height - padTop - padBottom - cardMargin * 2
            val cardHeight = min(availHeight / Config.MAX_ORDERS, 240f * density)
            val top = padTop + i * (cardHeight + cardMargin)
            val cardRect = RectF(listLeft, top, listRight, top + cardHeight)

            // Карточка
            fillPaint.color = if (order != null) 0xFF203040.toInt() else 0xFF141820.toInt()
            canvas.drawRoundRect(cardRect, 16f * density, 16f * density, fillPaint)
            strokePaint.color = 0xFF4A6070.toInt()
            strokePaint.strokeWidth = 2f * density
            canvas.drawRoundRect(cardRect, 16f * density, 16f * density, strokePaint)

            if (order == null) {
                smallTextPaint.textSize = 15f * density
                canvas.drawText("Нет заказа", cardRect.centerX(), cardRect.centerY(), smallTextPaint)
                continue
            }

            // Название ресторана
            textPaint.color = 0xFFFFD060.toInt()
            textPaint.textSize = 18f * density
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(order.restaurantName, cardRect.left + 20f * density, cardRect.top + 36f * density, textPaint)

            // Клиент
            textPaint.color = Color.WHITE
            textPaint.textSize = 15f * density
            canvas.drawText("→ ${order.customerName}", cardRect.left + 20f * density, cardRect.top + 68f * density, textPaint)

            // Награда
            textPaint.color = 0xFF80E080.toInt()
            textPaint.textSize = 16f * density
            canvas.drawText("${order.reward.toInt()} ₽", cardRect.left + 20f * density, cardRect.top + 100f * density, textPaint)

            // Кнопка
            val btn = orderButtons[i].first
            val btnLabel = if (canAccept) "ПРИНЯТЬ" else "ЗАНЯТО"
            val btnColor = if (canAccept) 0xFF20A050.toInt() else 0xFF505050.toInt()
            fillPaint.color = btnColor
            canvas.drawRoundRect(btn, 12f * density, 12f * density, fillPaint)
            strokePaint.color = 0xFFFFFFFF.toInt()
            strokePaint.strokeWidth = 2f * density
            canvas.drawRoundRect(btn, 12f * density, 12f * density, strokePaint)

            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 15f * density
            val tx = btn.centerX()
            val ty = btn.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(btnLabel, tx, ty, textPaint)
        }

        // Подсказка
        smallTextPaint.textSize = 13f * density
        canvas.drawText("Коснитесь вне карточек, чтобы закрыть", width / 2f, height - insetBottom - 24f * density, smallTextPaint)
    }

    private fun drawPause(canvas: Canvas) {
        fillPaint.color = 0xDD000000.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)

        bigTextPaint.color = Color.WHITE
        canvas.drawText("ПАУЗА", width / 2f, height / 2f - 30f * density, bigTextPaint)

        smallTextPaint.textSize = 16f * density
        smallTextPaint.color = 0xFFD0D0D0.toInt()
        canvas.drawText("Коснитесь экрана, чтобы продолжить", width / 2f, height / 2f + 40f * density, smallTextPaint)
    }

    private fun drawOrderComplete(canvas: Canvas) {
        fillPaint.color = 0xDD000000.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)

        val res = gameState.lastResult
        bigTextPaint.color = 0xFF80FF80.toInt()
        canvas.drawText("ЗАКАЗ ДОСТАВЛЕН!", width / 2f, height / 2f - 80f * density, bigTextPaint)

        if (res != null) {
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.WHITE
            textPaint.textSize = 22f * density
            canvas.drawText("Базовая оплата: ${res.baseReward.toInt()} ₽", width / 2f, height / 2f - 20f * density, textPaint)

            textPaint.color = 0xFFFFD060.toInt()
            canvas.drawText("Чаевые: ${res.tip.toInt()} ₽", width / 2f, height / 2f + 20f * density, textPaint)

            textPaint.color = 0xFFFFE060.toInt()
            val stars = "★".repeat(res.stars) + "☆".repeat(5 - res.stars)
            textPaint.textSize = 34f * density
            canvas.drawText(stars, width / 2f, height / 2f + 80f * density, textPaint)
        }

        smallTextPaint.textSize = 15f * density
        smallTextPaint.color = 0xFFB0B0B0.toInt()
        canvas.drawText("Коснитесь экрана для продолжения", width / 2f, height / 2f + 160f * density, smallTextPaint)
    }
}
