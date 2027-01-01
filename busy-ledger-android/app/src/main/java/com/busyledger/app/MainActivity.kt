package com.busyledger.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.busyledger.app.core.security.PinBiometricManager
import com.busyledger.app.ui.auth.LoginAndLockScreen
import com.busyledger.app.ui.navigation.AppNavGraph
import com.busyledger.app.ui.theme.BusyLedgerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var pinBiometricManager: PinBiometricManager

    private var isUnlocked by mutableStateOf(false)
    private var isLoggedIn by mutableStateOf(true) // Set false on fresh install

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        isUnlocked = !pinBiometricManager.isPinConfigured()

        setContent {
            BusyLedgerTheme {
                if (!isLoggedIn || !isUnlocked) {
                    LoginAndLockScreen(
                        isLoggedIn = isLoggedIn,
                        pinConfigured = pinBiometricManager.isPinConfigured(),
                        biometricAvailable = pinBiometricManager.canAuthenticateWithBiometrics() &&
                            pinBiometricManager.isBiometricEnabled(),
                        onLoginSuccess = { isLoggedIn = true },
                        onPinSubmitted = { pin ->
                            if (pinBiometricManager.verifyPin(pin)) {
                                isUnlocked = true
                                true
                            } else false
                        },
                        onTriggerBiometric = { onSuccess, onError ->
                            pinBiometricManager.launchBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = {
                                    isUnlocked = true
                                    onSuccess()
                                },
                                onError = onError
                            )
                        },
                        onSetupPin = { newPin ->
                            pinBiometricManager.setPin(newPin)
                            isUnlocked = true
                        }
                    )
                } else {
                    AppNavGraph()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (pinBiometricManager.isPinConfigured()) {
            isUnlocked = false
        }
    }
}
