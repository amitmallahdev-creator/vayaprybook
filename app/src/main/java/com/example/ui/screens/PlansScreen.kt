package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DurationUnit
import androidx.compose.material.icons.filled.ListAlt
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.PlanEntity
import com.example.ui.components.GymTopBar
import com.example.ui.design.BoxIconHolder
import com.example.ui.design.BoxTokens
import com.example.ui.design.EntryCard
import com.example.ui.theme.LocalGymColors
import java.util.UUID

@Composable
fun PlansScreen(
    plans: List<PlanEntity>,
    settings: AppSettings,
    onSavePlan: (PlanEntity) -> Unit,
    onDeletePlan: (String) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val isHindi = settings.language == AppLanguage.HINDI
    val isTuition = bt == BusinessType.TUITION
    var editingPlan by remember { mutableStateOf<PlanEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = if (isTuition) {
                    if (isHindi) "फीस प्लान" else "Fee Plans"
                } else {
                    stringResource(R.string.plans_title)
                },
                showBack = true,
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingPlan = null
                    showEditor = true
                },
                containerColor = gymColors.accent,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.plans_add))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(BoxTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
        ) {
            items(plans, key = { it.id }) { plan ->
                val admSub = if (plan.admissionFee > 0) {
                    " • +${CurrencyUtils.formatInr(plan.admissionFee, settings.payment.currencySymbol)} admission"
                } else {
                    ""
                }
                EntryCard(
                    title = plan.name,
                    subtitle = "${plan.durationValue} ${plan.durationUnit}$admSub",
                    amountText = CurrencyUtils.formatInr(plan.price, settings.payment.currencySymbol),
                    amountColor = gymColors.accent,
                    leadingContent = { BoxIconHolder(icon = Icons.Filled.ListAlt) },
                    trailingActions = {
                        IconButton(onClick = {
                            editingPlan = plan
                            showEditor = true
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        if (plans.size > 1) {
                            IconButton(onClick = { onDeletePlan(plan.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = gymColors.error
                                )
                            }
                        }
                    },
                    onClick = {
                        editingPlan = plan
                        showEditor = true
                    }
                )
            }
        }
    }

    if (showEditor) {
        PlanEditorDialog(
            initial = editingPlan,
            isTuition = isTuition,
            onDismiss = { showEditor = false },
            onSave = { plan ->
                onSavePlan(plan)
                showEditor = false
            }
        )
    }
}

@Composable
private fun PlanEditorDialog(
    initial: PlanEntity?,
    isTuition: Boolean,
    onDismiss: () -> Unit,
    onSave: (PlanEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var durationValue by remember { mutableStateOf((initial?.durationValue ?: 1).toString()) }
    var durationUnit by remember { mutableStateOf(DurationUnit.fromKey(initial?.durationUnit)) }
    var price by remember { mutableStateOf(initial?.price?.toInt()?.toString() ?: "") }
    var admission by remember { mutableStateOf(initial?.admissionFee?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    isTuition && initial == null -> "Add Fee Plan"
                    isTuition && initial != null -> "Edit Fee Plan"
                    initial == null -> stringResource(R.string.plans_add)
                    else -> stringResource(R.string.plans_edit)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.plan_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationValue,
                        onValueChange = { durationValue = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.plan_duration_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = durationUnit == DurationUnit.MONTHS,
                            onClick = { durationUnit = DurationUnit.MONTHS },
                            label = { Text(stringResource(R.string.plan_unit_months)) }
                        )
                        FilterChip(
                            selected = durationUnit == DurationUnit.DAYS,
                            onClick = { durationUnit = DurationUnit.DAYS },
                            label = { Text(stringResource(R.string.plan_unit_days)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.plan_price_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = admission,
                    onValueChange = { admission = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.plan_admission_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0,
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        PlanEntity(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            durationValue = (durationValue.toIntOrNull() ?: 1).coerceAtLeast(1),
                            durationUnit = durationUnit.key,
                            price = price.toDoubleOrNull() ?: 1000.0,
                            admissionFee = admission.toDoubleOrNull() ?: 0.0,
                            isDefault = initial?.isDefault ?: false,
                            createdAt = initial?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
