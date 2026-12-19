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
import com.example.R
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
import androidx.compose.ui.res.stringResource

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
    var submitted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        icon = {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = PrimaryCoral)
        },
        title = { Text(stringResource(R.string.send_low_balance_alert)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.this_alert_will_appear_immediately_on_every_member_s_dashboard_and_trigger_a_notification),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.alert_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.alert_message)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!submitted && title.isNotBlank() && message.isNotBlank()) {
                        submitted = true
                        onSendAlert(title.trim(), message.trim())
                        onDismiss()
                    }
                },
                enabled = !submitted && title.isNotBlank() && message.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("confirm_send_alert_button")
            ) {
                Text(stringResource(R.string.send_alert))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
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
        title = { Text(stringResource(R.string.transfer_management_admin)) },
        text = {
            if (eligibleMembers.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_other_registered_members_in_this_mess_yet_ask_roommates_to_join_via_the_invite_code_first),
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
                                    Text(stringResource(R.string.tap_to_assign_as_new_manager), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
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
        title = { Text(stringResource(R.string.allow_admin_transfer)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.you_are_transferring_full_mess_manager_admin_authority_to, targetMember.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.once_allowed_you_will_be_automatically_logged_out_of_the_admin_page_so_you_can_sign_back_in_via_user_login_your_previous_month_history_will_remain_saved),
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
                Text(stringResource(R.string.allow_log_out))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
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
    var submitted by remember { mutableStateOf(false) }
    val validDate = Formatters.isValidDateStr(dateStr.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text(stringResource(R.string.meal_on_off_request_abedon)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.your_meal_count_changes_only_after_the_mess_manager_approves_your_request),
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
                        Text(stringResource(R.string.turn_off), color = if (action == MealRequestAction.OFF) PrimaryCoral else TextSecondary)
                    }
                    OutlinedButton(
                        onClick = { action = MealRequestAction.ON },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(
                            if (action == MealRequestAction.ON) 2.dp else 1.dp,
                            if (action == MealRequestAction.ON) SuccessEmerald else OutlineSubtle
                        )
                    ) {
                        Text(stringResource(R.string.turn_on), color = if (action == MealRequestAction.ON) SuccessEmerald else TextSecondary)
                    }
                }
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it.take(10) },
                    label = { Text(stringResource(R.string.effective_date_yyyy_mm_dd)) },
                    isError = dateStr.isNotEmpty() && !validDate,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.reason_note_optional)) },
                    placeholder = { Text(stringResource(R.string.e_g_going_home_for_weekend)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!submitted && validDate) {
                        submitted = true
                        onSubmit(action, dateStr.trim(), reason.trim())
                        onDismiss()
                    }
                },
                enabled = !submitted && validDate,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("submit_meal_request_button")
            ) {
                Text(stringResource(R.string.submit_request))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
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
    var submitted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text(stringResource(R.string.rate, Formatters.formatMonthLabel(monthKey))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.share_your_rating_and_feedback_on_food_quality_and_monthly_management),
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
                                contentDescription = stringResource(R.string.stars, star),
                                tint = if (star <= rating) WarningAmber else TextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(300) },
                    label = { Text(stringResource(R.string.your_review)) },
                    placeholder = { Text(stringResource(R.string.great_food_and_transparent_accounts)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!submitted) {
                        submitted = true
                        onSubmit(rating, comment.trim())
                        onDismiss()
                    }
                },
                enabled = !submitted,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("submit_month_review_button")
            ) {
                Text(stringResource(R.string.submit_review))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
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
    SectionHeader(title = stringResource(R.string.all_months_history_archive))
    Spacer(modifier = Modifier.height(10.dp))

    if (allSummaries.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Default.History,
            title = stringResource(R.string.no_monthly_history_yet),
            description = stringResource(R.string.monthly_meal_counts_expenses_and_reports_will_appear_here_as_months_progress)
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
                                    text = stringResource(R.string.manager, summary.managerName),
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
                                    text = stringResource(R.string.meal_2, Formatters.formatRate(summary.mealRate)),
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
                                        text = stringResource(R.string.your_history_meals_paid, Formatters.formatMealCount(myLedger.totalMeals), Formatters.formatCurrency(myLedger.totalPaid)),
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
                                text = stringResource(R.string.member_reviews_avg, reviewsForSelectedMonth.size, String.format("%.1f", avg)),
                                style = MaterialTheme.typography.labelMedium,
                                color = WarningAmber
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            reviewsForSelectedMonth.take(3).forEach { rev ->
                                Text(
                                    text = stringResource(R.string.text, rev.memberName, rev.rating, rev.comment.ifBlank { "Rated ${rev.rating} stars" }),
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
                                Text(stringResource(R.string.view_export_pdf_text))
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
