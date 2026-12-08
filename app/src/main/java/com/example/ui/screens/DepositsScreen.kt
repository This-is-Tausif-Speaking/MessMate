package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.MessDashboardData
import com.example.data.MessMember
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DangerSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import androidx.compose.ui.res.stringResource

@Composable
fun DepositsScreen(
    data: MessDashboardData,
    onOpenMenu: () -> Unit,
    onAddDeposit: (member: MessMember, amount: Double, dateStr: String, note: String) -> Unit,
    onDeleteDeposit: (String) -> Unit
) {
    val summary = data.activeMonthSummary ?: return
    var showAddDialog by remember { mutableStateOf(false) }
    var expandedMemberUid by remember { mutableStateOf<String?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("deposits_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.deposits_balances), style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        text = Formatters.formatMonthLabel(data.selectedMonthKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (data.isAuthorizedManager && data.members.isNotEmpty()) {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_deposit_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.add_deposit))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    label = stringResource(R.string.total_deposited),
                    value = Formatters.formatCurrency(summary.totalDeposits),
                    accentColor = SecondarySlate,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = stringResource(R.string.remaining_cash),
                    value = Formatters.formatCurrency(summary.remainingMessBalance),
                    accentColor = if (summary.remainingMessBalance >= 0) SuccessEmerald else DangerCrimson,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(title = stringResource(R.string.member_deposits))
        }

        items(summary.memberLedgers, key = { it.member.uid }) { ledger ->
            val isExpanded = expandedMemberUid == ledger.member.uid
            CleanCard(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        expandedMemberUid = if (isExpanded) null else ledger.member.uid
                    }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MemberAvatar(name = ledger.member.name, photoData = ledger.member.photoData, size = 42.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ledger.member.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.deposit_entries, ledger.deposits.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = Formatters.formatCurrency(ledger.totalPaid),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SuccessEmerald
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = stringResource(R.string.toggle_deposit_history),
                            tint = TextSecondary,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            HorizontalDivider(color = OutlineSubtle)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(stringResource(R.string.deposit_history), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            if (ledger.deposits.isEmpty()) {
                                Text(stringResource(R.string.no_deposits_recorded_this_month), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            } else {
                                ledger.deposits.forEach { d ->
                                    Text(
                                        text = stringResource(R.string.deposit_on, Formatters.formatCurrency(d.amount), Formatters.formatShortDay(d.dateStr), if (!d.note.isNullOrBlank()) " (${d.note})" else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SuccessEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = stringResource(R.string.all_deposit_entries, data.activeMonthDeposits.size))
        }

        if (data.activeMonthDeposits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = stringResource(R.string.no_deposits_recorded),
                    description = stringResource(R.string.tap_add_deposit_to_log_member_funds_for, Formatters.formatMonthLabel(data.selectedMonthKey))
                )
            }
        } else {
            items(data.activeMonthDeposits, key = { it.id }) { dep ->
                CleanCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dep.memberName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.text_6, Formatters.formatShortDay(dep.dateStr), if (!dep.note.isNullOrBlank()) " • ${dep.note}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = Formatters.formatCurrency(dep.amount),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SuccessEmerald
                        )
                        if (data.isAuthorizedManager) {
                            IconButton(
                                onClick = { pendingDeleteId = dep.id },
                                modifier = Modifier.testTag("delete_deposit_${dep.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.delete_deposit), tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDeposit = data.activeMonthDeposits.firstOrNull { it.id == pendingDeleteId }
    if (pendingDeposit != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = NeutralWhite,
            title = { Text(stringResource(R.string.delete_deposit_2)) },
            text = {
                Text(
                    text = stringResource(R.string.deposited_by, Formatters.formatCurrency(pendingDeposit.amount)) +
                        "${pendingDeposit.memberName} on ${Formatters.formatShortDay(pendingDeposit.dateStr)} " +
                        "will be removed and the live meal rate recalculated. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDeposit(pendingDeposit.id)
                        pendingDeleteId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson),
                    modifier = Modifier.testTag("confirm_delete_deposit_button")
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showAddDialog && data.members.isNotEmpty()) {
        AddDepositDialog(
            members = data.members,
            defaultDateStr = data.selectedDateStr,
            monthKey = data.selectedMonthKey,
            onDismiss = { showAddDialog = false },
            onConfirm = { member, amount, dateStr, note ->
                onAddDeposit(member, amount, dateStr, note)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddDepositDialog(
    members: List<MessMember>,
    defaultDateStr: String,
    monthKey: String,
    onDismiss: () -> Unit,
    onConfirm: (MessMember, Double, String, String) -> Unit
) {
    var selectedMember by remember { mutableStateOf(members.first()) }
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(defaultDateStr) }
    var note by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text(stringResource(R.string.record_member_deposit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.select_member), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members, key = { it.uid }) { m ->
                        val selected = m.uid == selectedMember.uid
                        Surface(
                            onClick = { selectedMember = m },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) PrimaryCoralSoft else NeutralCanvas,
                            border = BorderStroke(1.dp, if (selected) PrimaryCoral else OutlineSubtle)
                        ) {
                            Text(
                                text = m.name,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PrimaryCoral else TextPrimary
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = Formatters.sanitizeAmountInput(it)
                        amountError = false
                    },
                    label = { Text(stringResource(R.string.deposit_amount)) },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deposit_amount_input")
                )
                if (amountError) {
                    Text(
                        text = stringResource(R.string.error_enter_valid_amount),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerCrimson
                    )
                }
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = {
                        dateStr = it
                        dateError = false
                    },
                    label = { Text(stringResource(R.string.date_yyyy_mm_dd)) },
                    isError = dateError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (dateError) {
                    Text(
                        text = stringResource(R.string.error_date_must_be_a_day_in_the_selected_month),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerCrimson
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                    val date = dateStr.trim()
                    amountError = amount <= 0.0 || amount > 1_000_000.0
                    dateError = !Formatters.isDateInMonth(date, monthKey)
                    if (!amountError && !dateError) {
                        onConfirm(selectedMember, amount, date, note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("confirm_add_deposit_button")
            ) {
                Text(stringResource(R.string.save_deposit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
