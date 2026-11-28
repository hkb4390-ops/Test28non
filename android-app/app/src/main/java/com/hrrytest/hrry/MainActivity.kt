package com.hrrytest.hrry

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val googleSignInClient = GoogleSignIn.getClient(this, gso)

        setContent {
            val state by viewModel.ui.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }

            val googleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    val idToken = account?.idToken
                    if (!idToken.isNullOrBlank()) {
                        viewModel.signInGoogleToken(idToken)
                    } else {
                        viewModel.setAuthError("Google ID Token प्राप्त नहीं हो सका।")
                    }
                } catch (e: ApiException) {
                    viewModel.setAuthError("Google Sign-In असफल (${e.statusCode}): SHA-1 Firebase में जोड़ें।")
                }
            }

            LaunchedEffect(state.toastMessage) {
                val msg = state.toastMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearToast()
                }
            }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF6366F1),
                    secondary = Color(0xFF06B6D4),
                    background = Color(0xFF07090E),
                    surface = Color(0xFF121826),
                    onBackground = Color(0xFFF8FAFC),
                    onSurface = Color(0xFFF8FAFC)
                )
            ) {
                Scaffold(
                    containerColor = Color(0xFF07090E),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF07090E))
                            .padding(innerPadding)
                    ) {
                        when (state.screen) {
                            AppScreen.AUTH -> AuthScreen(
                                loading = state.authLoading,
                                errorMsg = state.authError,
                                onEmailSignIn = viewModel::signInEmail,
                                onEmailSignUp = viewModel::signUpEmail,
                                onGoogleSignIn = { googleLauncher.launch(googleSignInClient.signInIntent) }
                            )
                            AppScreen.HOME -> HomeScreen(state, viewModel)
                            AppScreen.SUBJECTS -> SubjectsScreen(state, viewModel)
                            AppScreen.CHAPTERS -> ChaptersScreen(state, viewModel)
                            AppScreen.TESTS -> TestsScreen(state, viewModel)
                            AppScreen.QUIZ -> QuizScreen(state, viewModel)
                            AppScreen.RESULT -> ResultScreen(state, viewModel)
                            AppScreen.HISTORY -> HistoryScreen(state, viewModel)
                            AppScreen.HISTORY_DETAIL -> HistoryDetailScreen(state, viewModel)
                            AppScreen.ADMIN_SUBJECTS,
                            AppScreen.ADMIN_CHAPTERS,
                            AppScreen.ADMIN_TESTS,
                            AppScreen.ADMIN_QUESTIONS -> AdminRouterScreen(state, viewModel)
                        }
                    }
                }
            }
        }
    }
}
