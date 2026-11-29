package com.gray.meteocheck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import com.gray.meteocheck.ui.MeteoCheckScreen
import com.gray.meteocheck.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[WeatherViewModel::class.java]
        setContent {
            MeteoCheckTheme {
                MeteoCheckScreen(viewModel)
            }
        }
    }
}
