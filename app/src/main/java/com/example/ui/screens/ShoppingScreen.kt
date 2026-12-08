package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import androidx.compose.ui.res.stringResource

@Composable
fun ShoppingScreen(
    data: MessDashboardData,
    onOpenMenu: () -> Unit,
    onAddShopping: (title: String, amount: Double, buyer: MessMember, dateStr: String) -> Unit,
    onDeleteShopping: (String) -> Unit
) {
    val summary = data.activeMonthSummary ?: return
    var showAddDialog by remember { mutableStateOf(false) }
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
                    modifier = Modifier.testTag("shopping_menu_button")
                ) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.open_menu), tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.shopping_bazaar), style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        text = stringResource(R.string.every_shopping_cost_automatically_updates_the_live_meal_rate),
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
                            .testTag("add_shopping_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.add_cost))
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
                    label = stringResource(R.string.total_shopping_cost),
                    value = Formatters.formatCurrency(summary.totalShoppingCost),
                    subtitle = stringResource(R.string.purchases, data.activeMonthShopping.size),
                    accentColor = PrimaryCoral,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = stringResource(R.string.live_meal_rate),
                    value = Formatters.formatRate(summary.mealRate),
                    subtitle = stringResource(R.string.meals_total, Formatters.formatMealCount(summary.totalMeals)),
                    accentColor = SecondarySlate,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SecondarySlateSoft
            ) {
                Text(
                    text = stringResource(R.string.auto_split_formula_meal_rate_total_shopping_total_meals, Formatters.formatCurrency(summary.totalShoppingCost), Formatters.formatMealCount(summary.totalMeals), Formatters.formatRate(summary.mealRate)),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondarySlate
                )
            }
        }

        item {
            SectionHeader(title = stringResource(R.string.bazaar_grocery_log))
        }

        if (data.activeMonthShopping.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = stringResource(R.string.no_shopping_costs_logged),
                    description = stringResource(R.string.add_daily_bazaar_items_and_grocery_bills_to_automatically_calculate_everyone_s_meal_rate)
                )
            }
        } else {
            items(data.activeMonthShopping, key = { it.id }) { item ->
                CleanCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = stringResource(R.string.shopper, item.buyerName, Formatters.formatShortDay(item.dateStr)),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = Formatters.formatCurrency(item.amount),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PrimaryCoral
                        )
                        if (data.isAuthorizedManager) {
                            IconButton(
                                onClick = { pendingDeleteId = item.id },
                                modifier = Modifier.testTag("delete_shopping_${item.id}")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.delete_shopping), tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingShopping = data.activeMonthShopping.firstOrNull { it.id == pendingDeleteId }
    if (pendingShopping != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = NeutralWhite,
            title = { Text(stringResource(R.string.delete_shopping_cost)) },
            text = {
                Text(
                    text = stringResource(R.string.spent_on, Formatters.formatCurrency(pendingShopping.amount)) +
                        "${pendingShopping.title} by ${pendingShopping.buyerName} on " +
                        "${Formatters.formatShortDay(pendingShopping.dateStr)} will be removed and the " +
                        "live meal rate recalculated. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteShopping(pendingShopping.id)
                        pendingDeleteId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson),
                    modifier = Modifier.testTag("confirm_delete_shopping_button")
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
        AddShoppingDialog(
            members = data.members,
            defaultDateStr = data.selectedDateStr,
            monthKey = data.selectedMonthKey,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount, buyer, dateStr ->
                onAddShopping(title, amount, buyer, dateStr)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddShoppingDialog(
    members: List<MessMember>,
    defaultDateStr: String,
    monthKey: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, MessMember, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var selectedBuyer by remember { mutableStateOf(members.first()) }
    var dateStr by remember { mutableStateOf(defaultDateStr) }
    var titleError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text(stringResource(R.string.add_shared_shopping_cost)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = false
                    },
                    label = { Text(stringResource(R.string.grocery_bazaar_items)) },
                    placeholder = { Text(stringResource(R.string.e_g_rice_5kg_chicken_oil_spices)) },
                    isError = titleError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_title_input")
                )
                if (titleError) {
                    Text(
                        text = stringResource(R.string.error_shopping_description_required),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerCrimson
                    )
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = Formatters.sanitizeAmountInput(it)
                        amountError = false
                    },
                    label = { Text(stringResource(R.string.total_cost)) },
                    isError = amountError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_amount_input")
                )
                if (amountError) {
                    Text(
                        text = stringResource(R.string.error_enter_valid_amount),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerCrimson
                    )
                }
                Text(stringResource(R.string.bought_by), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members, key = { it.uid }) { m ->
                        val selected = m.uid == selectedBuyer.uid
                        Surface(
                            onClick = { selectedBuyer = m },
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                    val date = dateStr.trim()
                    titleError = title.isBlank()
                    amountError = amount <= 0.0 || amount > 1_000_000.0
                    dateError = !Formatters.isDateInMonth(date, monthKey)
                    if (!titleError && !amountError && !dateError) {
                        onConfirm(title, amount, selectedBuyer, date)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("confirm_add_shopping_button")
            ) {
                Text(stringResource(R.string.add_cost))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
