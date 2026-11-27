package com.example.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.util.LocaleHelper.findFragmentActivity
import com.example.data.datastore.AppSettings
import com.example.ui.theme.LocalGymColors

@Composable
fun PinLockScreen(
    settings: AppSettings,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf(false) }

    val canBiometric = remember(settings.security.biometricEnabled) {
        if (!settings.security.biometricEnabled) false
        else {
            val mgr = BiometricManager.from(context)
            mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    val appName = stringResource(R.string.app_name)

    fun triggerBiometric() {
        val activity = context.findFragmentActivity() ?: return
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onBiometricSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(settings.profile.name.ifBlank { appName })
            .setSubtitle(appName)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(canBiometric) {
        if (canBiometric) triggerBiometric()
    }

    Scaffold(containerColor = gymColors.screenBackground) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(gymColors.accentPill),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = gymColors.accent)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = settings.profile.name.ifBlank { appName },
                style = MaterialTheme.typography.headlineMedium,
                color = gymColors.navyHeading
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.lock_enter_pin),
                style = MaterialTheme.typography.bodyMedium,
                color = gymColors.secondaryText
            )
            Spacer(modifier = Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) gymColors.accent else gymColors.cardBackground)
                            .border(1.5.dp, if (errorMsg) gymColors.error else gymColors.accent, CircleShape)
                    )
                }
            }

            if (errorMsg) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Incorrect PIN", color = gymColors.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(28.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL")
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { key ->
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        errorMsg = false
                                        when (key) {
                                            "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            "BIO" -> if (canBiometric) triggerBiometric()
                                            else -> {
                                                if (entered.length < 4) {
                                                    val next = entered + key
                                                    entered = next
                                                    if (next.length == 4) {
                                                        val ok = onVerifyPin(next)
                                                        if (!ok) {
                                                            errorMsg = true
                                                            entered = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                shape = CircleShape,
                                color = gymColors.cardBackground
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete")
                                        "BIO" -> if (canBiometric) {
                                            Icon(Icons.Filled.Fingerprint, contentDescription = stringResource(R.string.lock_use_biometric), tint = gymColors.accent)
                                        }
                                        else -> Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = gymColors.navyHeading
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (canBiometric) {
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = { triggerBiometric() }) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.lock_use_biometric))
                }
            }
        }
    }
}
