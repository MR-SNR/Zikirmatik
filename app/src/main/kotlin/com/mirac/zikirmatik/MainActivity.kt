package com.mirac.zikirmatik

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mirac.zikirmatik.data.ZikirStateManager
import com.mirac.zikirmatik.overlay.FloatingSidebarService
import com.mirac.zikirmatik.ui.ZikirScreen
import com.mirac.zikirmatik.ui.ZikirViewModel
import com.mirac.zikirmatik.ui.theme.ZikirmatikTheme

class MainActivity : ComponentActivity() {

    private lateinit var stateManager: ZikirStateManager

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(this)) {
            startSidebarService()
            Toast.makeText(
                this,
                "Yan sayaç açıldı — diğer uygulamalarda kullanabilirsiniz",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                "Yan sayaç için 'Diğer uygulamaların üzerinde göster' izni gereklidir.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        stateManager = ZikirStateManager.getInstance(applicationContext)
        val factory = ZikirViewModel.Factory(stateManager)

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
                ZikirScreen(
                    viewModel = vm,
                    onToggleSidebar = { toggleFloatingSidebar() }
                )
            }
        }
    }

    private fun toggleFloatingSidebar() {
        if (stateManager.isSidebarRunning.value) {
            stopService(Intent(this, FloatingSidebarService::class.java))
            Toast.makeText(this, "Yan sayaç kapatıldı", Toast.LENGTH_SHORT).show()
        } else if (Settings.canDrawOverlays(this)) {
            startSidebarService()
            Toast.makeText(this, "Yan sayaç açıldı", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "Yan sayaç için üstte gösterme iznini açın",
                Toast.LENGTH_SHORT
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                "package:$packageName".toUri()
            )
            overlayPermissionLauncher.launch(intent)
        }
    }

    private fun startSidebarService() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, FloatingSidebarService::class.java)
        )
    }
}
