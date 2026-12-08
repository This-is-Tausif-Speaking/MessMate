package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MessMember
import com.example.ui.MessDashboardData
import com.example.ui.components.CleanCard
import com.example.ui.components.DailyMealMemberControlCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DangerSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.SuccessSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealSheetScreen(
    data: MessDashboardData,
    onOpenMenu: () -> Unit,
    onSelectDate: (String) -> Unit,
    onUpdateMeal: (dateStr: String, member: MessMember, regularMeals: Double, guestMeals: Double, halfMeals: Double) -> Unit
) {
    val mess = data.mess ?: return
    val summary = data.activeMonthSummary ?: return

    if (!data.isAuthorizedManager) {
        // USER VIEW: Personal Monthly Meal Sheet ONLY (no date picker, no other members)
        val myLedger = summary.memberLedgers.firstOrNull { it.member.uid == data.currentUserId }
        val myDailyMeals = myLedger?.dailyMeals.orEmpty()
        val myTotalMeals = myLedger?.totalMeals ?: 0.0
        val myRegMeals = myLedger?.regularMeals ?: 0.0
        val myGuestMeals = myLedger?.guestMeals ?: 0.0
        val myHalfMeals = myLedger?.halfMeals ?: 0.0
        val myMealActive = data.currentMemberMealActive
        val myName = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member"
        val myPhoto = data.currentMember?.photoData ?: data.userProfile?.photoData.orEmpty()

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
                        modifier = Modifier.testTag("meal_sheet_menu_button")
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.my_monthly_meal_sheet),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = Formatters.formatMonthLabel(data.selectedMonthKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MemberAvatar(name = myName, photoData = myPhoto, size = 46.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(myName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = Formatters.formatMonthLabel(data.selectedMonthKey),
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
                        HorizontalDivider(color = OutlineSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MealSummaryChip("Total Meals", Formatters.formatMealCount(myTotalMeals), PrimaryCoral)
                            MealSummaryChip("Regular", Formatters.formatMealCount(myRegMeals), SecondarySlate)
                            MealSummaryChip("Guest", Formatters.formatMealCount(myGuestMeals), SuccessEmerald)
                            MealSummaryChip("Half", Formatters.formatMealCount(myHalfMeals), SecondarySlate)
                        }
                    }
                }
            }

            if (myDailyMeals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Restaurant,
                        title = stringResource(R.string.no_meals_recorded_yet),
                        description = stringResource(R.string.your_daily_meal_entries_for_will_appear_here, Formatters.formatMonthLabel(data.selectedMonthKey))
                    )
                }
            } else {
                item {
                    CleanCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.my_daily_breakdown), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(10.dp))
                            myDailyMeals.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = Formatters.formatShortDay(entry.dateStr),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.regular, Formatters.formatMealCount(entry.regularMeals)) +
                                                stringResource(
                                                    R.string.meal_entry_guest_half_counts,
                                                    Formatters.formatMealCount(entry.guestMeals),
                                                    Formatters.formatMealCount(entry.halfMeals)
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.meal_5, Formatters.formatMealCount(entry.totalDayMeals)),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SecondarySlate
                                    )
                                }
                                if (idx < myDailyMeals.lastIndex) {
                                    HorizontalDivider(color = OutlineSubtle)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // MANAGER VIEW: Auto-scrolling date strip + calendar picker + editable member cards
    val days = remember(data.selectedMonthKey) { Formatters.daysInMonth(data.selectedMonthKey) }
    val dateListState = rememberLazyListState()
    LaunchedEffect(data.selectedDateStr, days) {
        val idx = days.indexOf(data.selectedDateStr)
        if (idx >= 0) {
            dateListState.scrollToItem(idx)
        }
    }

    var showCalendarPicker by rememberSaveable { mutableStateOf(false) }
    val dayEntries = data.activeMonthMeals.filter { it.dateStr == data.selectedDateStr }
    val selectedDayTotalMeals = dayEntries.sumOf { it.totalDayMeals }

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
                    modifier = Modifier.testTag("meal_sheet_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.daily_meal_sheet),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.selected, Formatters.formatMonthLabel(data.selectedMonthKey), Formatters.formatShortDay(data.selectedDateStr)),
                        style = MaterialTheme.typography.bodySmall,
                        color = PrimaryCoral
                    )
                }
                Surface(
                    onClick = { showCalendarPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = NeutralWhite,
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.testTag("open_calendar_picker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = stringResource(R.string.open_live_calendar),
                            tint = PrimaryCoral
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.calendar),
                            style = MaterialTheme.typography.labelMedium,
                            color = SecondarySlate
                        )
                    }
                }
            }
        }

        // Auto-Scrolled Date Strip so selected day (e.g. 30th) is immediately shown at front
        item {
            LazyRow(
                state = dateListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(days, key = { it }) { dateStr ->
                    val isSelected = dateStr == data.selectedDateStr
                    val dayNum = dateStr.takeLast(2)
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDate(dateStr) }
                            .testTag("meal_day_$dateStr"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) PrimaryCoral else NeutralWhite,
                        border = BorderStroke(1.dp, if (isSelected) PrimaryCoral else OutlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayNum,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) NeutralWhite else TextPrimary
                            )
                            Text(
                                text = Formatters.formatShortDay(dateStr).takeLast(3),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) NeutralWhite else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Day + month summary. The first chip tracks whichever day is picked above and refreshes
        // as soon as a member row below is changed.
        item {
            CleanCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Restaurant, contentDescription = null, tint = PrimaryCoral)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.meal_summary), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.text_4, Formatters.formatMonthLabel(data.selectedMonthKey), Formatters.formatShortDay(data.selectedDateStr)),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    HorizontalDivider(color = OutlineSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MealSummaryChip("Today's Meal Count", Formatters.formatMealCount(selectedDayTotalMeals), PrimaryCoral)
                        MealSummaryChip("Total Meal Count", Formatters.formatMealCount(summary.totalMeals), SecondarySlate)
                        MealSummaryChip("Meal Rate", Formatters.formatRate(summary.mealRate), SuccessEmerald)
                    }
                }
            }
        }

        if (data.members.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Restaurant,
                    title = stringResource(R.string.no_members_yet),
                    description = stringResource(R.string.members_who_join_with_your_invite_code_will_appear_here_for_daily_meal_counting)
                )
            }
        } else {
            items(summary.memberLedgers, key = { it.member.uid }) { ledger ->
                val member = ledger.member
                val entry = dayEntries.firstOrNull { it.memberUid == member.uid }
                val currentRegular = entry?.regularMeals ?: 0.0
                val currentGuest = entry?.guestMeals ?: 0.0
                val currentHalf = entry?.halfMeals ?: 0.0
                val isMgr = member.uid == mess.activeManagerUid
                val mealActive = data.memberMealActiveOnSelectedDate[member.uid] ?: member.mealActive

                DailyMealMemberControlCard(
                    ledger = ledger,
                    isManagerRow = isMgr,
                    canEdit = true,
                    currentRegular = currentRegular,
                    currentGuest = currentGuest,
                    currentHalf = currentHalf,
                    mealActive = mealActive,
                    onUpdateMeal = { targetMember, reg, guest, half ->
                        onUpdateMeal(data.selectedDateStr, targetMember, reg, guest, half)
                    }
                )
            }
        }
    }

    if (showCalendarPicker) {
        val initialMillis = remember(data.selectedDateStr) {
            runCatching {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(data.selectedDateStr)?.time
            }.getOrNull() ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showCalendarPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedMillis
                            }
                            val picked = String.format(
                                Locale.US,
                                "%04d-%02d-%02d",
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.DAY_OF_MONTH)
                            )
                            onSelectDate(picked)
                        }
                        showCalendarPicker = false
                    }
                ) {
                    Text(stringResource(R.string.select), color = PrimaryCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun MealSummaryChip(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = color
        )
    }
}
