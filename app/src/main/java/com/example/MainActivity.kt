package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MainShell
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.HxkipafloxTheme
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.HxkViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openTabExtra = intent?.getStringExtra("open_tab")

        setContent {
            HxkipafloxTheme {
                val vm: HxkViewModel = viewModel()
                val authState by vm.authState.collectAsStateWithLifecycle()
                val loginState by vm.loginState.collectAsStateWithLifecycle()
                val settings by vm.settingsState.collectAsStateWithLifecycle()
                val toastMsg by vm.statusToast.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(toastMsg) {
                    val msg = toastMsg
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearToast()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Crossfade(targetState = authState, label = "auth_root") { state ->
                        when (state) {
                            AuthUiState.Splash -> SplashScreen()
                            AuthUiState.LoginRequired -> LoginScreen(
                                state = loginState,
                                deviceBindingEnabled = settings.deviceBindingEnabled,
                                onCodeChanged = { vm.onCodeInputChanged(it) },
                                onSubmit = { vm.submitLogin() }
                            )
                            is AuthUiState.Authenticated -> MainShell(
                                session = state.session,
                                viewModel = vm,
                                initialTabExtra = openTabExtra
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                    )
                }
            }
        }
    }
}
