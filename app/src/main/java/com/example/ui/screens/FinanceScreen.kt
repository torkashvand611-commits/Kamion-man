package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ExpenseCategory
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.MatteCard
import com.example.ui.components.MatteSubCard
import com.example.ui.components.MatteTextField
import com.example.ui.components.OrangePrimaryButton
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.StatusNormalGreen
import com.example.ui.theme.StatusOverdueRed
import com.example.util.JalaliCalendar
import com.example.util.formatKm
import com.example.util.formatToman
import com.example.util.formatTomanShort
import com.example.util.toPersianDigits
import java.util.Locale

@Composable
fun FinanceScreen(
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showReportsExpanded by remember { mutableStateOf(true) }
    var showAddExpenseSheet by remember { mutableStateOf(false) }
    var showAddFuelSheet by remember { mutableStateOf(false) }
    var showAddIncomeSheet by remember { mutableStateOf(false) }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    if (showAddExpenseSheet) {
        AddExpenseSheet(
            currentOdometerKm = state.currentOdometerKm,
            onDismiss = { showAddExpenseSheet = false },
            onSave = { title, cat, amt, date, odo ->
                viewModel.addExpense(title, cat, amt, date, odo)
                showAddExpenseSheet = false
            }
        )
    }

    if (showAddFuelSheet) {
        AddFuelSheet(
            currentOdometerKm = state.currentOdometerKm,
            onDismiss = { showAddFuelSheet = false },
            onSave = { liters, amt, odo, date ->
                viewModel.addFuel(liters, amt, odo, date)
                showAddFuelSheet = false
            }
        )
    }

    if (showAddIncomeSheet) {
        AddIncomeSheet(
            onDismiss = { showAddIncomeSheet = false },
            onSave = { amt, date, orig, dest ->
                viewModel.addIncome(amt, date, orig, dest)
                showAddIncomeSheet = false
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Add Action
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "حساب‌وکتاب و گزارش‌ها",
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface
                    )
                    OrangePrimaryButton(
                        text = when (state.selectedTab) {
                            FinanceTab.EXPENSES -> "ثبت هزینه"
                            FinanceTab.FUEL -> "ثبت سوخت"
                            FinanceTab.INCOME -> "ثبت کرایه"
                        },
                        icon = Icons.Outlined.Add,
                        testTag = "finance_add_button",
                        onClick = {
                            when (state.selectedTab) {
                                FinanceTab.EXPENSES -> showAddExpenseSheet = true
                                FinanceTab.FUEL -> showAddFuelSheet = true
                                FinanceTab.INCOME -> showAddIncomeSheet = true
                            }
                        },
                        modifier = Modifier.height(44.dp)
                    )
                }
            }

            // Fuel Consumption Spike Warning if triggered
            if (state.hasRecentFuelSpike) {
                item {
                    MatteCard(
                        borderColor = StatusOverdueRed,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = "هشدار مصرف سوخت", tint = StatusOverdueRed)
                            Column {
                                Text("هشدار افزایش ناگهانی مصرف سوخت", style = MaterialTheme.typography.titleSmall, color = onSurface)
                                Text("مصرف سوخت آخرین باک بیش از ۲۰٪ بالاتر از میانگین شماست.", style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                            }
                        }
                    }
                }
            }

            // Reports Overview & Orange Bar Charts (Orbix Analytics style)
            item {
                MatteCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showReportsExpanded = !showReportsExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("گزارش مالی و عملکرد", style = MaterialTheme.typography.titleMedium, color = onSurface)
                        Icon(
                            imageVector = if (showReportsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "باز و بسته کردن گزارش",
                            tint = PrimaryOrange
                        )
                    }

                    if (showReportsExpanded) {
                        Spacer(modifier = Modifier.height(12.dp))
                        // 2x2 KPI metrics
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ReportStatBox(
                                label = "هزینه این ماه",
                                value = formatTomanShort(state.monthExpenseToman),
                                modifier = Modifier.weight(1f)
                            )
                            ReportStatBox(
                                label = "هزینه امسال",
                                value = formatTomanShort(state.yearExpenseToman),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ReportStatBox(
                                label = "سود خالص ماهانه",
                                value = formatTomanShort(state.monthNetProfitToman),
                                valueColor = if (state.monthNetProfitToman >= 0) StatusNormalGreen else StatusOverdueRed,
                                modifier = Modifier.weight(1f)
                            )
                            ReportStatBox(
                                label = "هزینه هر کیلومتر",
                                value = state.costPerKmToman?.let { "${formatTomanShort(it)}/کم" } ?: "نیازمند ۲ ثبت",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Vertical Orange Bar Chart for Expense Categories
                        if (state.categoryBreakdown.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "هزینه به تفکیک دسته",
                                style = MaterialTheme.typography.titleSmall,
                                color = onSurfaceVar
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                state.categoryBreakdown.take(6).forEach { item ->
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        Text(
                                            text = formatTomanShort(item.totalToman),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurface,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(14.dp)
                                                .height((76f * item.fractionOfMax.coerceIn(0.14f, 1f)).dp)
                                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                                .background(PrimaryOrange)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = item.category.persianTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurfaceVar,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3 Tabs: هزینه، سوخت، درآمد
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(surfaceColor)
                        .border(1.dp, outlineColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FinanceTab.entries.forEach { tab ->
                        val active = tab == state.selectedTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) PrimaryOrange else Color.Transparent)
                                .clickable { viewModel.selectTab(tab) }
                                .padding(vertical = 10.dp)
                                .testTag("finance_tab_${tab.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) onPrimary else onSurface
                            )
                        }
                    }
                }
            }

            // Tab Contents
            when (state.selectedTab) {
                FinanceTab.EXPENSES -> {
                    if (state.expenses.isEmpty()) {
                        item {
                            EmptyFinanceCard("هنوز هزینه‌ای ثبت نشده است. با دکمه «ثبت هزینه» شروع کنید.")
                        }
                    } else {
                        items(state.expenses, key = { it.id }) { exp ->
                            val catTitle = runCatching { ExpenseCategory.valueOf(exp.category).persianTitle }
                                .getOrDefault("سایر")
                            MatteCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exp.title, style = MaterialTheme.typography.titleSmall, color = onSurface)
                                        Text(
                                            "$catTitle • ${JalaliCalendar.fromMillis(exp.dateMillis).formatNumeric()}" +
                                                (exp.odometerKm?.let { " • ${formatKm(it)}" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onSurfaceVar
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatToman(exp.amount), style = MaterialTheme.typography.labelLarge, color = PrimaryOrange)
                                        IconButton(onClick = { viewModel.deleteExpense(exp.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = onSurfaceVar)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                FinanceTab.FUEL -> {
                    val fuelWithValues = state.fuelEntries.filter { it.litersPer100Km != null }.take(6).reversed()
                    if (fuelWithValues.isNotEmpty()) {
                        item {
                            MatteCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("نمودار مصرف سوخت (لیتر / ۱۰۰ کم)", style = MaterialTheme.typography.titleSmall, color = onSurface)
                                    state.avgFuelLitersPer100Km?.let { avg ->
                                        Text(
                                            "میانگین: ${String.format(Locale.US, "%.1f", avg).toPersianDigits()}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PrimaryOrange
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                val maxL = (fuelWithValues.maxOfOrNull { it.litersPer100Km ?: 0.0 } ?: 40.0).coerceAtLeast(10.0)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    fuelWithValues.forEach { entry ->
                                        val valL = entry.litersPer100Km ?: 0.0
                                        val frac = (valL / maxL).toFloat().coerceIn(0.15f, 1f)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.0f", valL).toPersianDigits(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (entry.isSpike) StatusOverdueRed else onSurface
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.55f)
                                                    .height((72 * frac).dp)
                                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                    .background(if (entry.isSpike) StatusOverdueRed else PrimaryOrange)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.fuelEntries.isEmpty()) {
                        item {
                            EmptyFinanceCard("هنوز سوخت‌گیری ثبت نشده است. با ثبت ۲ سوخت‌گیری، مصرف هر ۱۰۰ کیلومتر محاسبه می‌شود.")
                        }
                    } else {
                        items(state.fuelEntries, key = { it.log.id }) { item ->
                            MatteCard(
                                borderColor = if (item.isSpike) StatusOverdueRed else outlineColor.copy(alpha = 0.45f),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${item.log.liters.toInt().toString().toPersianDigits()} لیتر • ${formatKm(item.log.odometerKm)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = onSurface
                                        )
                                        val consText = item.litersPer100Km?.let {
                                            "مصرف: ${String.format(Locale.US, "%.1f", it).toPersianDigits()} لیتر در ۱۰۰ کم" +
                                                if (item.isSpike) " (افزایش ناگهانی!)" else ""
                                        } ?: "اولین ثبت (برای محاسبه مصرف ثبت بعدی لازم است)"
                                        Text(
                                            consText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (item.isSpike) StatusOverdueRed else onSurfaceVar
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatToman(item.log.amount), style = MaterialTheme.typography.labelLarge, color = PrimaryOrange)
                                        IconButton(onClick = { viewModel.deleteFuel(item.log.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = onSurfaceVar)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                FinanceTab.INCOME -> {
                    if (state.incomes.isEmpty()) {
                        item {
                            EmptyFinanceCard("هنوز کرایه سفری ثبت نشده است. با دکمه «ثبت کرایه» درآمد سفرها را ثبت کنید.")
                        }
                    } else {
                        items(state.incomes, key = { it.id }) { inc ->
                            val routeLabel = if (inc.origin.isNotBlank() || inc.destination.isNotBlank()) {
                                "${inc.origin.ifBlank { "مبدأ" }} ← ${inc.destination.ifBlank { "مقصد" }}"
                            } else {
                                "کرایه سفر"
                            }
                            MatteCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(routeLabel, style = MaterialTheme.typography.titleSmall, color = onSurface)
                                        Text(
                                            JalaliCalendar.fromMillis(inc.dateMillis).formatNumeric(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onSurfaceVar
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("+ ${formatToman(inc.amount)}", style = MaterialTheme.typography.labelLarge, color = StatusNormalGreen)
                                        IconButton(onClick = { viewModel.deleteIncome(inc.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = onSurfaceVar)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    MatteSubCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyFinanceCard(message: String) {
    MatteCard(contentPadding = PaddingValues(18.dp)) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseSheet(
    currentOdometerKm: Long,
    onDismiss: () -> Unit,
    onSave: (title: String, category: ExpenseCategory, amount: Long, dateMillis: Long, odometerKm: Long?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.SERVICE) }
    var amountText by remember { mutableStateOf("") }
    var odoText by remember { mutableStateOf(currentOdometerKm.toString()) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = JalaliCalendar.fromMillis(dateMillis),
            onDismiss = { showDatePicker = false },
            onConfirm = { dateMillis = JalaliCalendar.toMillis(it); showDatePicker = false }
        )
    }

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val subSurface = MaterialTheme.colorScheme.surfaceVariant
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ثبت هزینه جدید", style = MaterialTheme.typography.titleLarge)
            MatteTextField(value = title, onValueChange = { title = it }, label = "عنوان هزینه", placeholder = "مثلاً تعویض فیلتر")

            Text("دسته‌بندی", style = MaterialTheme.typography.labelMedium, color = onSurfaceVar)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExpenseCategory.entries.forEach { cat ->
                    val active = cat == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) PrimaryOrange else subSurface)
                            .clickable { category = cat }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(cat.persianTitle, style = MaterialTheme.typography.labelSmall, color = if (active) onPrimary else onSurface)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MatteTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "مبلغ (تومان)",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
                MatteTextField(
                    value = odoText,
                    onValueChange = { odoText = it },
                    label = "کیلومتر",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }

            MatteSubCard(onClick = { showDatePicker = true }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تاریخ", style = MaterialTheme.typography.bodyMedium, color = onSurfaceVar)
                    Text(JalaliCalendar.fromMillis(dateMillis).formatNumeric(), style = MaterialTheme.typography.bodyMedium, color = PrimaryOrange)
                }
            }

            OrangePrimaryButton(
                text = "ذخیره هزینه",
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (title.isNotBlank() && amt > 0L) {
                        onSave(title.trim(), category, amt, dateMillis, odoText.toLongOrNull())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFuelSheet(
    currentOdometerKm: Long,
    onDismiss: () -> Unit,
    onSave: (liters: Double, amount: Long, odometerKm: Long, dateMillis: Long) -> Unit
) {
    var litersText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var odoText by remember { mutableStateOf(currentOdometerKm.toString()) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = JalaliCalendar.fromMillis(dateMillis),
            onDismiss = { showDatePicker = false },
            onConfirm = { dateMillis = JalaliCalendar.toMillis(it); showDatePicker = false }
        )
    }

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ثبت سوخت‌گیری", style = MaterialTheme.typography.titleLarge)
            MatteTextField(value = litersText, onValueChange = { litersText = it }, label = "مقدار سوخت (لیتر)", keyboardType = KeyboardType.Decimal)
            MatteTextField(value = amountText, onValueChange = { amountText = it }, label = "مبلغ کل (تومان)", keyboardType = KeyboardType.Number)
            MatteTextField(value = odoText, onValueChange = { odoText = it }, label = "کیلومتر فعلی", keyboardType = KeyboardType.Number)
            MatteSubCard(onClick = { showDatePicker = true }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تاریخ سوخت‌گیری", style = MaterialTheme.typography.bodyMedium, color = onSurfaceVar)
                    Text(JalaliCalendar.fromMillis(dateMillis).formatNumeric(), style = MaterialTheme.typography.bodyMedium, color = PrimaryOrange)
                }
            }
            OrangePrimaryButton(
                text = "ثبت سوخت",
                onClick = {
                    val l = litersText.toDoubleOrNull() ?: 0.0
                    val amt = amountText.toLongOrNull() ?: 0L
                    val odo = odoText.toLongOrNull() ?: currentOdometerKm
                    if (l > 0.0) {
                        onSave(l, amt, odo, dateMillis)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddIncomeSheet(
    onDismiss: () -> Unit,
    onSave: (amount: Long, dateMillis: Long, origin: String, destination: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = JalaliCalendar.fromMillis(dateMillis),
            onDismiss = { showDatePicker = false },
            onConfirm = { dateMillis = JalaliCalendar.toMillis(it); showDatePicker = false }
        )
    }

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ثبت کرایه سفر", style = MaterialTheme.typography.titleLarge)
            MatteTextField(value = amountText, onValueChange = { amountText = it }, label = "مبلغ کرایه (تومان)", keyboardType = KeyboardType.Number)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MatteTextField(value = origin, onValueChange = { origin = it }, label = "مبدأ (اختیاری)", modifier = Modifier.weight(1f))
                MatteTextField(value = destination, onValueChange = { destination = it }, label = "مقصد (اختیاری)", modifier = Modifier.weight(1f))
            }
            MatteSubCard(onClick = { showDatePicker = true }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تاریخ سفر", style = MaterialTheme.typography.bodyMedium, color = onSurfaceVar)
                    Text(JalaliCalendar.fromMillis(dateMillis).formatNumeric(), style = MaterialTheme.typography.bodyMedium, color = PrimaryOrange)
                }
            }
            OrangePrimaryButton(
                text = "ثبت درآمد",
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (amt > 0L) {
                        onSave(amt, dateMillis, origin.trim(), destination.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
