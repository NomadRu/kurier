package com.example.courier

import kotlin.math.sqrt
import kotlin.random.Random

class OrderSystem {

    private var restaurants: List<Pair<Float, Float>> = emptyList()
    private var customers: List<Pair<Float, Float>> = emptyList()
    private val rng = Random(System.currentTimeMillis())

    private val orderSlots = arrayOfNulls<Order>(Config.MAX_ORDERS)
    private var currentOrder: Order? = null
    private var currentSlot: Int = -1
    private var state: OrderState = OrderState.AVAILABLE
    private var prepTimer = 0f
    private var deliveryTimer = 0f

    private val restaurantNames = arrayOf(
        "Бистро", "Таверна", "Пиццерия", "Суши-бар", "Кафе", "Столовая", "Гриль", "Кофейня"
    )
    private val customerNames = arrayOf(
        "Анна", "Иван", "Мария", "Пётр", "Ольга", "Сергей", "Дарья", "Николай", "Елена", "Максим"
    )

    fun init(restaurants: List<Pair<Float, Float>>, customers: List<Pair<Float, Float>>) {
        this.restaurants = restaurants
        this.customers = customers
        for (i in 0 until Config.MAX_ORDERS) generateSlot(i)
    }

    private fun generateSlot(idx: Int) {
        if (restaurants.isEmpty() || customers.isEmpty()) return
        val r = restaurants[rng.nextInt(restaurants.size)]
        val c = customers[rng.nextInt(customers.size)]
        val rname = restaurantNames[rng.nextInt(restaurantNames.size)]
        val cname = customerNames[rng.nextInt(customerNames.size)]
        val reward = Config.BASE_ORDER_REWARD + rng.nextInt(60).toFloat()
        orderSlots[idx] = Order(idx, rname, cname, r.first, r.second, c.first, c.second, reward)
    }

    fun getSlot(i: Int): Order? = orderSlots[i]

    fun acceptOrder(idx: Int, gs: GameState) {
        if (currentOrder != null) return
        val o = orderSlots[idx] ?: return
        currentOrder = o
        currentSlot = idx
        state = OrderState.ACCEPTED
        prepTimer = Config.ORDER_PREP_TIME
        deliveryTimer = 0f

        gs.currentOrder = o
        gs.orderState = OrderState.ACCEPTED
        gs.prepTimer = prepTimer
        gs.deliveryTimer = 0f
    }

    fun update(dt: Float, player: PlayerController, gs: GameState) {
        // Таймеры
        if (state == OrderState.ACCEPTED && prepTimer > 0f) {
            prepTimer -= dt
            if (prepTimer < 0f) prepTimer = 0f
        }
        if (state == OrderState.PICKED_UP && deliveryTimer > 0f) {
            deliveryTimer -= dt
            if (deliveryTimer < 0f) deliveryTimer = 0f
        }

        gs.prepTimer = prepTimer
        gs.deliveryTimer = deliveryTimer
        gs.orderState = state

        // Близость к точке взаимодействия
        gs.nearActionPoint = false
        gs.actionPrompt = ""

        val o = currentOrder ?: return
        when (state) {
            OrderState.ACCEPTED -> {
                val ready = prepTimer <= 0f
                if (ready && dist(player.posX, player.posZ, o.rx, o.rz) < Config.INTERACT_DISTANCE) {
                    gs.nearActionPoint = true
                    gs.actionPrompt = "Забрать заказ"
                }
            }
            OrderState.PICKED_UP -> {
                if (dist(player.posX, player.posZ, o.cx, o.cz) < Config.INTERACT_DISTANCE) {
                    gs.nearActionPoint = true
                    gs.actionPrompt = "Отдать заказ"
                }
            }
            else -> {}
        }
    }

    /** Возвращает true, если действие было выполнено. */
    fun tryInteract(player: PlayerController, gs: GameState): Boolean {
        val o = currentOrder ?: return false
        when (state) {
            OrderState.ACCEPTED -> {
                if (prepTimer <= 0f && dist(player.posX, player.posZ, o.rx, o.rz) < Config.INTERACT_DISTANCE) {
                    state = OrderState.PICKED_UP
                    deliveryTimer = Config.ORDER_DELIVERY_TIME
                    gs.orderState = OrderState.PICKED_UP
                    gs.deliveryTimer = deliveryTimer
                    return true
                }
            }
            OrderState.PICKED_UP -> {
                if (dist(player.posX, player.posZ, o.cx, o.cz) < Config.INTERACT_DISTANCE) {
                    val result = calculateResult(o, deliveryTimer, Config.ORDER_DELIVERY_TIME)
                    gs.money += result.baseReward + result.tip
                    val newCount = gs.ordersDone + 1
                    gs.rating = (gs.rating * gs.ordersDone + result.stars) / newCount
                    gs.ordersDone = newCount
                    gs.lastResult = result
                    gs.showOrderComplete = true
                    gs.currentOrder = null
                    gs.orderState = OrderState.AVAILABLE

                    // Освободить слот и сгенерировать новый заказ
                    if (currentSlot >= 0) {
                        orderSlots[currentSlot] = null
                        generateSlot(currentSlot)
                    }
                    currentOrder = null
                    currentSlot = -1
                    state = OrderState.AVAILABLE
                    prepTimer = 0f
                    deliveryTimer = 0f
                    return true
                }
            }
            else -> {}
        }
        return false
    }

    /** Позиция активной цели (для стрелки HUD). */
    fun currentTarget(gs: GameState): Pair<Float, Float>? {
        val o = currentOrder ?: return null
        return when (state) {
            OrderState.ACCEPTED -> Pair(o.rx, o.rz)
            OrderState.PICKED_UP -> Pair(o.cx, o.cz)
            else -> null
        }
    }

    private fun calculateResult(o: Order, remaining: Float, total: Float): OrderResult {
        val base = o.reward
        var tip = 0f
        var stars = 1
        if (remaining > 0f) {
            val ratio = remaining / total
            stars = when {
                ratio > 0.6f -> 5
                ratio > 0.4f -> 4
                ratio > 0.2f -> 3
                else -> 2
            }
            tip = base * ratio * 0.5f
        }
        return OrderResult(base, tip, stars, total - remaining)
    }

    private fun dist(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x1 - x2
        val dz = z1 - z2
        return sqrt(dx * dx + dz * dz)
    }
}
