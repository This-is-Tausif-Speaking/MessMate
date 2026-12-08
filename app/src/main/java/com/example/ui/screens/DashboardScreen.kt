package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MealRequestAction
import com.example.data.MealRequestStatus
import com.example.ui.MessDashboardData
import com.example.data.MessMember
import com.example.data.MonthlySummary
import com.example.data.TransactionItem
import com.example.ui.components.CleanCard
import com.example.ui.components.CurrentMonthBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MetricCard
import com.example.ui.components.MonthlyDailyMealMatrixCard
import com.example.ui.components.MonthlyReportPreviewDialog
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
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningSoft
import com.example.util.Formatters
import com.example.util.ReportExporter
import androidx.compose.ui.res.stringResource

@Composable
fun DashboardScreen(
    data: MessDashboardData,
    onOpenMenu: () -> Unit,
    onOpenMealSheet: () -> Unit,
    onReviewMealRequest: (com.example.data.MealRequest, Boolean) -> Unit,
    onSubmitMealRequest: (MealRequestAction, String, String) -> Unit,
    onSendLowBalanceAlert: (String, String) -> Unit,
    onPublishMonthlyReport: () -> Unit,
    onSubmitMonthReview: (String, Int, String) -> Unit,
    onAllowTransferAdmin: (MessMember) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val mess = data.mess ?: return
    val summary = data.activeMonthSummary ?: return

    var showAlertDialog by remember { mutableStateOf(false) }
    var showTransferPicker by remember { mutableStateOf(false) }
    var pendingTransferTarget by remember { mutableStateOf<MessMember?>(null) }
    var showMealRequestDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var reportDialogSummary by remember { mutableStateOf<MonthlySummary?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand, Menu Button & Invite Code Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("open_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mess.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = if (data.isAuthorizedManager) "Manager Portal" else "User Dashboard",
                            containerColor = if (data.isAuthorizedManager) SecondarySlateSoft else PrimaryCoralSoft,
                            contentColor = if (data.isAuthorizedManager) SecondarySlate else PrimaryCoral
                        )
                        val inviteCopiedMessage = stringResource(R.string.invite_code_copied, mess.inviteCode)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = NeutralWhite,
                            border = BorderStroke(1.dp, OutlineSubtle),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Invite Code", mess.inviteCode))
                                onShowMessage(inviteCopiedMessage)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.code, mess.inviteCode),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.copy_invite_code), modifier = Modifier.size(12.dp), tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Current Month & Manager Banner (no back/forward scroll arrows)
        item {
            CurrentMonthBanner(
                monthKey = summary.monthKey,
                managerName = summary.managerName
            )
        }

        // Latest Low-Balance Alert Banner (visible to all, especially Users)
        val latestAlert = data.alerts.firstOrNull { it.monthKey == data.selectedMonthKey }
        if (latestAlert != null) {
            item {
                CleanCard(
                    containerColor = PrimaryCoralSoft,
                    borderColor = PrimaryCoral
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = stringResource(R.string.low_balance_alert),
                            tint = PrimaryCoral,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = latestAlert.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = DangerCrimson
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = latestAlert.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.from_manager, latestAlert.sentByName),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (data.isAuthorizedManager) {
            // ================= MANAGER PORTAL (NO SEPARATE USER PROFILE VIEW) =================
            item {
                ManagerHeroCard(summary = summary, memberCount = data.members.size)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = stringResource(R.string.total_deposits),
                        value = Formatters.formatCurrency(summary.totalDeposits),
                        subtitle = stringResource(R.string.entries, data.activeMonthDeposits.size),
                        accentColor = SecondarySlate,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = stringResource(R.string.shopping_cost),
                        value = Formatters.formatCurrency(summary.totalShoppingCost),
                        subtitle = stringResource(R.string.bazaar_logs, data.activeMonthShopping.size),
                        accentColor = PrimaryCoral,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Manager Quick Control Actions
            item {
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.manager_controls), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ManagerActionButton(
                                icon = Icons.Default.Campaign,
                                label = stringResource(R.string.low_balance_nalert),
                                containerColor = PrimaryCoralSoft,
                                contentColor = PrimaryCoral,
                                onClick = { showAlertDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_low_balance_alert_button")
                            )
                            ManagerActionButton(
                                icon = Icons.Default.Publish,
                                label = if (summary.publishedReport != null) "Re-Publish\nReport" else "Publish\nMonth",
                                containerColor = SuccessSoft,
                                contentColor = SuccessEmerald,
                                onClick = onPublishMonthlyReport,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("publish_month_report_button")
                            )
                            ManagerActionButton(
                                icon = Icons.Default.SwapHoriz,
                                label = stringResource(R.string.transfer_nadmin),
                                containerColor = SecondarySlateSoft,
                                contentColor = SecondarySlate,
                                onClick = { showTransferPicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_transfer_admin_button")
                            )
                        }
                        OutlinedButton(
                            onClick = { reportDialogSummary = summary },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_report_export_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.generate_export_monthly_pdf_text_report))
                        }
                    }
                }
            }

            // Pending Meal ON/OFF Requests Queue
            item {
                SectionHeader(title = stringResource(R.string.pending_meal_on_off_requests, data.pendingMealRequests.size))
                Spacer(modifier = Modifier.height(8.dp))
                if (data.pendingMealRequests.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Fastfood,
                        title = stringResource(R.string.no_pending_requests),
                        description = stringResource(R.string.when_members_apply_from_their_dashboard_to_turn_meals_on_or_off_they_appear_here_for_your_approval)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.pendingMealRequests.forEach { req ->
                            CleanCard(borderColor = WarningAmber) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.requests_meal, req.memberName, req.requestedAction),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        StatusPill(
                                            text = req.effectiveDateStr,
                                            containerColor = WarningSoft,
                                            contentColor = WarningAmber
                                        )
                                    }
                                    if (!req.reason.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.text_2, req.reason),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onReviewMealRequest(req, false) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("reject_request_${req.id}"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, tint = DangerCrimson, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.reject), color = DangerCrimson)
                                        }
                                        Button(
                                            onClick = { onReviewMealRequest(req, true) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("approve_request_${req.id}"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SuccessEmerald)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.approve))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Admin Panel Monthly Daily Meal Sheet Matrix (1..28/29/30/31 + Per-User Total)
            item {
                MonthlyDailyMealMatrixCard(
                    monthKey = data.selectedMonthKey,
                    selectedDateStr = data.selectedDateStr,
                    summary = summary,
                    meals = data.activeMonthMeals,
                    onOpenMealSheet = onOpenMealSheet
                )
            }

            // Live Mess Members Roster (Avatar & Name only)
            item {
                SectionHeader(title = stringResource(R.string.live_mess_members, data.members.size))
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.memberLedgers.forEach { ledger ->
                        CleanCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(
                                    name = ledger.member.name,
                                    photoData = ledger.member.photoData,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = ledger.member.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // ================= USER DASHBOARD (TOTAL DEPOSIT + PAYMENT LOG + ABEDON + PUBLISHED STATEMENT) =================
            val myLedger = summary.memberLedgers.firstOrNull { it.member.uid == data.currentUserId }
            val myPaid = myLedger?.totalPaid ?: 0.0
            val myMeals = myLedger?.totalMeals ?: 0.0
            val myMealActive = data.currentMemberMealActive

            item {
                UserHeroPersonalCard(
                    name = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member",
                    photoData = data.currentMember?.photoData ?: data.userProfile?.photoData.orEmpty(),
                    totalPaid = myPaid,
                    totalMeals = myMeals,
                    mealRate = summary.mealRate
                )
            }

            // Meal ON/OFF Status & Request (Abedon)
            item {
                val myRequests = data.allMealRequests.filter { it.requesterUid == data.currentUserId }
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(stringResource(R.string.my_meal_status), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = stringResource(R.string.meal_changes_take_effect_once_approved_by_manager),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(
                                text = stringResource(if (myMealActive) R.string.meals_on else R.string.meals_off),
                                containerColor = if (myMealActive) SuccessSoft else DangerSoft,
                                contentColor = if (myMealActive) SuccessEmerald else DangerCrimson
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { showMealRequestDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_meal_request_dialog_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                        ) {
                            Text(
                                text = stringResource(
                                    if (myMealActive) R.string.request_meal_off_on_abedon
                                    else R.string.request_meal_on_off_abedon
                                )
                            )
                        }

                        if (myRequests.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = OutlineSubtle)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(stringResource(R.string.my_applications), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            myRequests.take(3).forEach { req ->
                                val (bg, fg) = when (req.statusEnum) {
                                    MealRequestStatus.APPROVED -> SuccessSoft to SuccessEmerald
                                    MealRequestStatus.REJECTED -> DangerSoft to DangerCrimson
                                    MealRequestStatus.PENDING -> WarningSoft to WarningAmber
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.meal_3, req.requestedAction, req.effectiveDateStr),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary
                                    )
                                    StatusPill(text = req.status, containerColor = bg, contentColor = fg)
                                }
                            }
                        }
                    }
                }
            }

            // Published Month-End Statement + Rating & Review
            val published = summary.publishedReport
            if (published != null) {
                item {
                    val myPublished = published.memberSummaries.firstOrNull { it.uid == data.currentUserId }
                    val myReview = data.activeMonthReviews.firstOrNull { it.reviewerUid == data.currentUserId }
                    CleanCard(borderColor = SuccessEmerald) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.published_month_end_details),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                StatusPill(
                                    text = stringResource(R.string.official),
                                    containerColor = SuccessSoft,
                                    contentColor = SuccessEmerald
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.meal_rate_total_mess_meals, Formatters.formatRate(published.mealRate), Formatters.formatMealCount(published.totalMeals)),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (myPublished != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MiniStat("Total Paid", Formatters.formatCurrency(myPublished.paid))
                                    MiniStat("Meals", Formatters.formatMealCount(myPublished.meals))
                                    MiniStat("Khoroch", Formatters.formatCurrency(myPublished.cost))
                                    MiniStat(
                                        label = if (myPublished.net >= 0) "Pabe" else "Dibe",
                                        value = Formatters.formatCurrency(kotlin.math.abs(myPublished.net)),
                                        valueColor = if (myPublished.net >= 0) SuccessEmerald else DangerCrimson
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { reportDialogSummary = summary },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(stringResource(R.string.pdf_share))
                                }
                                Button(
                                    onClick = { showReviewDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_rate_review_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = SecondarySlate)
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (myReview == null) "Rate & Review" else "Edit Review (${myReview.rating}★)")
                                }
                            }
                        }
                    }
                }
            }

            // My Payment History (When & How Much Paid)
            item {
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.my_payment_history), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.total_2, Formatters.formatCurrency(myPaid)),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall,
                                color = PrimaryCoral
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val myDeposits = myLedger?.deposits.orEmpty()
                        if (myDeposits.isEmpty()) {
                            Text(
                                text = stringResource(R.string.no_payments_recorded_for_you_in_yet, Formatters.formatMonthLabel(data.selectedMonthKey)),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            myDeposits.forEach { dep ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(Formatters.formatShortDay(dep.dateStr), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        if (!dep.note.isNullOrBlank()) {
                                            Text(dep.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                    Text(
                                        text = Formatters.formatCurrency(dep.amount),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SuccessEmerald
                                    )
                                }
                                HorizontalDivider(color = OutlineSubtle)
                            }
                        }
                    }
                }
            }

        }

        // Recent Transactions (Manager only; removed from User Dashboard)
        if (data.isAuthorizedManager) {
            item {
                SectionHeader(title = stringResource(R.string.recent_transactions))
                Spacer(modifier = Modifier.height(8.dp))
                if (data.activeMonthTransactions.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = stringResource(R.string.no_transactions_yet),
                        description = stringResource(R.string.deposits_and_shared_shopping_entries_for_will_appear_here, Formatters.formatMonthLabel(data.selectedMonthKey))
                    )
                } else {
                    CleanCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            data.activeMonthTransactions.take(6).forEachIndexed { idx, tx ->
                                when (tx) {
                                    is TransactionItem.DepositTx -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(stringResource(R.string.deposit_2, tx.entry.memberName), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                Text(Formatters.formatShortDay(tx.entry.dateStr), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                            Text(
                                                text = stringResource(R.string.text_3, Formatters.formatCurrency(tx.entry.amount)),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SuccessEmerald
                                            )
                                        }
                                    }
                                    is TransactionItem.ShoppingTx -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(stringResource(R.string.bazaar, tx.entry.title), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                Text(stringResource(R.string.text_4, tx.entry.buyerName, Formatters.formatShortDay(tx.entry.dateStr)), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                            Text(
                                                text = stringResource(R.string.text_5, Formatters.formatCurrency(tx.entry.amount)),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                color = PrimaryCoral
                                            )
                                        }
                                    }
                                }
                                if (idx < data.activeMonthTransactions.take(6).lastIndex) {
                                    HorizontalDivider(color = OutlineSubtle)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS ---

    if (showAlertDialog) {
        LowBalanceAlertDialog(
            remainingBalance = summary.remainingMessBalance,
            onDismiss = { showAlertDialog = false },
            onSendAlert = onSendLowBalanceAlert
        )
    }

    if (showTransferPicker) {
        TransferAdminPickerDialog(
            members = data.members,
            currentManagerUid = mess.activeManagerUid,
            onDismiss = { showTransferPicker = false },
            onSelectTarget = { target ->
                showTransferPicker = false
                pendingTransferTarget = target
            }
        )
    }

    pendingTransferTarget?.let { target ->
        TransferAdminConfirmDialog(
            targetMember = target,
            onDismiss = { pendingTransferTarget = null },
            onAllowTransfer = {
                pendingTransferTarget = null
                onAllowTransferAdmin(target)
            }
        )
    }

    if (showMealRequestDialog) {
        MealRequestDialog(
            currentlyActive = data.currentMemberMealActive,
            defaultDateStr = data.selectedDateStr,
            onDismiss = { showMealRequestDialog = false },
            onSubmit = onSubmitMealRequest
        )
    }

    if (showReviewDialog) {
        val myExisting = data.activeMonthReviews.firstOrNull { it.reviewerUid == data.currentUserId }
        ReviewMonthDialog(
            monthKey = data.selectedMonthKey,
            existingRating = myExisting?.rating ?: 5,
            existingComment = myExisting?.comment.orEmpty(),
            onDismiss = { showReviewDialog = false },
            onSubmit = { rating, comment ->
                onSubmitMonthReview(data.selectedMonthKey, rating, comment)
            }
        )
    }

    reportDialogSummary?.let { repSummary ->
        val pdfFailedMessage = stringResource(R.string.failed_to_generate_pdf_report)
        val exportScope = rememberCoroutineScope()
        MonthlyReportPreviewDialog(
            messName = mess.name,
            summary = repSummary,
            onDismiss = { reportDialogSummary = null },
            onExportPdf = {
                exportScope.launch {
                    val res = withContext(Dispatchers.IO) {
                        ReportExporter.exportAndSharePdf(context, mess.name, repSummary)
                    }
                    if (res.isFailure) {
                        onShowMessage(pdfFailedMessage)
                    }
                }
            },
            onShareText = {
                ReportExporter.shareTextSummary(context, mess.name, repSummary)
            }
        )
    }
}

@Composable
private fun ManagerHeroCard(summary: MonthlySummary, memberCount: Int) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SecondarySlate,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.remaining_mess_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFCBD5E1)
                )
                StatusPill(
                    text = stringResource(R.string.members, memberCount),
                    containerColor = Color(0xFF4F6272),
                    contentColor = NeutralWhite
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = Formatters.formatCurrency(summary.remainingMessBalance),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = if (summary.remainingMessBalance >= 0) NeutralWhite else PrimaryCoral
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF313F4B), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(stringResource(R.string.live_meal_rate), style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                    Text(
                        text = stringResource(R.string.meal_4, Formatters.formatRate(summary.mealRate)),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = PrimaryCoral
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.total_meals), style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                    Text(
                        text = Formatters.formatMealCount(summary.totalMeals),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = NeutralWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun UserHeroPersonalCard(
    name: String,
    photoData: String,
    totalPaid: Double,
    totalMeals: Double,
    mealRate: Double
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SecondarySlate,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MemberAvatar(name = name, photoData = photoData, size = 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, color = NeutralWhite)
                    Text(
                        text = stringResource(R.string.personal_member_account),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.total_deposit),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFCBD5E1)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = Formatters.formatCurrency(totalPaid),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = NeutralWhite
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF313F4B), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniStat("My Meals", Formatters.formatMealCount(totalMeals), PrimaryCoral, Color(0xFFCBD5E1))
                MiniStat("Live Meal Rate", "${Formatters.formatRate(mealRate)}/meal", NeutralWhite, Color(0xFFCBD5E1))
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    labelColor: Color = TextSecondary
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = labelColor)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
    }
}

@Composable
private fun ManagerActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 13.sp
            )
        }
    }
}
