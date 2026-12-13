package com.mirac.zikirmatik

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mirac.zikirmatik.data.SharedPrefsZikirRepository
import com.mirac.zikirmatik.ui.ZikirScreen
import com.mirac.zikirmatik.ui.ZikirViewModel
import com.mirac.zikirmatik.ui.theme.ZikirmatikTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = SharedPrefsZikirRepository(applicationContext)
        val factory = ZikirViewModel.Factory(repository)

        setContent {
            val vm: ZikirViewModel = viewModel(factory = factory)
            val state by vm.state.collectAsState()

            LaunchedEffect(state.darkMode) {
                if (state.darkMode) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            ZikirmatikTheme(darkTheme = state.darkMode) {
                ZikirScreen(viewModel = vm)
            }
        }
    }
}
