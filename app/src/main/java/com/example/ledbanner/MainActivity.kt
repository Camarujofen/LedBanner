package com.example.ledbanner

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var settings: BannerSettings

    private lateinit var preview: LedBannerView
    private lateinit var speedLabel: TextView
    private lateinit var speedSeek: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var sizeSeek: SeekBar
    private lateinit var rowsLabel: TextView
    private lateinit var rowsSeek: SeekBar
    private lateinit var textColors: LinearLayout
    private lateinit var bgColors: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = BannerSettings.load(this)

        preview = findViewById(R.id.preview)
        speedLabel = findViewById(R.id.speedLabel)
        speedSeek = findViewById(R.id.speedSeek)
        sizeLabel = findViewById(R.id.sizeLabel)
        sizeSeek = findViewById(R.id.sizeSeek)
        rowsLabel = findViewById(R.id.rowsLabel)
        rowsSeek = findViewById(R.id.rowsSeek)
        textColors = findViewById(R.id.textColors)
        bgColors = findViewById(R.id.bgColors)

        // Text
        val input = findViewById<EditText>(R.id.textInput)
        input.setText(settings.text)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                // Newlines don't make sense on a one-line banner.
                update(settings.copy(text = s.toString().replace('\n', ' ')))
            }
        })

        // Speed: slider plus fine-tune buttons
        speedSeek.max = BannerSettings.MAX_SPEED
        speedSeek.progress = settings.speed
        speedSeek.setOnSeekBarChangeListener(seekListener { update(settings.copy(speed = it)) })
        findViewById<Button>(R.id.speedDown).setOnClickListener {
            speedSeek.progress = (settings.speed - 1).coerceAtLeast(0)
        }
        findViewById<Button>(R.id.speedUp).setOnClickListener {
            speedSeek.progress = (settings.speed + 1).coerceAtMost(BannerSettings.MAX_SPEED)
        }

        // Text size: 20%..100%
        sizeSeek.max = 80
        sizeSeek.progress = settings.textSizePercent - 20
        sizeSeek.setOnSeekBarChangeListener(seekListener { update(settings.copy(textSizePercent = it + 20)) })

        // LED resolution
        rowsSeek.max = BannerSettings.MAX_ROWS - BannerSettings.MIN_ROWS
        rowsSeek.progress = settings.ledRows - BannerSettings.MIN_ROWS
        rowsSeek.setOnSeekBarChangeListener(seekListener {
            update(settings.copy(ledRows = it + BannerSettings.MIN_ROWS))
        })

        // Direction
        val dirGroup = findViewById<RadioGroup>(R.id.directionGroup)
        dirGroup.check(if (settings.scrollLeft) R.id.dirLeft else R.id.dirRight)
        dirGroup.setOnCheckedChangeListener { _, id -> update(settings.copy(scrollLeft = id == R.id.dirLeft)) }

        // Switches
        findViewById<Switch>(R.id.ledSwitch).apply {
            isChecked = settings.ledMode
            setOnCheckedChangeListener { _, on -> update(settings.copy(ledMode = on)) }
        }
        findViewById<Switch>(R.id.blinkSwitch).apply {
            isChecked = settings.blink
            setOnCheckedChangeListener { _, on -> update(settings.copy(blink = on)) }
        }

        findViewById<Button>(R.id.startButton).setOnClickListener {
            settings.save(this)
            startActivity(Intent(this, BannerActivity::class.java))
        }

        refresh()
    }

    override fun onResume() {
        super.onResume()
        // The banner screen can change speed and direction; pick those up.
        val saved = BannerSettings.load(this)
        if (saved.speed != settings.speed) speedSeek.progress = saved.speed
        if (saved.scrollLeft != settings.scrollLeft) {
            findViewById<RadioGroup>(R.id.directionGroup)
                .check(if (saved.scrollLeft) R.id.dirLeft else R.id.dirRight)
        }
    }

    override fun onPause() {
        super.onPause()
        settings.save(this)
    }

    private fun update(newSettings: BannerSettings) {
        settings = newSettings
        refresh()
    }

    private fun refresh() {
        preview.apply(settings)
        speedLabel.text = speedText(settings.speed)
        sizeLabel.text = getString(R.string.size_label, settings.textSizePercent)
        rowsLabel.text = getString(R.string.rows_label, settings.ledRows)
        rowsLabel.visibility = if (settings.ledMode) View.VISIBLE else View.GONE
        rowsSeek.visibility = rowsLabel.visibility
        buildSwatches()
    }

    private fun speedText(speed: Int) =
        if (speed == 0) getString(R.string.speed_stopped) else getString(R.string.speed_label, speed)

    // ---- Colour swatches -----------------------------------------------------

    private fun buildSwatches() {
        textColors.removeAllViews()
        TEXT_COLORS.forEach { color ->
            textColors.addView(swatch(color, !settings.rainbow && settings.textColor == color) {
                update(settings.copy(textColor = color, rainbow = false))
            })
        }
        textColors.addView(rainbowSwatch(settings.rainbow) { update(settings.copy(rainbow = true)) })

        bgColors.removeAllViews()
        BG_COLORS.forEach { color ->
            bgColors.addView(swatch(color, settings.backgroundColor == color) {
                update(settings.copy(backgroundColor = color))
            })
        }
    }

    private fun swatch(color: Int, selected: Boolean, onClick: () -> Unit): View =
        makeSwatch(GradientDrawable().apply { setColor(color) }, selected, onClick)

    private fun rainbowSwatch(selected: Boolean, onClick: () -> Unit): View =
        makeSwatch(
            GradientDrawable().apply {
                gradientType = GradientDrawable.SWEEP_GRADIENT
                colors = intArrayOf(
                    Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                    Color.BLUE, Color.MAGENTA, Color.RED,
                )
            },
            selected, onClick,
        ).apply { contentDescription = getString(R.string.rainbow) }

    private fun makeSwatch(bg: GradientDrawable, selected: Boolean, onClick: () -> Unit): View {
        val d = resources.displayMetrics.density
        val size = (44 * d).toInt()
        bg.shape = GradientDrawable.OVAL
        bg.setStroke(
            ((if (selected) 4 else 1) * d).toInt(),
            if (selected) Color.WHITE else Color.DKGRAY,
        )
        return View(this).apply {
            background = bg
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = (10 * d).toInt()
                topMargin = (4 * d).toInt()
                bottomMargin = (4 * d).toInt()
            }
            setOnClickListener { onClick() }
        }
    }

    companion object {
        private val TEXT_COLORS = intArrayOf(
            0xFFFF1A1A.toInt(), // red
            0xFFFF8C00.toInt(), // orange
            0xFFFFE100.toInt(), // yellow
            0xFF22FF22.toInt(), // green
            0xFF00E5FF.toInt(), // cyan
            0xFF2979FF.toInt(), // blue
            0xFFE040FB.toInt(), // purple
            0xFFFF4FA3.toInt(), // pink
            Color.WHITE,
        )
        private val BG_COLORS = intArrayOf(
            Color.BLACK,
            0xFF1A1A1A.toInt(),
            0xFF0D1B4D.toInt(), // navy
            0xFF3B0000.toInt(), // dark red
            0xFF003300.toInt(), // dark green
            0xFF2A0040.toInt(), // dark purple
            Color.WHITE,
        )

        fun seekListener(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) = onChange(progress)
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
    }
}
