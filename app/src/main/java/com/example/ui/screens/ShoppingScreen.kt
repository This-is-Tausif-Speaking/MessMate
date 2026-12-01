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
import com.example.ui.MessDashboardData
import com.example.data.MessMember
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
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

@Composable
fun ShoppingScreen(
    data: MessDashboardData,
    onOpenMenu: () -> Unit,
    onAddShopping: (title: String, amount: Double, buyer: MessMember, dateStr: String) -> Unit,
    onDeleteShopping: (String) -> Unit
) {
    val summary = data.activeMonthSummary ?: return
    var showAddDialog by remember { mutableStateOf(false) }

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
                    Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = SecondarySlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shopping & Bazaar", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        text = "Every shopping cost automatically updates the live meal rate",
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
                        Text("Add Cost")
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
                    label = "Total Shopping Cost",
                    value = Formatters.formatCurrency(summary.totalShoppingCost),
                    subtitle = "${data.activeMonthShopping.size} purchases",
                    accentColor = PrimaryCoral,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    label = "Live Meal Rate",
                    value = Formatters.formatRate(summary.mealRate),
                    subtitle = "${Formatters.formatMealCount(summary.totalMeals)} meals total",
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
                    text = "Auto-Split Formula: Meal Rate = Total Shopping (${Formatters.formatCurrency(summary.totalShoppingCost)}) ÷ Total Meals (${Formatters.formatMealCount(summary.totalMeals)}) = ${Formatters.formatRate(summary.mealRate)}",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondarySlate
                )
            }
        }

        item {
            SectionHeader(title = "Bazaar & Grocery Log")
        }

        if (data.activeMonthShopping.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No Shopping Costs Logged",
                    description = "Add daily bazaar items and grocery bills to automatically calculate everyone's meal rate."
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
                                text = "Shopper: ${item.buyerName} • ${Formatters.formatShortDay(item.dateStr)}",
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
                            IconButton(onClick = { onDeleteShopping(item.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete shopping", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && data.members.isNotEmpty()) {
        AddShoppingDialog(
            members = data.members,
            defaultDateStr = data.selectedDateStr,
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
    onDismiss: () -> Unit,
    onConfirm: (String, Double, MessMember, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var selectedBuyer by remember { mutableStateOf(members.first()) }
    var dateStr by remember { mutableStateOf(defaultDateStr) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeutralWhite,
        title = { Text("Add Shared Shopping Cost") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Grocery / Bazaar Items") },
                    placeholder = { Text("e.g., Rice 5kg, Chicken, Oil, Spices") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_title_input")
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Total Cost (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shopping_amount_input")
                )
                Text("Bought By", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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
                    onValueChange = { dateStr = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                    val validDate = dateStr.trim().matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))
                    if (title.isNotBlank() && amount > 0.0 && validDate) {
                        onConfirm(title, amount, selectedBuyer, dateStr.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral),
                modifier = Modifier.testTag("confirm_add_shopping_button")
            ) {
                Text("Add Cost")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
