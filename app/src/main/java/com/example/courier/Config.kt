package com.example.courier

object Config {
    // Мир
    const val WORLD_SIZE = 200f
    const val ROAD_HALF_WIDTH = 6f
    const val SIDEWALK_WIDTH = 3f
    const val BUILDING_MIN_HEIGHT = 8f
    const val BUILDING_MAX_HEIGHT = 24f
    const val BUILDING_SIZE = 10f
    const val BLOCK_SIZE = 30f

    // Игрок
    const val PLAYER_EYE_HEIGHT = 1.7f
    const val PLAYER_WALK_SPEED = 4.0f
    const val PLAYER_RUN_SPEED = 6.5f
    const val SCOOTER_SPEED = 12.0f
    const val SCOOTER_TURN_SPEED = 1.8f
    const val PLAYER_RADIUS = 0.4f

    // Камера
    const val CAMERA_FOV = 70f
    const val CAMERA_NEAR = 0.1f
    const val CAMERA_FAR = 180f

    // Игровое время
    const val DAY_DURATION_SEC = 300f
    const val GAME_START_TIME = 8f
    const val FOG_DENSITY = 0.012f

    // Заказы
    const val ORDER_PREP_TIME = 30f
    const val ORDER_DELIVERY_TIME = 180f
    const val INTERACT_DISTANCE = 4.0f
    const val BASE_ORDER_REWARD = 80f
    const val TIP_PER_SECOND = 0.5f
    const val MAX_ORDERS = 3

    // Дождь
    const val RAIN_COUNT = 250
    const val RAIN_AREA = 60f
    const val RAIN_HEIGHT = 30f
    const val RAIN_SPEED = 35f

    // Сохранение
    const val PREFS_NAME = "courier_prefs"
    const val KEY_MONEY = "money"
    const val KEY_RATING = "rating"
    const val KEY_ORDERS_DONE = "orders_done"

    // UI
    const val JOYSTICK_RADIUS = 140f
    const val JOYSTICK_DEADZONE = 0.15f

    // Движение мира
    const val CAR_SPEED = 8f
    const val PED_SPEED = 1.4f
}
