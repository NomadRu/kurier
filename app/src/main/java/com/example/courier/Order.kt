package com.example.courier

enum class OrderState {
    AVAILABLE,
    ACCEPTED,
    PICKED_UP,
    DELIVERED
}

/**
 * Заказ курьера. Все координаты — в мировых единицах (X,Z; Y определяется высотой земли).
 */
data class Order(
    val id: Int,
    val restaurantName: String,
    val customerName: String,
    val rx: Float, val rz: Float,
    val cx: Float, val cz: Float,
    val reward: Float
) {
    fun restaurantPos(): FloatArray = floatArrayOf(rx, 0f, rz)
    fun customerPos(): FloatArray = floatArrayOf(cx, 0f, cz)
}

data class OrderResult(
    val baseReward: Float,
    val tip: Float,
    val stars: Int,
    val timeSec: Float
)
