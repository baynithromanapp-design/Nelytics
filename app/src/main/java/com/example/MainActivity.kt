package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.NelyticsApp
import com.example.ui.theme.NelyticsTheme
import com.example.ui.viewmodel.NelyticsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val appContainer = (application as NelyticsApplication).container
        setContent {
            NelyticsTheme {
                val vm: NelyticsViewModel = viewModel(
                    factory = NelyticsViewModel.Factory(
                        repository = appContainer.repository,
                        settingsStore = appContainer.settingsStore,
                        appContext = appContainer.appContext,
                        notificationDao = appContainer.notificationDao,
                    ),
                )
                NelyticsApp(viewModel = vm)
            }
        }
    }
}
