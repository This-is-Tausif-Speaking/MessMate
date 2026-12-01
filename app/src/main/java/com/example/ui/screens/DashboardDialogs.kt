package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MealRequestAction
import com.example.data.MessMember
import com.example.data.MonthReview
import com.example.data.MonthlySummary
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

@Composable
fun LowBalanceAlertDialog(
    remainingBalance: Double,
    onDismiss: () -> Unit,
    onSendAlert: (title: String, message: String) -> Unit
) {
    var title by remember { mutableStateOf("Low Mess Balance Alert") }
    var message by remember {
        mutableStateOf(
            "Mess balance is running low (${Formatters.formatCurrency(remainingBalance)} remaining). Please submit your deposit soon."
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        icon = {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = PrimaryCoral)
        },
        title = { Text("Send Low Balance Alert") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This alert will appear immediately on every member's dashboard and trigger a notification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Alert Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Alert Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && message.isNotBlank()) {
                        onSendAlert(title, message)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("confirm_send_alert_button")
            ) {
                Text("Send Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TransferAdminPickerDialog(
    members: List<MessMember>,
    currentManagerUid: String,
    onDismiss: () -> Unit,
    onSelectTarget: (MessMember) -> Unit
) {
    val eligibleMembers = members.filter { it.uid != currentManagerUid }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = SecondarySlate) },
        title = { Text("Transfer Management / Admin") },
        text = {
            if (eligibleMembers.isEmpty()) {
                Text(
                    text = "No other registered members in this mess yet. Ask roommates to join via the Invite Code first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(eligibleMembers, key = { it.uid }) { member ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTarget(member) }
                                .testTag("transfer_target_${member.uid}"),
                            shape = RoundedCornerShape(12.dp),
                            color = NeutralCanvas,
                            border = BorderStroke(1.dp, OutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(name = member.name, photoData = member.photoData, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("Tap to assign as new Manager", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun TransferAdminConfirmDialog(
    targetMember: MessMember,
    onDismiss: () -> Unit,
    onAllowTransfer: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = PrimaryCoral) },
        title = { Text("Allow Admin Transfer?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "You are transferring full Mess Manager / Admin authority to ${targetMember.name}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Once allowed, you will be automatically logged out of the Admin page so you can sign back in via User Login. Your previous month history will remain saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAllowTransfer,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("allow_admin_transfer_button")
            ) {
                Text("Allow & Log Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun MealRequestDialog(
    currentlyActive: Boolean,
    defaultDateStr: String,
    onDismiss: () -> Unit,
    onSubmit: (action: MealRequestAction, effectiveDateStr: String, reason: String) -> Unit
) {
    var action by remember {
        mutableStateOf(if (currentlyActive) MealRequestAction.OFF else MealRequestAction.ON)
    }
    var dateStr by remember { mutableStateOf(defaultDateStr) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text("Meal ON / OFF Request (Abedon)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Your meal count changes only after the Mess Manager approves your request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { action = MealRequestAction.OFF },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(
                            if (action == MealRequestAction.OFF) 2.dp else 1.dp,
                            if (action == MealRequestAction.OFF) PrimaryCoral else OutlineSubtle
                        )
                    ) {
                        Text("Turn OFF", color = if (action == MealRequestAction.OFF) PrimaryCoral else TextSecondary)
                    }
                    OutlinedButton(
                        onClick = { action = MealRequestAction.ON },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(
                            if (action == MealRequestAction.ON) 2.dp else 1.dp,
                            if (action == MealRequestAction.ON) SuccessEmerald else OutlineSubtle
                        )
                    ) {
                        Text("Turn ON", color = if (action == MealRequestAction.ON) SuccessEmerald else TextSecondary)
                    }
                }
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Effective Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Note (optional)") },
                    placeholder = { Text("e.g., Going home for weekend") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validDate = dateStr.trim().matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))
                    if (validDate) {
                        onSubmit(action, dateStr.trim(), reason)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("submit_meal_request_button")
            ) {
                Text("Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReviewMonthDialog(
    monthKey: String,
    existingRating: Int,
    existingComment: String,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String) -> Unit
) {
    var rating by remember { mutableIntStateOf(existingRating.coerceIn(1, 5)) }
    var comment by remember { mutableStateOf(existingComment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text("Rate ${Formatters.formatMonthLabel(monthKey)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Share your rating and feedback on food quality and monthly management.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star stars",
                                tint = if (star <= rating) WarningAmber else TextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(300) },
                    label = { Text("Your Review") },
                    placeholder = { Text("Great food and transparent accounts!") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(rating, comment)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("submit_month_review_button")
            ) {
                Text("Submit Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AllMonthsHistorySection(
    allSummaries: List<MonthlySummary>,
    currentUserId: String,
    selectedMonthKey: String,
    reviewsForSelectedMonth: List<MonthReview>,
    onSelectMonth: (String) -> Unit,
    onOpenReportDialog: (MonthlySummary) -> Unit
) {
    SectionHeader(title = "All-Months History Archive")
    Spacer(modifier = Modifier.height(10.dp))

    if (allSummaries.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Default.History,
            title = "No Monthly History Yet",
            description = "Monthly meal counts, expenses, and reports will appear here as months progress."
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            allSummaries.forEach { summary ->
                val isSelected = summary.monthKey == selectedMonthKey
                val myLedger = summary.memberLedgers.firstOrNull { it.member.uid == currentUserId }
                CleanCard(
                    borderColor = if (isSelected) PrimaryCoral else OutlineSubtle,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectMonth(summary.monthKey) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = Formatters.formatMonthLabel(summary.monthKey),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Manager: ${summary.managerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (summary.publishedReport != null) {
                                    StatusPill(
                                        text = if (summary.isFromLocalCache) "Cached" else "Published",
                                        containerColor = SuccessSoft,
                                        contentColor = SuccessEmerald
                                    )
                                }
                                StatusPill(
                                    text = "${Formatters.formatRate(summary.mealRate)}/meal",
                                    containerColor = SecondarySlateSoft,
                                    contentColor = SecondarySlate
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HistoryStat("Deposits", Formatters.formatCurrency(summary.totalDeposits))
                            HistoryStat("Shopping", Formatters.formatCurrency(summary.totalShoppingCost))
                            HistoryStat("Meals", Formatters.formatMealCount(summary.totalMeals))
                        }

                        if (myLedger != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val netPositive = myLedger.netBalance >= 0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NeutralCanvas
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your History: ${Formatters.formatMealCount(myLedger.totalMeals)} meals • Paid ${Formatters.formatCurrency(myLedger.totalPaid)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (netPositive) {
                                            "Pabe ${Formatters.formatCurrency(myLedger.netBalance)}"
                                        } else {
                                            "Dibe ${Formatters.formatCurrency(-myLedger.netBalance)}"
                                        },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (netPositive) SuccessEmerald else DangerCrimson
                                    )
                                }
                            }
                        }

                        if (isSelected && reviewsForSelectedMonth.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val avg = reviewsForSelectedMonth.map { it.rating }.average()
                            Text(
                                text = "Member Reviews (${reviewsForSelectedMonth.size}) • Avg ${String.format("%.1f", avg)} ★",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarningAmber
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            reviewsForSelectedMonth.take(3).forEach { rev ->
                                Text(
                                    text = "• ${rev.memberName} (${rev.rating}★): ${rev.comment.ifBlank { "Rated ${rev.rating} stars" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { onOpenReportDialog(summary) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("View & Export PDF/Text")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStat(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
    }
}
