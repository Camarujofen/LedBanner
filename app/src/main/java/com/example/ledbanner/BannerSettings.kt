package com.example.ledbanner

import android.content.Context
import android.graphics.Color

/** All user-adjustable banner options, stored in SharedPreferences. */
data class BannerSettings(
    val text: String = "HELLO WORLD",
    val textColor: Int = Color.RED,
    val backgroundColor: Int = Color.BLACK,
    val rainbow: Boolean = false,
    val speed: Int = 5,
    val textSizePercent: Int = 80,
    val ledMode: Boolean = true,
    val ledRows: Int = 24,
    val scrollLeft: Boolean = true,
    val blink: Boolean = false,
) {
    fun save(context: Context) {
        prefs(context).edit()
            .putString(K_TEXT, text)
            .putInt(K_TEXT_COLOR, textColor)
            .putInt(K_BG_COLOR, backgroundColor)
            .putBoolean(K_RAINBOW, rainbow)
            .putInt(K_SPEED, speed)
            .putInt(K_SIZE, textSizePercent)
            .putBoolean(K_LED, ledMode)
            .putInt(K_ROWS, ledRows)
            .putBoolean(K_LEFT, scrollLeft)
            .putBoolean(K_BLINK, blink)
            .apply()
    }

    companion object {
        const val MAX_SPEED = 20
        const val MIN_ROWS = 8
        const val MAX_ROWS = 48

        private const val K_TEXT = "text"
        private const val K_TEXT_COLOR = "textColor"
        private const val K_BG_COLOR = "bgColor"
        private const val K_RAINBOW = "rainbow"
        private const val K_SPEED = "speed"
        private const val K_SIZE = "size"
        private const val K_LED = "led"
        private const val K_ROWS = "rows"
        private const val K_LEFT = "left"
        private const val K_BLINK = "blink"

        private fun prefs(context: Context) =
            context.getSharedPreferences("banner", Context.MODE_PRIVATE)

        fun load(context: Context): BannerSettings {
            val p = prefs(context)
            val d = BannerSettings()
            return BannerSettings(
                text = p.getString(K_TEXT, d.text) ?: d.text,
                textColor = p.getInt(K_TEXT_COLOR, d.textColor),
                backgroundColor = p.getInt(K_BG_COLOR, d.backgroundColor),
                rainbow = p.getBoolean(K_RAINBOW, d.rainbow),
                speed = p.getInt(K_SPEED, d.speed),
                textSizePercent = p.getInt(K_SIZE, d.textSizePercent),
                ledMode = p.getBoolean(K_LED, d.ledMode),
                ledRows = p.getInt(K_ROWS, d.ledRows),
                scrollLeft = p.getBoolean(K_LEFT, d.scrollLeft),
                blink = p.getBoolean(K_BLINK, d.blink),
            )
        }
    }
}
