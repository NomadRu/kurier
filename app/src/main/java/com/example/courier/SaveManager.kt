package com.example.courier

import android.content.Context

class SaveManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(Config.PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMoney(): Float = prefs.getFloat(Config.KEY_MONEY, 0f)
    fun saveMoney(v: Float) {
        prefs.edit().putFloat(Config.KEY_MONEY, v).apply()
    }

    fun loadRating(): Float = prefs.getFloat(Config.KEY_RATING, 5f)
    fun saveRating(v: Float) {
        prefs.edit().putFloat(Config.KEY_RATING, v).apply()
    }

    fun loadOrdersDone(): Int = prefs.getInt(Config.KEY_ORDERS_DONE, 0)
    fun saveOrdersDone(v: Int) {
        prefs.edit().putInt(Config.KEY_ORDERS_DONE, v).apply()
    }

    fun saveAll(money: Float, rating: Float, ordersDone: Int) {
        prefs.edit()
            .putFloat(Config.KEY_MONEY, money)
            .putFloat(Config.KEY_RATING, rating)
            .putInt(Config.KEY_ORDERS_DONE, ordersDone)
            .apply()
    }
}
