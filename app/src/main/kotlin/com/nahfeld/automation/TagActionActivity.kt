package com.nahfeld.automation

import android.app.Activity
import android.os.Bundle

/** Target of automation tags. It has no window, and runs no actions yet. */
class TagActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
