package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.cloud.attemptAutoSignIn
import com.example.ui.AppRouteState
import com.example.ui.MainAppScaffold
import com.example.ui.MainAppViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.publicsite.PublicSiteScreen
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.auth.AuthViewModel
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.OnboardingViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ShambaGreen800

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShambaHubApp(mainViewModel)
                }
            }
        }
    }
}

@Composable
fun ShambaHubApp(viewModel: MainAppViewModel) {
    val routeState by viewModel.routeState.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (viewModel.routeState.value is AppRouteState.Unauthenticated) {
            val credentialManager = runCatching { CredentialManager.create(context) }.getOrNull()
            if (credentialManager != null) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { fbUser -> viewModel.onGoogleCloudConnectedInSession(fbUser) },
                    onUnauthenticated = {},
                    scope = scope
                )
            }
        }
    }

    val authViewModel = remember {
        AuthViewModel(viewModel.authRepository)
    }

    val onboardingViewModel = remember {
        OnboardingViewModel(viewModel.farmRepository, viewModel.authRepository, viewModel.poultryRepository)
    }

    Crossfade(
        targetState = routeState,
        label = "app_root_navigation"
    ) { route ->
        when (route) {
            is AppRouteState.Unauthenticated -> {
                // Visitors see the public site first and hand over to the existing AuthScreen. Signed-in users never reach
                // this branch: the route state sends them straight to onboarding or their dashboard.
                var showAuth by rememberSaveable { mutableStateOf(false) }
                if (showAuth) {
                    BackHandler { showAuth = false }
                    AuthScreen(
                        viewModel = authViewModel,
                        onAuthSuccess = { /* StateFlow triggers navigation automatically */ }
                    )
                } else {
                    PublicSiteScreen(
                        onSignIn = { authViewModel.setLoginMode(true); showAuth = true },
                        onCreateAccount = { authViewModel.setLoginMode(false); showAuth = true }
                    )
                }
            }
            is AppRouteState.LoadingFarms -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ShambaGreen800)
                }
            }
            is AppRouteState.Onboarding -> {
                OnboardingScreen(
                    viewModel = onboardingViewModel,
                    currentUser = route.user,
                    canCancel = route.canCancel,
                    onCancel = { viewModel.cancelCreateNewFarm() },
                    onOnboardingFinished = { createdFarm ->
                        viewModel.finishOnboarding(createdFarm)
                    }
                )
            }
            is AppRouteState.Main -> {
                key("${route.user.id}_${firebaseUser?.uid ?: "offline"}") {
                    MainAppScaffold(
                        viewModel = viewModel,
                        onAddNewFarm = { viewModel.startCreateNewFarm() }
                    )
                }
            }
        }
    }
}
