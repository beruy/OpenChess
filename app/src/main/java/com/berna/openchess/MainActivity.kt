package com.berna.openchess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.berna.openchess.ui.AppRoot
import com.berna.openchess.ui.theme.OpenChessTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OpenChessApp
        setContent {
            val settings by app.settings.state.collectAsState()
            OpenChessTheme(settings) {
                AppRoot(app)
            }
        }
    }
}
