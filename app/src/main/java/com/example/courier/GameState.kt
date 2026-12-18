package com.example.courier

import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Общее состояние игры. Доступно из UI- и GL-потока.
 * Простые примитивы помечены @Volatile; сложные мутации — через очередь действий
 * (drainActions() вызывается в начале кадра на GL-потоке).
 */
class GameState {

    // Сохранённый прогресс
    @Volatile var money: Float = 0f
    @Volatile var rating: Float = 5f
    @Volatile var ordersDone: Int = 0

    // Время суток (0..24)
    @Volatile var gameTime: Float = Config.GAME_START_TIME

    // Погода
    @Volatile var isRaining: Boolean = false
    @Volatile var rainIntensity: Float = 0f

    // Пауза / меню
    @Volatile var paused: Boolean = false
    @Volatile var showPhone: Boolean = false
    @Volatile var showOrderComplete: Boolean = false

    // Текущий заказ
    @Volatile var currentOrder: Order? = null
    @Volatile var orderState: OrderState = OrderState.AVAILABLE
    @Volatile var prepTimer: Float = 0f
    @Volatile var deliveryTimer: Float = 0f
    @Volatile var lastResult: OrderResult? = null

    // Транспорт
    @Volatile var isOnScooter: Boolean = false
    @Volatile var nearScooter: Boolean = false
    @Volatile var scooterX: Float = 0f
    @Volatile var scooterZ: Float = 0f

    // Контекстное действие
    @Volatile var nearActionPoint: Boolean = false
    @Volatile var actionPrompt: String = ""

    // Слоты заказов (заполняет OrderSystem)
    val orders: Array<Order?> = arrayOfNulls(Config.MAX_ORDERS)

    // Очередь действий UI -> GL
    private val actionQueue = ConcurrentLinkedQueue<Runnable>()

    fun post(action: Runnable) {
        actionQueue.offer(action)
    }

    fun drainActions() {
        while (true) {
            val a = actionQueue.poll() ?: break
            try {
                a.run()
            } catch (_: Throwable) {
                // Не роняем игровой цикл
            }
        }
    }

    fun advanceTime(dt: Float) {
        gameTime = (gameTime + dt * 24f / Config.DAY_DURATION_SEC) % 24f
    }

    fun resetTransient() {
        currentOrder = null
        orderState = OrderState.AVAILABLE
        prepTimer = 0f
        deliveryTimer = 0f
        showPhone = false
        showOrderComplete = false
        actionPrompt = ""
        nearActionPoint = false
    }
}
