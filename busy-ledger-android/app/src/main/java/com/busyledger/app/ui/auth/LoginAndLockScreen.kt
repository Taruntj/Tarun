package com.busyledger.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun LoginAndLockScreen(
    isLoggedIn: Boolean,
    pinConfigured: Boolean,
    biometricAvailable: Boolean,
    onLoginSuccess: () -> Unit,
    onPinSubmitted: (String) -> Boolean,
    onTriggerBiometric: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSetupPin: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (!isLoggedIn) {
            LoginForm(onLoginSuccess = onLoginSuccess)
        } else {
            PinBiometricGate(
                isSetupMode = !pinConfigured,
                biometricAvailable = biometricAvailable,
                onPinComplete = { pin ->
                    if (!pinConfigured) {
                        onSetupPin(pin)
                        true
                    } else {
                        onPinSubmitted(pin)
                    }
                },
                onBiometricClick = { onErr ->
                    onTriggerBiometric({}, onErr)
                }
            )
        }
    }
}

@Composable
private fun LoginForm(onLoginSuccess: () -> Unit) {
    var identifier by remember { mutableStateOf("") }
    var passwordOrOtp by remember { mutableStateOf("") }
    var useOtpMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("BusyLedger GST", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Offline-First Accounting & GST Billing",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !useOtpMode,
                onClick = { useOtpMode = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) { Text("Password") }
            SegmentedButton(
                selected = useOtpMode,
                onClick = { useOtpMode = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) { Text("Mobile OTP") }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = identifier,
            onValueChange = { identifier = it },
            label = { Text("Mobile Number or Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = passwordOrOtp,
            onValueChange = { passwordOrOtp = it },
            label = { Text(if (useOtpMode) "6-Digit OTP" else "Password") },
            visualTransformation = if (useOtpMode) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onLoginSuccess,
            enabled = identifier.isNotBlank() && passwordOrOtp.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(if (useOtpMode) "Verify OTP & Continue" else "Sign In")
        }
    }
}

@Composable
private fun PinBiometricGate(
    isSetupMode: Boolean,
    biometricAvailable: Boolean,
    onPinComplete: (String) -> Boolean,
    onBiometricClick: ((String) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable && !isSetupMode) {
            onBiometricClick { errorMsg = it }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isSetupMode) "Set 4-Digit App Lock PIN" else "Enter App Lock PIN",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Protects your accounting ledgers & GST data",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { index ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(
                            if (index < pin.length) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                )
            }
        }

        errorMsg?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(32.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("BIO", "0", "DEL")
        )
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                errorMsg = null
                                when (key) {
                                    "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                    "BIO" -> if (biometricAvailable) onBiometricClick { errorMsg = it }
                                    else -> {
                                        if (pin.length < 4) {
                                            pin += key
                                            if (pin.length == 4) {
                                                val ok = onPinComplete(pin)
                                                if (!ok) {
                                                    errorMsg = "Incorrect PIN. Try again."
                                                    pin = ""
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "DEL" -> Icon(Icons.Default.Backspace, contentDescription = "Delete")
                            "BIO" -> Icon(
                                Icons.Default.Fingerprint,
                                contentDescription = "Biometric",
                                tint = if (biometricAvailable) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                            else -> Text(key, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
