package com.example.simtoggle

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            setPadding(48, 96, 48, 48)
            textSize = 16f
            text = "Swipe down twice, tap the pencil/edit icon in Quick Settings, " +
                "and drag the \"SIM Toggle\" tile into your active tiles."
        })
    }
}
