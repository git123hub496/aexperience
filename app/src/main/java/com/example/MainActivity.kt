package com.example

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.overlay.AexperienceController
import com.example.ui.AexperienceScreen
import com.example.ui.theme.AexperienceTheme
import com.example.viewmodel.AexperienceViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AexperienceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            AexperienceTheme {
                AexperienceScreen(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AexperienceController.getInstance(this).setAppInForeground(true)
    }

    override fun onStop() {
        AexperienceController.getInstance(this).setAppInForeground(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val isUp = keyCode == KeyEvent.KEYCODE_VOLUME_UP
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        viewModel.onHardwareVolumeKeyDown(isUp)
                    }
                    return true
                }
                KeyEvent.ACTION_UP -> {
                    viewModel.onHardwareVolumeKeyUp(isUp)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
