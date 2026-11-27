package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.util.AppLanguage
import com.example.core.util.DateUtils
import com.example.core.util.ReceiptGenerator
import com.example.data.remote.AppUpdateNotice
import com.example.data.remote.LicenseStatus
import com.example.data.remote.SyncUiState
import com.example.ui.components.GymCard
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.BoxTokens
import com.example.ui.design.BusinessTypeTile
import com.example.ui.design.SectionCard
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.CloudUiState
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SignInScreen(
    isBusy: Boolean,
    errorMessage: String?,
    selectedBusinessType: BusinessType?,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectBusinessType: (BusinessType) -> Unit,
    onGoogleSignIn: () -> Unit,
    onDismissError: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val isHindi = currentLanguage == AppLanguage.HINDI

    Scaffold(containerColor = gymColors.screenBackground) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BoxIconHolder(
                        icon = Icons.Filled.Storefront,
                        contentDescription = stringResource(R.string.app_name),
                        iconSize = 24.dp
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = gymColors.navyHeading
                        )
                        Text(
                            text = stringResource(R.string.auth_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.secondaryText
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = currentLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.displayName) },
                        modifier = Modifier.testTag("signin_lang_${lang.code}")
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.auth_choose_business_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = gymColors.navyHeading
                )
                Text(
                    text = stringResource(R.string.auth_choose_business_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.secondaryText
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = BoxTokens.columnsForWidth(maxWidth)
                val rows = BusinessType.entries.chunked(columns)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(BoxTokens.GridGap)
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(BoxTokens.GridGap)
                        ) {
                            rowItems.forEach { type ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    BusinessTypeTile(
                                        icon = type.icon,
                                        title = if (isHindi) type.titleHi else type.titleEn,
                                        description = if (isHindi) type.descHi else type.descEn,
                                        selected = selectedBusinessType == type,
                                        onClick = { onSelectBusinessType(type) },
                                        modifier = Modifier.testTag("business_type_card_${type.key}")
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            GymCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onGoogleSignIn,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gymColors.accent,
                            contentColor = Color.White
                        )
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        } else {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = stringResource(R.string.auth_sign_in_google),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.auth_free_trial_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = gymColors.errorTint,
                    border = BorderStroke(1.dp, gymColors.error.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.error
                        )
                        TextButton(
                            onClick = onDismissError,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(stringResource(R.string.action_close))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CloudResolvingScreen(
    email: String,
    isBusy: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    val gymColors = LocalGymColors.current
    Scaffold(containerColor = gymColors.screenBackground) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (errorMessage == null) {
                CircularProgressIndicator(color = gymColors.accent)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.auth_checking_account),
                    style = MaterialTheme.typography.titleMedium,
                    color = gymColors.navyHeading
                )
                if (email.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = gymColors.warning,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = gymColors.bodyText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                GymPrimaryButton(
                    text = stringResource(R.string.auth_retry),
                    enabled = !isBusy,
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_retry_button")
                )
                Spacer(modifier = Modifier.height(10.dp))
                GymSecondaryButton(
                    text = stringResource(R.string.auth_sign_out),
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_sign_out_button")
                )
            }
        }
    }
}

@Composable
fun AccessRequestScreen(
    state: CloudUiState.Unauthorized,
    isBusy: Boolean,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onSelectBusinessType: (BusinessType) -> Unit = {},
    onCompleteSelfSignUp: ((BusinessType) -> Unit)? = null,
    onSubmitRequest: (name: String, gymName: String, phone: String, city: String, referralCode: String) -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val existing = state.existingRequest
    val businessType = remember(existing?.uid, existing?.businessType, state.selectedBusinessType) {
        BusinessType.fromKeyOrNull(existing?.businessType) ?: state.selectedBusinessType
    }

    var name by remember(existing?.uid) { mutableStateOf(existing?.name.orEmpty()) }
    var gymName by remember(existing?.uid) { mutableStateOf(existing?.gymName.orEmpty()) }
    var phone by remember(existing?.uid) { mutableStateOf(existing?.phone.orEmpty()) }
    var city by remember(existing?.uid) { mutableStateOf(existing?.city.orEmpty()) }
    var referralCode by remember(existing?.uid) { mutableStateOf(existing?.referralCode.orEmpty()) }

    val supportPhone = state.config?.supportWhatsApp.orEmpty()
    val notConfiguredMsg = stringResource(R.string.access_support_not_configured)
    val appName = stringResource(R.string.app_name)

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            GymTopBar(
                title = appName,
                actions = {
                    IconButton(onClick = onRefreshStatus, enabled = !isBusy) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.access_refresh_status))
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(R.string.auth_sign_out))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GymCard {
                Text(
                    text = stringResource(R.string.access_not_activated_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = gymColors.navyHeading
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.access_not_activated_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = gymColors.secondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (businessType != null) {
                    Surface(shape = RoundedCornerShape(8.dp), color = gymColors.accentPill) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(businessType.icon, contentDescription = null, tint = gymColors.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = businessType.titleEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = gymColors.navyHeading,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.auth_choose_business_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = gymColors.warning
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.auth_logged_in_as, state.email),
                    style = MaterialTheme.typography.labelMedium,
                    color = gymColors.accent
                )
            }

            if (existing == null) {
                GymCard {
                    Text(
                        text = stringResource(R.string.auth_choose_business_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = gymColors.navyHeading
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BusinessType.entries.forEach { type ->
                            val selected = businessType == type
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectBusinessType(type) }
                                    .testTag("business_type_card_${type.key}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) gymColors.accentPill else gymColors.screenBackground,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) gymColors.accent else gymColors.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(type.icon, contentDescription = type.titleEn, tint = gymColors.accent, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = type.titleEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = gymColors.navyHeading,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = gymColors.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (state.config?.autoApprove != false && businessType != null && onCompleteSelfSignUp != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        GymPrimaryButton(
                            text = "Start Free Trial (${businessType.titleEn})",
                            enabled = !isBusy,
                            onClick = { onCompleteSelfSignUp(businessType) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_free_trial_button")
                        )
                    }
                }
            }

            if (existing != null) {
                val isRejected = existing.status == "rejected"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isRejected) gymColors.errorTint else gymColors.accentPill,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isRejected) {
                                stringResource(R.string.access_status_rejected)
                            } else {
                                stringResource(R.string.access_status_pending)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isRejected) gymColors.error else gymColors.navyHeading
                        )
                        if (isRejected && existing.rejectionReason.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.access_rejection_reason, existing.rejectionReason),
                                style = MaterialTheme.typography.bodySmall,
                                color = gymColors.error
                            )
                        }
                    }
                }
            }

            GymCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.access_field_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("access_name_input")
                    )
                    OutlinedTextField(
                        value = gymName,
                        onValueChange = { gymName = it },
                        label = {
                            val label = businessType?.let { BusinessConfig.businessNameLabel(it, false) } ?: "Business Name"
                            Text("$label *")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("access_gym_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(stringResource(R.string.access_field_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("access_phone_input")
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text(stringResource(R.string.access_field_city)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("access_city_input")
                    )
                    OutlinedTextField(
                        value = referralCode,
                        onValueChange = { referralCode = it.uppercase() },
                        label = { Text(stringResource(R.string.access_field_referral)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("access_referral_input")
                    )

                    val canSubmit = businessType != null &&
                        name.isNotBlank() &&
                        gymName.isNotBlank() &&
                        phone.isNotBlank() &&
                        city.isNotBlank() &&
                        !isBusy
                    GymPrimaryButton(
                        text = if (existing?.status == "pending") {
                            stringResource(R.string.access_btn_update)
                        } else {
                            stringResource(R.string.access_btn_request)
                        },
                        enabled = canSubmit,
                        onClick = { onSubmitRequest(name, gymName, phone, city, referralCode) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_access_button")
                    )

                    val scope = rememberCoroutineScope()
                    GymSecondaryButton(
                        text = stringResource(R.string.access_btn_whatsapp),
                        onClick = {
                            if (supportPhone.isBlank()) {
                                scope.launch { snackbarHostState.showSnackbar(notConfiguredMsg) }
                            } else {
                                val msg = buildString {
                                    append("Namaste! Please activate $appName access.\n")
                                    append("Type: ${businessType?.titleEn ?: "Not Selected"}\n")
                                    append("Email: ${state.email}\n")
                                    if (name.isNotBlank()) append("Name: $name\n")
                                    if (gymName.isNotBlank()) append("Business: $gymName\n")
                                    if (phone.isNotBlank()) append("Phone: $phone\n")
                                    if (city.isNotBlank()) append("City: $city\n")
                                    if (referralCode.isNotBlank()) append("Referral: $referralCode")
                                }
                                openSupportWhatsApp(context, supportPhone, msg)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_request_button")
                    )
                    if (supportPhone.isBlank()) {
                        Text(
                            text = notConfiguredMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.secondaryText
                        )
                    }
                }
            }

            GymSecondaryButton(
                text = stringResource(R.string.access_refresh_status),
                enabled = !isBusy,
                onClick = onRefreshStatus,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun LicenseBlockedScreen(
    state: CloudUiState.GymBlocked,
    isBusy: Boolean,
    statusMessage: String?,
    onExportBackup: suspend () -> File,
    onRetryCheck: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()

    val appName = stringResource(R.string.app_name)
    val (title, description) = when (state.licenseStatus) {
        LicenseStatus.SUSPENDED -> stringResource(R.string.license_suspended_title) to
            stringResource(R.string.license_suspended_desc, state.gymName.ifBlank { appName })
        LicenseStatus.OFFLINE_VERIFY_REQUIRED -> stringResource(R.string.license_offline_title) to
            stringResource(R.string.license_offline_desc)
        else -> stringResource(R.string.license_expired_title) to
            stringResource(R.string.license_expired_desc, state.gymName.ifBlank { appName })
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
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(gymColors.errorTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.licenseStatus == LicenseStatus.OFFLINE_VERIFY_REQUIRED) {
                        Icons.Filled.CloudOff
                    } else {
                        Icons.Filled.Lock
                    },
                    contentDescription = null,
                    tint = gymColors.error,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = gymColors.navyHeading,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = gymColors.secondaryText,
                textAlign = TextAlign.Center
            )
            if (state.paidUntilMillis > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${stringResource(R.string.admin_paid_until)}: ${DateUtils.formatDate(state.paidUntilMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = gymColors.secondaryText
                )
            }
            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.supportWhatsApp.isNotBlank()) {
                    GymPrimaryButton(
                        text = stringResource(R.string.license_contact_support),
                        onClick = {
                            val msg = "Hi, help needed for ${state.gymName} (${state.email}), status: ${state.licenseStatus}."
                            openSupportWhatsApp(context, state.supportWhatsApp, msg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_support_button")
                    )
                }
                GymSecondaryButton(
                    text = stringResource(R.string.license_export_backup),
                    onClick = {
                        scope.launch {
                            val file = onExportBackup()
                            ReceiptGenerator.shareFile(context, file, "application/octet-stream", "$appName Backup")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("license_backup_button")
                )
                GymSecondaryButton(
                    text = stringResource(R.string.license_check_again),
                    enabled = !isBusy,
                    onClick = onRetryCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("license_retry_button")
                )
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("license_sign_out_button")
                ) {
                    Text(stringResource(R.string.auth_sign_out))
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.error,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun GracePeriodBanner(graceDaysRemaining: Int) {
    val gymColors = LocalGymColors.current
    Surface(
        color = gymColors.warningTint,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = gymColors.warning,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.license_grace_banner, graceDaysRemaining),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = gymColors.navyHeading
            )
        }
    }
}

@Composable
fun AttachLocalDataDialog(
    gymName: String,
    onConfirmAttach: () -> Unit,
    onExportAndStartFresh: () -> Unit,
    onSignOut: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.attach_local_title)) },
        text = { Text(stringResource(R.string.attach_local_desc, gymName)) },
        confirmButton = {
            TextButton(onClick = onConfirmAttach) {
                Text(stringResource(R.string.attach_local_confirm))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSignOut) {
                    Text(stringResource(R.string.auth_sign_out))
                }
                TextButton(onClick = onExportAndStartFresh) {
                    Text(stringResource(R.string.attach_local_start_fresh))
                }
            }
        }
    )
}

@Composable
fun SwitchGymDialog(
    gymName: String,
    onExportBackupFirst: () -> Unit,
    onResetAndSwitch: () -> Unit,
    onSignOut: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.switch_gym_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.switch_gym_desc, gymName))
                GymSecondaryButton(
                    text = stringResource(R.string.license_export_backup),
                    onClick = onExportBackupFirst,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onResetAndSwitch) {
                Text(stringResource(R.string.switch_gym_reset))
            }
        },
        dismissButton = {
            TextButton(onClick = onSignOut) {
                Text(stringResource(R.string.auth_sign_out))
            }
        }
    )
}

@Composable
fun UploadLocalDataDialog(
    syncState: SyncUiState,
    onUploadNow: () -> Unit,
    onNotNow: () -> Unit
) {
    val gymColors = LocalGymColors.current
    AlertDialog(
        onDismissRequest = { if (!syncState.isUploadingInitial) onNotNow() },
        icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = gymColors.accent) },
        title = { Text(stringResource(R.string.sync_upload_prompt_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.sync_upload_prompt_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (syncState.isUploadingInitial) {
                    LinearProgressIndicator(
                        progress = {
                            if (syncState.progressTotal > 0) {
                                syncState.progressCurrent.toFloat() / syncState.progressTotal.toFloat()
                            } else 0f
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${syncState.progressLabel} (${syncState.progressCurrent}/${syncState.progressTotal})",
                        style = MaterialTheme.typography.bodySmall,
                        color = gymColors.secondaryText
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !syncState.isUploadingInitial,
                onClick = onUploadNow,
                modifier = Modifier.testTag("upload_local_confirm_button")
            ) {
                Text(stringResource(R.string.sync_upload_now_btn))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !syncState.isUploadingInitial,
                onClick = onNotNow
            ) {
                Text(stringResource(R.string.sync_upload_later_btn))
            }
        }
    )
}

@Composable
fun CloudRestoreProgressDialog(syncState: SyncUiState) {
    val gymColors = LocalGymColors.current
    AlertDialog(
        onDismissRequest = {},
        icon = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = gymColors.accent) },
        title = { Text(stringResource(R.string.sync_restoring_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = syncState.progressLabel.ifBlank { stringResource(R.string.sync_restoring_desc) },
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.secondaryText
                )
                if (syncState.progressCurrent > 0) {
                    Text(
                        text = "${syncState.progressCurrent} records restored",
                        style = MaterialTheme.typography.labelMedium,
                        color = gymColors.accent
                    )
                }
            }
        },
        confirmButton = {}
    )
}

fun openSupportWhatsApp(context: Context, phoneRaw: String, message: String) {
    val digits = phoneRaw.filter { it.isDigit() }
    if (digits.isBlank()) return
    val url = "https://wa.me/$digits?text=${Uri.encode(message)}"
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

@Composable
fun InAppUpdateNoticeDialog(
    notice: AppUpdateNotice,
    onUpdateClick: (String) -> Unit,
    onLaterClick: () -> Unit,
    onOpenBackupClick: () -> Unit,
    showBackupShortcut: Boolean = true
) {
    val gymColors = LocalGymColors.current
    val isForce = notice is AppUpdateNotice.Force

    if (isForce) {
        BackHandler(enabled = true) {
            // Non-dismissible mandatory update dialog
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isForce) onLaterClick()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isForce,
            dismissOnClickOutside = !isForce
        ),
        containerColor = gymColors.cardBackground,
        icon = {
            BoxIconHolder(
                icon = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = if (isForce) gymColors.warning else gymColors.accent,
                backgroundColor = if (isForce) gymColors.warningTint else gymColors.accentPill
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (isForce) R.string.update_force_title else R.string.update_available_title
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = gymColors.navyHeading,
                modifier = Modifier.testTag("in_app_update_title")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = gymColors.accentPill
                ) {
                    Text(
                        text = stringResource(R.string.update_version_badge, notice.versionName),
                        style = MaterialTheme.typography.labelLarge,
                        color = gymColors.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("in_app_update_version")
                    )
                }

                if (isForce) {
                    Text(
                        text = stringResource(R.string.update_force_desc, notice.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = gymColors.bodyText
                    )
                }

                if (notice.changelog.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.update_changelog_heading),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = gymColors.secondaryText
                        )
                        Text(
                            text = notice.changelog,
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.bodyText,
                            modifier = Modifier.testTag("in_app_update_changelog")
                        )
                    }
                }

                if (!isForce && showBackupShortcut) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = gymColors.warningTint,
                        border = BorderStroke(1.dp, gymColors.warning.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Backup,
                                    contentDescription = null,
                                    tint = gymColors.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.update_backup_reminder),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = gymColors.navyHeading,
                                    modifier = Modifier.testTag("in_app_update_backup_reminder")
                                )
                            }
                            TextButton(
                                onClick = onOpenBackupClick,
                                modifier = Modifier.testTag("in_app_update_backup_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.update_open_backup_btn),
                                    fontWeight = FontWeight.SemiBold,
                                    color = gymColors.accent
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUpdateClick(notice.updateUrl) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = gymColors.accent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("in_app_update_now_button")
            ) {
                Text(stringResource(R.string.update_btn_now))
            }
        },
        dismissButton = if (isForce) {
            null
        } else {
            {
                TextButton(
                    onClick = onLaterClick,
                    modifier = Modifier.testTag("in_app_update_later_button")
                ) {
                    Text(stringResource(R.string.update_btn_later))
                }
            }
        }
    )
}

