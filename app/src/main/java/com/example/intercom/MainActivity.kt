package com.example.intercom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.intercom.ui.AppNav
import com.example.intercom.ui.theme.Bg
import com.example.intercom.ui.theme.IntercomTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IntercomTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = Bg) { AppNav() }
            }
        }
    }
}
