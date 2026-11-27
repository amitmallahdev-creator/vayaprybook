package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.config.LocalBusinessProfile
import com.example.core.config.ModuleRegistry
import com.example.core.util.AppLanguage
import com.example.core.util.CurrencyUtils
import com.example.core.util.DateUtils
import com.example.data.datastore.AppSettings
import com.example.data.datastore.OptionalModule
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.TrainerEntity
import com.example.domain.logic.MemberFinancialSummary
import com.example.domain.logic.MemberStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GymTopBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.design.BoxTokens
import com.example.ui.design.EntryCard
import com.example.ui.theme.LocalGymColors
import com.example.ui.viewmodel.MemberSortOption

@Composable
fun MembersScreen(
    summaries: List<MemberFinancialSummary>,
    settings: AppSettings,
    trainers: List<TrainerEntity> = emptyList(),
    batches: List<BatchEntity> = emptyList(),
    initialFilter: MemberStatus? = null,
    onAddMember: () -> Unit,
    onOpenMember: (String) -> Unit,
    onOpenArchived: () -> Unit,
    onLoadSampleData: () -> Unit,
    onRemoveSampleData: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val bt = LocalBusinessProfile.current?.type ?: BusinessType.fromKeyOrNull(settings.businessType)
    val vocab = bt?.let { BusinessConfig.vocabulary(it) }
    val isHindi = settings.language == AppLanguage.HINDI
    val isTuition = bt == BusinessType.TUITION
    val canUseSampleData = bt == BusinessType.GYM
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember(initialFilter) { mutableStateOf(initialFilter) }
    var selectedTrainerId by remember { mutableStateOf<String?>(null) }
    var selectedBatchId by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(MemberSortOption.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }

    val filteredList = remember(summaries, searchQuery, selectedStatus, selectedTrainerId, selectedBatchId, sortOption) {
        val q = searchQuery.trim().lowercase()
        summaries.filter { s ->
            val matchesQuery = q.isEmpty() ||
                s.member.name.lowercase().contains(q) ||
                s.member.phone.lowercase().contains(q) ||
                s.member.memberCode.lowercase().contains(q)
            val matchesStatus = selectedStatus == null || s.status == selectedStatus
            val matchesTrainer = selectedTrainerId == null || s.member.trainerId == selectedTrainerId
            val matchesBatch = selectedBatchId == null || s.member.batchId == selectedBatchId
            matchesQuery && matchesStatus && matchesTrainer && matchesBatch
        }.sortedWith(
            when (sortOption) {
                MemberSortOption.NAME -> compareBy { it.member.name.lowercase() }
                MemberSortOption.JOIN_DATE -> compareByDescending { it.member.joinDate }
                MemberSortOption.DUE_DATE -> compareBy { it.member.nextDueDate }
                MemberSortOption.BALANCE -> compareByDescending { it.remainingBalanceForCycle }
            }
        )
    }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = if (isTuition) vocab!!.personPlural(isHindi) else stringResource(R.string.members_title),
                profile = settings.profile,
                actions = {
                    if (canUseSampleData && settings.sampleDataLoaded) {
                        TextButton(onClick = onRemoveSampleData) {
                            Text(
                                text = stringResource(R.string.members_remove_sample),
                                maxLines = 1
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Filled.Sort, contentDescription = stringResource(R.string.sort_by))
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_name)) },
                                onClick = { sortOption = MemberSortOption.NAME; showSortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_join_date)) },
                                onClick = { sortOption = MemberSortOption.JOIN_DATE; showSortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_due_date)) },
                                onClick = { sortOption = MemberSortOption.DUE_DATE; showSortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_balance)) },
                                onClick = { sortOption = MemberSortOption.BALANCE; showSortMenu = false }
                            )
                        }
                    }
                    IconButton(onClick = onOpenArchived) {
                        Icon(
                            Icons.Filled.Archive,
                            contentDescription = if (isTuition) {
                                if (isHindi) "संग्रहीत छात्र" else "Archived Students"
                            } else {
                                stringResource(R.string.members_archived)
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMember,
                containerColor = gymColors.accent,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (isTuition) {
                        if (isHindi) "छात्र जोड़ें" else "Add Student"
                    } else {
                        stringResource(R.string.members_add)
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (isTuition) {
                            if (isHindi) "नाम, फ़ोन या कोड खोजें" else "Search name, phone, student code"
                        } else {
                            stringResource(R.string.members_search_hint)
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("members_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedStatus == null,
                    onClick = { selectedStatus = null },
                    label = { Text(stringResource(R.string.status_all)) }
                )
                MemberStatus.entries.forEach { st ->
                    val labelRes = when (st) {
                        MemberStatus.ACTIVE -> R.string.status_active
                        MemberStatus.DUE_SOON -> R.string.status_due_soon
                        MemberStatus.OVERDUE -> R.string.status_overdue
                        MemberStatus.FROZEN -> R.string.status_frozen
                        MemberStatus.INACTIVE -> R.string.status_inactive
                    }
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = if (selectedStatus == st) null else st },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.BATCHES) && settings.features.batches && batches.isNotEmpty()) {
                    batches.forEach { b ->
                        FilterChip(
                            selected = selectedBatchId == b.id,
                            onClick = { selectedBatchId = if (selectedBatchId == b.id) null else b.id },
                            label = { Text(b.name) }
                        )
                    }
                }
                if (bt != null && ModuleRegistry.isModuleAllowed(bt, OptionalModule.TRAINERS) && settings.features.trainers && trainers.isNotEmpty()) {
                    trainers.forEach { t ->
                        FilterChip(
                            selected = selectedTrainerId == t.id,
                            onClick = { selectedTrainerId = if (selectedTrainerId == t.id) null else t.id },
                            label = { Text(t.name) }
                        )
                    }
                }
            }

            if (filteredList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = if (isTuition) {
                            if (isHindi) "अभी कोई छात्र नहीं है" else "No students yet"
                        } else {
                            stringResource(R.string.members_empty_title)
                        },
                        description = if (isTuition) {
                            if (isHindi) "अपना पहला छात्र जोड़ने के लिए + बटन दबाएं।" else "Tap + to add your first student."
                        } else {
                            stringResource(R.string.members_empty_desc)
                        },
                        actionLabel = if (isTuition) {
                            if (isHindi) "छात्र जोड़ें" else "Add Student"
                        } else {
                            stringResource(R.string.members_add)
                        },
                        onAction = onAddMember,
                        secondaryLabel = if (canUseSampleData && summaries.isEmpty()) stringResource(R.string.members_load_sample) else null,
                        onSecondary = if (canUseSampleData && summaries.isEmpty()) onLoadSampleData else null,
                        showIllustration = true
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("members_list"),
                    contentPadding = PaddingValues(BoxTokens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
                ) {
                    items(filteredList, key = { it.member.id }) { summary ->
                        MemberListRow(
                            summary = summary,
                            currencySymbol = settings.payment.currencySymbol,
                            hideAmounts = settings.security.hideAmounts,
                            onClick = { onOpenMember(summary.member.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MemberListRow(
    summary: MemberFinancialSummary,
    currencySymbol: String,
    hideAmounts: Boolean,
    onClick: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val member = summary.member
    EntryCard(
        title = member.name,
        titleBadge = member.memberCode,
        subtitle = "${stringResource(R.string.member_joined_on, DateUtils.formatDate(member.joinDate))} • ${stringResource(R.string.member_days_joined, summary.daysSinceJoining)}",
        secondaryLine = stringResource(R.string.member_next_due, DateUtils.formatDate(member.nextDueDate)),
        secondaryLineColor = if (summary.status == MemberStatus.OVERDUE) gymColors.error else gymColors.bodyText,
        leadingContent = {
            MemberAvatar(
                name = member.name,
                photoPath = member.photoPath,
                size = 46.dp,
                photoThumbnailBase64 = member.photoThumbnailBase64
            )
        },
        statusChip = { StatusBadgeChip(status = summary.status) },
        amountText = if (summary.isDueOrOverdueNow) {
            CurrencyUtils.formatInr(summary.remainingBalanceForCycle, currencySymbol, hideAmounts)
        } else {
            null
        },
        amountColor = gymColors.error,
        onClick = onClick,
        modifier = Modifier.testTag("member_card_${member.memberCode}")
    )
}

@Composable
fun ArchivedMembersScreen(
    archived: List<MemberEntity>,
    onRestore: (String) -> Unit,
    onBack: () -> Unit
) {
    val gymColors = LocalGymColors.current
    val isTuition = LocalBusinessProfile.current?.type == BusinessType.TUITION
    val archivedTitle = if (isTuition) "Archived Students" else stringResource(R.string.members_archived)
    val emptyDesc = if (isTuition) "Archived students can be restored anytime." else stringResource(R.string.members_empty_desc)
    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = archivedTitle,
                showBack = true,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        if (archived.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = archivedTitle,
                    description = emptyDesc
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(BoxTokens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(BoxTokens.ListGap)
            ) {
                items(archived, key = { it.id }) { m ->
                    EntryCard(
                        title = m.name,
                        subtitle = m.memberCode,
                        leadingContent = {
                            MemberAvatar(
                                name = m.name,
                                photoPath = m.photoPath,
                                size = 42.dp,
                                photoThumbnailBase64 = m.photoThumbnailBase64
                            )
                        },
                        trailingActions = {
                            TextButton(onClick = { onRestore(m.id) }) {
                                Icon(Icons.Filled.Restore, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_restore))
                            }
                        }
                    )
                }
            }
        }
    }
}
