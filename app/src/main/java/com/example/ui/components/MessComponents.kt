package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.DailyMealEntry
import com.example.data.MemberMonthlyLedger
import com.example.data.MessMember
import com.example.data.MonthlySummary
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
import com.example.util.Formatters
import com.example.util.ImageUtils

@Composable
fun MemberAvatar(
    name: String,
    photoData: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(photoData) {
        ImageUtils.decodeBase64ToImageBitmap(photoData)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SecondarySlateSoft)
            .border(1.dp, OutlineSubtle, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "$name avatar",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop
                )
            }
            photoData.startsWith("http") -> {
                AsyncImage(
                    model = photoData,
                    contentDescription = "$name avatar",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                val initials = name.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "M" }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    color = SecondarySlate,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CleanCard(
    modifier: Modifier = Modifier,
    containerColor: Color = NeutralWhite,
    borderColor: Color = OutlineSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color = SecondarySlate,
    modifier: Modifier = Modifier
) {
    CleanCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun CurrentMonthBanner(
    monthKey: String,
    managerName: String,
    modifier: Modifier = Modifier
) {
    CleanCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = Formatters.formatMonthLabel(monthKey),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Manager: $managerName",
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryCoral
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryCoral,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    CleanCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(PrimaryCoralSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = PrimaryCoral,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun MonthlyReportPreviewDialog(
    messName: String,
    summary: MonthlySummary,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onShareText: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = NeutralWhite
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Formatters.formatMonthLabel(summary.monthKey),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "$messName • Manager: ${summary.managerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close report")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SecondarySlate
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReportStatCol("Deposits", Formatters.formatCurrency(summary.totalDeposits))
                        ReportStatCol("Shopping", Formatters.formatCurrency(summary.totalShoppingCost))
                        ReportStatCol("Meals", Formatters.formatMealCount(summary.totalMeals))
                        ReportStatCol("Rate", Formatters.formatRate(summary.mealRate))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MonthlyReportTablesContent(summary = summary)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = OutlineSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareText,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_text_report_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Text Summary")
                    }
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_report_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyReportTablesContent(summary: MonthlySummary) {
    // 1. TABLE 1: MEAL COUNT HISAB
    ReportTableCard(title = "1. Meal Count Table") {
        TableHeaderRow(
            listOf(
                TableCol("Member", 1.5f, TextAlign.Start),
                TableCol("Reg", 0.7f, TextAlign.End),
                TableCol("Guest", 0.7f, TextAlign.End),
                TableCol("Total", 0.8f, TextAlign.End)
            )
        )
        summary.memberLedgers.forEach { ledger ->
            TableDataRow(
                cells = listOf(
                    TableCell(ledger.member.name, 1.5f, TextAlign.Start, TextPrimary, FontWeight.Medium),
                    TableCell(Formatters.formatMealCount(ledger.regularMeals), 0.7f, TextAlign.End, TextSecondary),
                    TableCell(Formatters.formatMealCount(ledger.guestMeals), 0.7f, TextAlign.End, TextSecondary),
                    TableCell(Formatters.formatMealCount(ledger.totalMeals), 0.8f, TextAlign.End, SecondarySlate, FontWeight.SemiBold)
                )
            )
        }
        TableTotalRow(
            cells = listOf(
                TableCell("Total", 1.5f, TextAlign.Start, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatMealCount(summary.memberLedgers.sumOf { it.regularMeals }), 0.7f, TextAlign.End, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatMealCount(summary.memberLedgers.sumOf { it.guestMeals }), 0.7f, TextAlign.End, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatMealCount(summary.totalMeals), 0.8f, TextAlign.End, PrimaryCoral, FontWeight.Bold)
            )
        )
    }

    // 2. TABLE 2: DEPOSIT HISAB
    ReportTableCard(title = "2. Deposit Table") {
        TableHeaderRow(
            listOf(
                TableCol("Member", 1.3f, TextAlign.Start),
                TableCol("Entries / Dates", 1.5f, TextAlign.Start),
                TableCol("Deposit", 1.0f, TextAlign.End)
            )
        )
        summary.memberLedgers.forEach { ledger ->
            val datesDesc = when {
                ledger.deposits.isNotEmpty() -> {
                    val firstTwo = ledger.deposits.take(2).joinToString(", ") { Formatters.formatShortDay(it.dateStr) }
                    val extra = if (ledger.deposits.size > 2) " +${ledger.deposits.size - 2}" else ""
                    "${ledger.deposits.size}x ($firstTwo$extra)"
                }
                ledger.totalPaid > 0.0 -> "Published"
                else -> "None"
            }
            TableDataRow(
                cells = listOf(
                    TableCell(ledger.member.name, 1.3f, TextAlign.Start, TextPrimary, FontWeight.Medium),
                    TableCell(datesDesc, 1.5f, TextAlign.Start, TextSecondary),
                    TableCell(Formatters.formatCurrency(ledger.totalPaid), 1.0f, TextAlign.End, SuccessEmerald, FontWeight.SemiBold)
                )
            )
        }
        TableTotalRow(
            cells = listOf(
                TableCell("Total Deposits", 2.8f, TextAlign.Start, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatCurrency(summary.totalDeposits), 1.0f, TextAlign.End, SuccessEmerald, FontWeight.Bold)
            )
        )
    }

    // 3. TABLE 3: SETTLEMENT TABLE (TOTAL GIVEN, TOTAL KHOROCH & PABE / DIBE)
    ReportTableCard(title = "3. Settlement Table (Pabe / Dibe)") {
        TableHeaderRow(
            listOf(
                TableCol("Member", 1.2f, TextAlign.Start),
                TableCol("Given", 0.85f, TextAlign.End),
                TableCol("Khoroch", 0.9f, TextAlign.End),
                TableCol("Pabe / Dibe", 1.15f, TextAlign.End)
            )
        )
        summary.memberLedgers.forEach { ledger ->
            val isPositive = ledger.netBalance >= 0
            val netLabel = if (isPositive) {
                "+${Formatters.formatCurrency(ledger.netBalance)}"
            } else {
                "-${Formatters.formatCurrency(-ledger.netBalance)}"
            }
            TableDataRow(
                cells = listOf(
                    TableCell(ledger.member.name, 1.2f, TextAlign.Start, TextPrimary, FontWeight.Medium),
                    TableCell(Formatters.formatCurrency(ledger.totalPaid), 0.85f, TextAlign.End, TextPrimary),
                    TableCell(Formatters.formatCurrency(ledger.mealCost), 0.9f, TextAlign.End, TextSecondary),
                    TableCell(
                        netLabel,
                        1.15f,
                        TextAlign.End,
                        if (isPositive) SuccessEmerald else DangerCrimson,
                        FontWeight.Bold
                    )
                )
            )
        }
        val totalCost = summary.memberLedgers.sumOf { it.mealCost }
        TableTotalRow(
            cells = listOf(
                TableCell("Total", 1.2f, TextAlign.Start, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatCurrency(summary.totalDeposits), 0.85f, TextAlign.End, TextPrimary, FontWeight.Bold),
                TableCell(Formatters.formatCurrency(totalCost), 0.9f, TextAlign.End, PrimaryCoral, FontWeight.Bold),
                TableCell(Formatters.formatCurrency(summary.remainingMessBalance), 1.15f, TextAlign.End, SecondarySlate, FontWeight.Bold)
            )
        )
    }
}

private data class TableCol(
    val label: String,
    val weight: Float,
    val align: TextAlign
)

private data class TableCell(
    val text: String,
    val weight: Float,
    val align: TextAlign,
    val color: Color,
    val fontWeight: FontWeight = FontWeight.Normal
)

@Composable
private fun ReportTableCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = SecondarySlate,
            fontWeight = FontWeight.Bold
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeutralWhite,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun TableHeaderRow(cols: List<TableCol>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SecondarySlateSoft)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cols.forEach { col ->
            Text(
                text = col.label,
                modifier = Modifier.weight(col.weight),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = SecondarySlate,
                textAlign = col.align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    HorizontalDivider(color = OutlineSubtle)
}

@Composable
private fun TableDataRow(cells: List<TableCell>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cells.forEach { cell ->
            Text(
                text = cell.text,
                modifier = Modifier.weight(cell.weight),
                fontSize = 11.5.sp,
                fontFamily = if (cell.align == TextAlign.End) JetBrainsMonoFontFamily else null,
                fontWeight = cell.fontWeight,
                color = cell.color,
                textAlign = cell.align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    HorizontalDivider(color = OutlineSubtle)
}

@Composable
private fun TableTotalRow(cells: List<TableCell>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NeutralCanvas)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cells.forEach { cell ->
            Text(
                text = cell.text,
                modifier = Modifier.weight(cell.weight),
                fontSize = 11.5.sp,
                fontFamily = if (cell.align == TextAlign.End) JetBrainsMonoFontFamily else null,
                fontWeight = cell.fontWeight,
                color = cell.color,
                textAlign = cell.align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportStatCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = NeutralWhite
        )
    }
}

@Composable
fun DailyMealMemberControlCard(
    ledger: MemberMonthlyLedger,
    isManagerRow: Boolean,
    canEdit: Boolean,
    currentRegular: Double,
    currentGuest: Double,
    onUpdateMeal: (member: MessMember, regularMeals: Double, guestMeals: Double) -> Unit
) {
    val member = ledger.member
    CleanCard {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MemberAvatar(name = member.name, photoData = member.photoData, size = 42.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isManagerRow) "${member.name} (Manager)" else member.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            text = if (member.mealActive) "ON" else "OFF",
                            containerColor = if (member.mealActive) SuccessSoft else DangerSoft,
                            contentColor = if (member.mealActive) SuccessEmerald else DangerCrimson
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text("Meal", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = Formatters.formatMealCount(currentRegular + currentGuest),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = PrimaryCoral
                    )
                }
            }

            if (canEdit) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = OutlineSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Regular",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        MealStepButton(
                            label = "-1",
                            onClick = {
                                onUpdateMeal(member, (currentRegular - 1.0).coerceAtLeast(0.0), currentGuest)
                            }
                        )
                        MealStepButton(
                            label = "-0.5",
                            onClick = {
                                onUpdateMeal(member, (currentRegular - 0.5).coerceAtLeast(0.0), currentGuest)
                            }
                        )
                        Text(
                            text = Formatters.formatMealCount(currentRegular),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 3.dp)
                        )
                        MealStepButton(
                            label = "+0.5",
                            isPositive = true,
                            onClick = {
                                onUpdateMeal(member, (currentRegular + 0.5).coerceAtMost(20.0), currentGuest)
                            }
                        )
                        MealStepButton(
                            label = "+1",
                            isPositive = true,
                            onClick = {
                                onUpdateMeal(member, (currentRegular + 1.0).coerceAtMost(20.0), currentGuest)
                            },
                            modifier = Modifier.testTag("add_full_meal_${member.uid}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Group, contentDescription = null, tint = SecondarySlate, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guest Meals", style = MaterialTheme.typography.labelLarge, color = SecondarySlate)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                onUpdateMeal(member, currentRegular, (currentGuest - 1.0).coerceAtLeast(0.0))
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease guest meal")
                        }
                        Text(
                            text = Formatters.formatMealCount(currentGuest),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SecondarySlate,
                            maxLines = 1,
                            softWrap = false
                        )
                        IconButton(
                            onClick = {
                                onUpdateMeal(member, currentRegular, (currentGuest + 1.0).coerceAtMost(50.0))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_guest_meal_${member.uid}")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add guest meal", tint = PrimaryCoral)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealStepButton(
    label: String,
    isPositive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (isPositive) PrimaryCoralSoft else NeutralCanvas,
        border = BorderStroke(1.dp, if (isPositive) PrimaryCoral else OutlineSubtle)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                color = if (isPositive) PrimaryCoral else TextPrimary
            )
        }
    }
}

@Composable
fun MonthlyDailyMealMatrixCard(
    monthKey: String,
    selectedDateStr: String,
    summary: MonthlySummary,
    meals: List<DailyMealEntry>,
    onOpenMealSheet: () -> Unit
) {
    val days = remember(monthKey) { Formatters.daysInMonth(monthKey) }
    val dayMealLookup = remember(meals) {
        meals.associate { "${it.memberUid}_${it.dateStr}" to it.totalDayMeals }
    }
    val horizontalScroll = rememberScrollState()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "Monthly Meal Sheet (${days.size} Days)",
            actionLabel = "Edit Daily Sheet",
            onActionClick = onOpenMealSheet
        )
        CleanCard {
            if (summary.memberLedgers.isEmpty()) {
                Text(
                    text = "Members will appear in this monthly sheet table as soon as they join.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Fixed Member Name Column
                        Column(modifier = Modifier.width(108.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .background(SecondarySlateSoft)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Member",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SecondarySlate,
                                    maxLines = 1
                                )
                            }
                            HorizontalDivider(color = OutlineSubtle)
                            summary.memberLedgers.forEach { ledger ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = ledger.member.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider(color = OutlineSubtle)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .background(NeutralCanvas)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Day Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SecondarySlate
                                )
                            }
                        }

                        // Horizontally Scrollable 1..28/29/30/31 Day Columns
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(38.dp)
                                    .background(SecondarySlateSoft)
                            ) {
                                days.forEach { dateStr ->
                                    val dayLabel = dateStr.takeLast(2).toIntOrNull()?.toString() ?: dateStr.takeLast(2)
                                    val isSelectedDay = dateStr == selectedDateStr
                                    Box(
                                        modifier = Modifier
                                            .width(38.dp)
                                            .height(38.dp)
                                            .background(if (isSelectedDay) PrimaryCoralSoft else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayLabel,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelectedDay) PrimaryCoral else SecondarySlate
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = OutlineSubtle)

                            summary.memberLedgers.forEach { ledger ->
                                Row(modifier = Modifier.height(38.dp)) {
                                    days.forEach { dateStr ->
                                        val count = dayMealLookup["${ledger.member.uid}_$dateStr"] ?: 0.0
                                        val isSelectedDay = dateStr == selectedDateStr
                                        Box(
                                            modifier = Modifier
                                                .width(38.dp)
                                                .height(38.dp)
                                                .background(if (isSelectedDay) PrimaryCoralSoft.copy(alpha = 0.45f) else Color.Transparent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (count > 0.0) Formatters.formatMealCount(count) else "—",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = if (count > 0.0) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (count > 0.0) TextPrimary else TextSecondary.copy(alpha = 0.55f)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = OutlineSubtle)
                            }

                            // Daily total footer across all members
                            Row(
                                modifier = Modifier
                                    .height(38.dp)
                                    .background(NeutralCanvas)
                            ) {
                                days.forEach { dateStr ->
                                    val daySum = summary.memberLedgers.sumOf {
                                        dayMealLookup["${it.member.uid}_$dateStr"] ?: 0.0
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(38.dp)
                                            .height(38.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (daySum > 0.0) Formatters.formatMealCount(daySum) else "0",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (daySum > 0.0) PrimaryCoral else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Fixed Monthly Total Column
                        Column(modifier = Modifier.width(56.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .background(SecondarySlateSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryCoral
                                )
                            }
                            HorizontalDivider(color = OutlineSubtle)
                            summary.memberLedgers.forEach { ledger ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .background(NeutralWhite),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = Formatters.formatMealCount(ledger.totalMeals),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryCoral
                                    )
                                }
                                HorizontalDivider(color = OutlineSubtle)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .background(NeutralCanvas),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = Formatters.formatMealCount(summary.totalMeals),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SecondarySlate
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateProfileDialog(
    currentName: String,
    currentPhotoData: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, photoData: String) -> Unit
) {
    val context = LocalContext.current
    var name by remember(currentName) { mutableStateOf(currentName) }
    var photoData by remember(currentPhotoData) { mutableStateOf(currentPhotoData) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.encodeUriToCompressedBase64(context, uri)
            if (encoded != null) {
                photoData = encoded
                errorMsg = null
            } else {
                errorMsg = "Could not process selected photo. Try another image."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text("Update Profile") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    MemberAvatar(
                        name = name.ifBlank { "Member" },
                        photoData = photoData,
                        size = 84.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = PrimaryCoral,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("dialog_pick_profile_photo")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Change profile photo",
                                tint = NeutralWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("dialog_choose_photo_button")
                ) {
                    Text("Change Profile Photo")
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_profile_name_input")
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.isEmpty() -> errorMsg = "Name cannot be empty."
                        photoData.isBlank() -> errorMsg = "Profile photo is required."
                        else -> onSave(trimmed, photoData)
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("dialog_save_profile_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeutralWhite, strokeWidth = 2.dp)
                } else {
                    Text("Save Changes")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


