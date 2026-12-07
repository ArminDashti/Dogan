package com.dogan

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dogan.ui.AppViewModel
import com.dogan.ui.DoganApp
import com.dogan.ui.theme.DoganTheme

/** Single activity hosting the Compose app. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        superviseEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DoganTheme {
                DoganApp(viewModel<AppViewModel>())
            }
        }
    }

    private fun superviseEdgeToEdge() {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
    }
}
