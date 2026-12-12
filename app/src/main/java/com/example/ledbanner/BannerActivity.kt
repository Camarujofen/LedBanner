package com.example.ledbanner

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Full-screen scrolling banner. Tap to show controls, including live speed. */
class BannerActivity : Activity() {

    private lateinit var settings: BannerSettings
    private lateinit var banner: LedBannerView
    private lateinit var controls: View
    private lateinit var speedSeek: SeekBar
    private lateinit var speedLabel: TextView
    private lateinit var pauseButton: Button

    private val hideControls = Runnable { controls.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_banner)

        settings = BannerSettings.load(this)
        banner = findViewById(R.id.banner)
        controls = findViewById(R.id.controls)
        speedSeek = findViewById(R.id.speedSeek)
        speedLabel = findViewById(R.id.speedLabel)
        pauseButton = findViewById(R.id.pauseButton)

        banner.apply(settings)
        banner.setOnClickListener { toggleControls() }

        speedSeek.max = BannerSettings.MAX_SPEED
        speedSeek.progress = settings.speed
        speedLabel.text = speedText(settings.speed)
        speedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                setSpeed(progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) { controls.removeCallbacks(hideControls) }
            override fun onStopTrackingTouch(sb: SeekBar?) { scheduleHide() }
        })
        findViewById<Button>(R.id.speedDown).setOnClickListener { changeSpeed(-1) }
        findViewById<Button>(R.id.speedUp).setOnClickListener { changeSpeed(+1) }

        pauseButton.setOnClickListener {
            banner.paused = !banner.paused
            pauseButton.text = if (banner.paused) "▶" else "⏸"
            scheduleHide()
        }
        findViewById<Button>(R.id.reverseButton).setOnClickListener {
            settings = settings.copy(scrollLeft = !settings.scrollLeft)
            banner.scrollLeft = settings.scrollLeft
            settings.save(this)
            scheduleHide()
        }
        findViewById<Button>(R.id.closeButton).setOnClickListener { finish() }

        if (savedInstanceState == null) {
            Toast.makeText(this, R.string.tap_hint, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    /** Volume keys nudge the speed, so it can be adjusted without looking. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> { changeSpeed(+1); showControls(); true }
        KeyEvent.KEYCODE_VOLUME_DOWN -> { changeSpeed(-1); showControls(); true }
        else -> super.onKeyDown(keyCode, event)
    }

    private fun changeSpeed(delta: Int) {
        speedSeek.progress = (settings.speed + delta).coerceIn(0, BannerSettings.MAX_SPEED)
        scheduleHide()
    }

    private fun setSpeed(speed: Int) {
        settings = settings.copy(speed = speed)
        banner.speed = speed
        speedLabel.text = speedText(speed)
        settings.save(this)
    }

    private fun speedText(speed: Int) =
        if (speed == 0) getString(R.string.speed_stopped) else getString(R.string.speed_label, speed)

    private fun toggleControls() {
        if (controls.visibility == View.VISIBLE) {
            controls.removeCallbacks(hideControls)
            controls.visibility = View.GONE
        } else {
            showControls()
        }
    }

    private fun showControls() {
        controls.visibility = View.VISIBLE
        scheduleHide()
    }

    private fun scheduleHide() {
        controls.removeCallbacks(hideControls)
        controls.postDelayed(hideControls, 4000)
    }

    @Suppress("DEPRECATION")
    private fun enterImmersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
        }
    }
}
