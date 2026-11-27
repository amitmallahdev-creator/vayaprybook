package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.core.util.PhoneUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.MessageTemplates
import com.example.data.local.entity.ExtraChargeEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymCard
import com.example.ui.components.GymPrimaryButton
import com.example.ui.components.GymSecondaryButton
import com.example.ui.components.GymTopBar
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.EntryCard
import com.example.ui.design.InitialAvatarCircle
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun BirthdaysBroadcastModuleScreen(
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val personSingular = vocab?.personSingular(false) ?: "Account"
    val personLower = personSingular.lowercase()
    val peopleLower = vocab?.personPlural(false)?.lowercase() ?: "accounts"
    val placeLower = vocab?.placeWord(false) ?: "desk"
    val now = System.currentTimeMillis()
    val todayPair = DateUtils.monthDayPair(now)

    val birthdayToday = remember(summaries, todayPair) {
        summaries.filter { it.member.dob != null && DateUtils.monthDayPair(it.member.dob) == todayPair }
    }

    var broadcastText by remember {
        mutableStateOf(
            if (bt == BusinessType.TUITION) {
                "Warm wishes from ${settings.profile.name}! Stay connected with batch and schedule updates at our $placeLower."
            } else {
                "Happy Festive Season from ${settings.profile.name}! Special renewal offers available at the gym desk this week."
            }
        )
    }
    var showQueue by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_birthdays), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Today's Birthdays (${birthdayToday.size})", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
            }
            if (birthdayToday.isEmpty()) {
                item {
                    GymCard {
                        Text("No $personLower birthdays today. Add Date of Birth when adding or editing $peopleLower.", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                    }
                }
            } else {
                items(birthdayToday, key = { it.member.id }) { s ->
                    EntryCard(
                        title = s.member.name,
                        subtitle = s.member.phone,
                        leadingContent = {
                            BoxIconHolder(icon = Icons.Filled.Cake)
                        },
                        trailingActions = {
                            GymPrimaryButton(
                                text = "Wish on WhatsApp",
                                enabled = PhoneUtils.isValidPhone(s.member.phone),
                                onClick = {
                                    val msg = MessageTemplates.render(
                                        template = settings.templates.birthdayWish.get(settings.language),
                                        memberName = s.member.name,
                                        gymName = settings.profile.name,
                                        dueAmount = "0",
                                        dueDate = "",
                                        daysJoined = s.daysSinceJoining,
                                        daysOverdue = 0,
                                        upiId = settings.payment.upiId,
                                        planName = s.member.planNameSnapshot
                                    )
                                    PhoneUtils.createWhatsAppIntent(context, s.member.phone, msg, settings.payment.defaultCountryCode)?.let {
                                        runCatching { context.startActivity(it) }
                                    }
                                }
                            )
                        }
                    )
                }
            }

            item {
                GymCard {
                    Text("Festival / Offer Broadcast Queue", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                    Text("Sends one by one — you tap Send for each $personLower on WhatsApp.", style = MaterialTheme.typography.bodySmall, color = gymColors.secondaryText)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = broadcastText,
                        onValueChange = { broadcastText = it },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    GymPrimaryButton(
                        text = "Start Broadcast Queue (${summaries.count { PhoneUtils.isValidPhone(it.member.phone) }})",
                        enabled = summaries.any { PhoneUtils.isValidPhone(it.member.phone) } && broadcastText.isNotBlank(),
                        onClick = { showQueue = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showQueue) {
        val validMembers = remember(summaries) { summaries.filter { PhoneUtils.isValidPhone(it.member.phone) } }
        var idx by remember { mutableIntStateOf(0) }
        val current = validMembers.getOrNull(idx)
        AlertDialog(
            onDismissRequest = { showQueue = false },
            title = { Text("Broadcast Queue") },
            text = {
                if (current == null) Text("All sent!")
                else Text("$personSingular ${idx + 1} of ${validMembers.size}: ${current.member.name} (${current.member.phone})")
            },
            confirmButton = {
                if (current != null) {
                    TextButton(onClick = {
                        PhoneUtils.createWhatsAppIntent(context, current.member.phone, broadcastText, settings.payment.defaultCountryCode)?.let {
                            runCatching { context.startActivity(it) }
                        }
                        if (idx + 1 < validMembers.size) idx += 1 else showQueue = false
                    }) { Text("Send WhatsApp") }
                }
            },
            dismissButton = {
                Row {
                    if (current != null && idx + 1 < validMembers.size) {
                        TextButton(onClick = { idx += 1 }) { Text(stringResource(R.string.action_skip)) }
                    }
                    TextButton(onClick = { showQueue = false }) { Text(stringResource(R.string.action_close)) }
                }
            }
        )
    }
}

@Composable
fun ProductsSalesModuleScreen(
    products: List<ProductEntity>,
    sales: List<ProductSaleEntity>,
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val sym = settings.payment.currencySymbol
    var showAddProduct by remember { mutableStateOf(false) }
    var sellingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_products), showBack = true, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddProduct = true },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = "Add Product") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (products.isEmpty()) {
                item { EmptyStateView("No products added", "Add protein scoops, water bottles, belts, or supplements for quick sales.") }
            }
            items(products, key = { it.id }) { p ->
                EntryCard(
                    title = p.name,
                    subtitle = CurrencyUtils.formatInr(p.price, sym),
                    leadingContent = { BoxIconHolder(icon = Icons.Filled.Inventory2) },
                    trailingActions = {
                        GymPrimaryButton(text = "Quick Sell", onClick = { sellingProduct = p })
                        IconButton(onClick = { scope.launch { viewModel.moduleRepo.deleteProduct(p.id) } }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = gymColors.error)
                        }
                    }
                )
            }
            if (sales.isNotEmpty()) {
                item { Text("Recent Sales", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading) }
                items(sales.take(15), key = { it.id }) { s ->
                    EntryCard(
                        title = "${s.productNameSnapshot} × ${s.quantity}",
                        subtitle = "${s.buyerName} • ${s.mode} • ${DateUtils.formatDate(s.date)}",
                        leadingContent = {
                            BoxIconHolder(
                                icon = Icons.Filled.ShoppingBag,
                                tint = gymColors.success,
                                backgroundColor = gymColors.successTint
                            )
                        },
                        amountText = CurrencyUtils.formatInr(s.totalAmount, sym),
                        amountColor = gymColors.success
                    )
                }
            }
        }
    }

    if (showAddProduct) {
        var name by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddProduct = false },
            title = { Text("Add Product / Supplement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Item Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Price (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0, onClick = {
                    val now = System.currentTimeMillis()
                    scope.launch {
                        viewModel.moduleRepo.upsertProduct(ProductEntity(UUID.randomUUID().toString(), name.trim(), price.toDoubleOrNull() ?: 0.0, "", now, now))
                        showAddProduct = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAddProduct = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (sellingProduct != null) {
        val prod = sellingProduct!!
        var qtyText by remember { mutableStateOf("1") }
        var buyerId by remember { mutableStateOf<String?>(null) }
        var mode by remember { mutableStateOf("Cash") }
        AlertDialog(
            onDismissRequest = { sellingProduct = null },
            title = { Text("Sell ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qtyText, { qtyText = it.filter { c -> c.isDigit() } }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = buyerId == null, onClick = { buyerId = null }, label = { Text("Walk-in") })
                        summaries.forEach { s ->
                            FilterChip(selected = buyerId == s.member.id, onClick = { buyerId = s.member.id }, label = { Text(s.member.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "UPI", "Card").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val buyerName = summaries.firstOrNull { it.member.id == buyerId }?.member?.name ?: "Walk-in"
                    scope.launch {
                        viewModel.moduleRepo.recordProductSale(prod, qtyText.toIntOrNull() ?: 1, buyerId, buyerName, mode)
                        sellingProduct = null
                    }
                }) { Text("Record Sale") }
            },
            dismissButton = { TextButton(onClick = { sellingProduct = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
fun ExtrasModuleScreen(
    preselectedMemberId: String?,
    summaries: List<MemberFinancialSummary>,
    extras: List<ExtraChargeEntity>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val scope = rememberCoroutineScope()
    val sym = settings.payment.currencySymbol
    var selectedMemberId by remember { mutableStateOf(preselectedMemberId ?: summaries.firstOrNull()?.member?.id ?: "") }
    var title by remember { mutableStateOf("Locker Fee") }
    var amount by remember { mutableStateOf("") }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_extras), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (summaries.isNotEmpty()) {
                item {
                    GymCard {
                        Text("Add Extra Charge to Member Fee", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { s ->
                                FilterChip(selected = selectedMemberId == s.member.id, onClick = { selectedMemberId = s.member.id }, label = { Text(s.member.name) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(title, { title = it }, label = { Text("Title (e.g., Locker, Personal Training)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        GymPrimaryButton(
                            text = "Add Extra Charge",
                            enabled = selectedMemberId.isNotBlank() && title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0,
                            onClick = {
                                scope.launch {
                                    viewModel.moduleRepo.addExtraCharge(selectedMemberId, title, amount.toDoubleOrNull() ?: 0.0)
                                    amount = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            items(extras, key = { it.id }) { ex ->
                val name = summaries.firstOrNull { it.member.id == ex.memberId }?.member?.name ?: "Member"
                EntryCard(
                    title = "$name • ${ex.title}",
                    subtitle = if (ex.settled) "Settled" else "Pending with next fee",
                    leadingContent = {
                        BoxIconHolder(
                            icon = Icons.Filled.ReceiptLong,
                            tint = if (ex.settled) gymColors.success else gymColors.warning,
                            backgroundColor = if (ex.settled) gymColors.successTint else gymColors.warningTint
                        )
                    },
                    amountText = CurrencyUtils.formatInr(ex.amount, sym),
                    amountColor = if (ex.settled) gymColors.success else gymColors.navyHeading
                )
            }
        }
    }
}

@Composable
fun ReferralModuleScreen(
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    var discountText by remember { mutableStateOf(settings.moduleConfig.referralDiscountAmount.toInt().toString()) }
    val referrers = remember(summaries) {
        val counts = summaries.mapNotNull { it.member.referredBy }.groupingBy { it }.eachCount()
        summaries.mapNotNull { s ->
            val cnt = counts[s.member.id] ?: 0
            if (cnt > 0) s.member to cnt else null
        }.sortedByDescending { it.second }
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_referral), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GymCard {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Discount per referral on next renewal (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            viewModel.updateModuleConfig(
                                settings.moduleConfig.copy(referralDiscountAmount = discountText.toDoubleOrNull() ?: 100.0)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item { Text("Top Referrers", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading) }
            if (referrers.isEmpty()) {
                item { EmptyStateView("No referrals yet", "Pick 'Referred by' when adding new members.") }
            }
            items(referrers, key = { it.first.id }) { (member, count) ->
                EntryCard(
                    title = member.name,
                    subtitle = member.memberCode,
                    leadingContent = {
                        BoxIconHolder(icon = Icons.Filled.CardGiftcard)
                    },
                    amountText = "$count referrals",
                    amountColor = gymColors.accent
                )
            }
        }
    }
}

@Composable
fun LateFeeModuleScreen(
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val peopleTitle = bt?.let { BusinessConfig.vocabulary(it).personPlural(false) } ?: "Accounts"
    var perDay by remember { mutableStateOf(settings.moduleConfig.lateFeePerDay) }
    var amountText by remember { mutableStateOf(settings.moduleConfig.lateFeeAmount.toInt().toString()) }
    val sym = settings.payment.currencySymbol

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = { GymTopBar(stringResource(R.string.mod_late_fee), showBack = true, onBack = onBack) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GymCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Charge per overdue day (OFF = fixed flat fee)")
                        Switch(checked = perDay, onCheckedChange = { perDay = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(if (perDay) "Late fee per day (₹)" else "Fixed late fee (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    GymPrimaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            viewModel.updateModuleConfig(
                                settings.moduleConfig.copy(
                                    lateFeePerDay = perDay,
                                    lateFeeAmount = amountText.toDoubleOrNull() ?: 50.0
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            val overdue = summaries.filter { it.lateFeeDue > 0 }
            item { Text("Visible Late Fee on Overdue $peopleTitle (${overdue.size})", style = MaterialTheme.typography.titleMedium, color = gymColors.navyHeading) }
            items(overdue, key = { it.member.id }) { s ->
                EntryCard(
                    title = s.member.name,
                    subtitle = "${s.daysOverdue}d overdue",
                    leadingContent = {
                        BoxIconHolder(
                            icon = Icons.Filled.WarningAmber,
                            tint = gymColors.error,
                            backgroundColor = gymColors.errorTint
                        )
                    },
                    amountText = "+${CurrencyUtils.formatInr(s.lateFeeDue, sym)}",
                    amountColor = gymColors.error
                )
            }
        }
    }
}
