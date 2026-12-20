package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.data.configureAppCheck
import com.example.data.isFirebaseConfigured
import com.example.ui.LumaApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.LumaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LumaTheme {
                val firebaseReady = remember { isFirebaseConfigured(this) }
                var currentUser by remember {
                    mutableStateOf<FirebaseUser?>(if (firebaseReady) Firebase.auth.currentUser else null)
                }
                var demoMode by rememberSaveable { mutableStateOf(false) }

                DisposableEffect(firebaseReady) {
                    if (!firebaseReady) return@DisposableEffect onDispose {}
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose { Firebase.auth.removeAuthStateListener(listener) }
                }

                val user = currentUser
                when {
                    firebaseReady && user != null -> {
                        key(user.uid) {
                            LumaApp(
                                currentUserId = user.uid,
                                isDemoMode = false,
                                onSignedOut = { currentUser = null }
                            )
                        }
                    }
                    demoMode -> {
                        key("demo_user") {
                            LumaApp(
                                currentUserId = "demo_user",
                                isDemoMode = true,
                                onSignedOut = { demoMode = false }
                            )
                        }
                    }
                    else -> {
                        AuthScreen(
                            isFirebaseReady = firebaseReady,
                            onAuthSuccess = {
                                if (firebaseReady) {
                                    currentUser = Firebase.auth.currentUser
                                }
                            },
                            onEnterDemoMode = { demoMode = true }
                        )
                    }
                }
            }
        }
    }
}
