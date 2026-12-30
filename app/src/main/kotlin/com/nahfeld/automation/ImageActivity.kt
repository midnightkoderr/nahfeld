package com.nahfeld.automation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import com.nahfeld.R

/** Shows a code or a card at full brightness, for a scanner. A tap closes it. */
class ImageActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val image = ImageStore(this).load(intent.getStringExtra(EXTRA_IMAGE).orEmpty())
        if (image == null) {
            Toast.makeText(this, R.string.image_missing, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        val view = ImageView(this).apply {
            setImageBitmap(image)
            scaleType = ImageView.ScaleType.FIT_CENTER
            // Codes with a transparent background need white behind them.
            setBackgroundColor(Color.WHITE)
            contentDescription = getString(R.string.image_close)
            setOnClickListener { finish() }
        }
        setContentView(view)
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    }

    companion object {
        private const val EXTRA_IMAGE = "image"

        fun intent(context: Context, image: String): Intent =
            Intent(context, ImageActivity::class.java).putExtra(EXTRA_IMAGE, image)
    }
}
