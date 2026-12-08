package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MonthlySummary
import com.example.ui.MessDashboardData
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyReportPreviewDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import com.example.util.ReportExporter
import androidx.compose.ui.res.stringResource

@Composable
fun HistoryScreen(
    data: MessDashboardData,
    isLoadingHistory: Boolean,
    onLoadEarlierMonths: () -> Unit,
    onOpenMenu: () -> Unit,
    onBackToDashboard: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val messName = data.mess?.name ?: "MessMate"
    var selectedSummaryForTables by remember { mutableStateOf<MonthlySummary?>(null) }

    // Only the selected month is kept on a live listener, so pull earlier months once on open.
    LaunchedEffect(data.mess?.id) {
        onLoadEarlierMonths()
    }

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("history_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.monthly_history),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.summary_3_table_breakdown_for_every_month),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onBackToDashboard,
                    modifier = Modifier.testTag("history_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_to_dashboard), tint = SecondarySlate)
                }
            }
        }

        if (data.allMonthSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.no_monthly_history_yet),
                    description = stringResource(R.string.monthly_meal_counts_deposits_shopping_costs_and_settlements_will_appear_here)
                )
            }
        } else {
            items(data.allMonthSummaries, key = { it.monthKey }) { summary ->
                val myLedger = summary.memberLedgers.firstOrNull { it.member.uid == data.currentUserId }
                CleanCard(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { selectedSummaryForTables = summary }
                        .testTag("history_month_card_${summary.monthKey}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = Formatters.formatMonthLabel(summary.monthKey),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.manager, summary.managerName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrimaryCoral
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (summary.publishedReport != null) {
                                    StatusPill(
                                        text = stringResource(if (summary.isFromLocalCache) R.string.cached else R.string.published),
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

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HistoryMetric(stringResource(R.string.deposits), Formatters.formatCurrency(summary.totalDeposits))
                            HistoryMetric(stringResource(R.string.shopping), Formatters.formatCurrency(summary.totalShoppingCost))
                            HistoryMetric(stringResource(R.string.meals), Formatters.formatMealCount(summary.totalMeals))
                            HistoryMetric(stringResource(R.string.balance), Formatters.formatCurrency(summary.remainingMessBalance))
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
                                        text = stringResource(R.string.you_meals_given_khoroch, Formatters.formatMealCount(myLedger.totalMeals), Formatters.formatCurrency(myLedger.totalPaid), Formatters.formatCurrency(myLedger.mealCost)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (netPositive) R.string.pabe_amount else R.string.dibe_amount,
                                            Formatters.formatCurrency(if (netPositive) myLedger.netBalance else -myLedger.netBalance)
                                        ),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (netPositive) SuccessEmerald else DangerCrimson
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { selectedSummaryForTables = summary },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("history_open_tables_${summary.monthKey}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SecondarySlate)
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.view_3_table_report_export))
                        }
                    }
                }
            }
        }

        if (isLoadingHistory) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryCoral
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.loading_earlier_months),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    selectedSummaryForTables?.let { repSummary ->
        val pdfFailedMessage = stringResource(R.string.failed_to_generate_pdf_report)
        val exportScope = rememberCoroutineScope()
        MonthlyReportPreviewDialog(
            messName = messName,
            summary = repSummary,
            onDismiss = { selectedSummaryForTables = null },
            onExportPdf = {
                exportScope.launch {
                    val res = withContext(Dispatchers.IO) {
                        ReportExporter.exportAndSharePdf(context, messName, repSummary)
                    }
                    if (res.isFailure) {
                        onShowMessage(pdfFailedMessage)
                    }
                }
            },
            onShareText = {
                ReportExporter.shareTextSummary(context, messName, repSummary)
            }
        )
    }
}

@Composable
private fun HistoryMetric(label: String, value: String) {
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
