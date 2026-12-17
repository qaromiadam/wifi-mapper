package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.Screen
import com.example.ui.WifiViewModel
import com.example.ui.components.TiledWifiBackground
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MappingScreen
import com.example.ui.screens.SessionDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.LocalWifiColors
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: WifiViewModel by viewModels()
    private var hasRequiredPermissions by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequiredPermissions = checkPermissionsGranted()
        if (hasRequiredPermissions) {
            viewModel.mappingEngine.pollLiveWifiStatus()
        }
    }

    private fun requiredRuntimePermissions(): Array<String> {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            list.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        return list.toTypedArray()
    }

    private fun checkPermissionsGranted(): Boolean {
        return requiredRuntimePermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestMissingPermissions() {
        val missing = requiredRuntimePermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            hasRequiredPermissions = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hasRequiredPermissions = checkPermissionsGranted()
        if (!hasRequiredPermissions) {
            requestMissingPermissions()
        }

        setContent {
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()
            val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
            val isInitialRouteReady by viewModel.isInitialRouteReady.collectAsStateWithLifecycle()
            val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

            // Dynamically keep system status & nav bar icons visible in BOTH Dark and Light mode
            SideEffect {
                val style = if (settings.darkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            MyApplicationTheme(
                darkTheme = settings.darkTheme,
                accentKey = settings.accentColor,
                languageCode = settings.language
            ) {
                val colors = LocalWifiColors.current
                val animMs = if (colors.animationsEnabled) 240 else 0

                TiledWifiBackground {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isInitialRouteReady) {
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = {
                                    (fadeIn(tween(animMs)) + slideInVertically(tween(animMs)) { it / 28 })
                                        .togetherWith(fadeOut(tween(animMs)))
                                },
                                label = "screenTransition"
                            ) { screen ->
                                when (screen) {
                                    is Screen.Welcome -> WelcomeScreen(
                                        viewModel = viewModel,
                                        isPreview = screen.isPreview
                                    )
                                    is Screen.Home -> HomeScreen(
                                        viewModel = viewModel,
                                        hasPermissions = hasRequiredPermissions,
                                        onRequestPermissions = { requestMissingPermissions() }
                                    )
                                    is Screen.Mapping -> MappingScreen(viewModel = viewModel)
                                    is Screen.History -> HistoryScreen(viewModel = viewModel)
                                    is Screen.SessionDetail -> SessionDetailScreen(
                                        sessionId = screen.sessionId,
                                        viewModel = viewModel
                                    )
                                    is Screen.Settings -> SettingsScreen(viewModel = viewModel)
                                }
                            }
                        }

                        // Custom animated Compose toast banner (no built-in system Toast)
                        AnimatedVisibility(
                            visible = toastMessage != null,
                            enter = fadeIn(tween(animMs)) + slideInVertically(tween(animMs)) { it },
                            exit = fadeOut(tween(animMs)) + slideOutVertically(tween(animMs)) { it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 20.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.accentStart.copy(alpha = 0.6f)),
                                shadowElevation = 8.dp
                            ) {
                                Text(
                                    text = toastMessage ?: "",
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasRequiredPermissions = checkPermissionsGranted()
        viewModel.mappingEngine.pollLiveWifiStatus()
    }

    override fun onStop() {
        super.onStop()
        viewModel.savePartialRunIfActive()
    }
}
