package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ServicePartEntity
import com.example.domain.PartStatus
import com.example.domain.ServiceStatusSummary
import com.example.domain.TruckPartType
import com.example.ui.components.AddTireDialog
import com.example.ui.components.InteractiveTruckCard
import com.example.ui.components.LogServiceDialog
import com.example.ui.components.MatteCard
import com.example.ui.components.MatteSubCard
import com.example.ui.components.OrangePrimaryButton
import com.example.ui.components.PartDetailBottomSheet
import com.example.ui.components.QuickOdometerDialog
import com.example.ui.components.SegmentedTickProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.StatusOverdueRed
import com.example.util.formatNumber
import com.example.util.formatTomanShort
import com.example.util.toPersianDigits
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile ?: return

    var showOdometerDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var inspectedPart by remember { mutableStateOf<TruckPartType?>(null) }
    var serviceDialogPart by remember { mutableStateOf<Pair<ServicePartEntity?, TruckPartType>?>(null) }
    var showTireDialog by remember { mutableStateOf(false) }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    if (showOdometerDialog) {
        QuickOdometerDialog(
            currentOdometerKm = profile.currentOdometerKm,
            onDismiss = { showOdometerDialog = false },
            onSave = { newKm ->
                viewModel.updateOdometer(newKm)
                showOdometerDialog = false
            }
        )
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = surfaceColor,
            contentColor = onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اعلان‌ها و یادآوری‌ها", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        showNotificationsSheet = false
                        onNavigateToCalendar()
                    }) {
                        Text("تقویم کامل", color = PrimaryOrange)
                    }
                }
                if (state.upcomingReminders.isEmpty()) {
                    Text(
                        "همه سرویس‌ها و مدارک در وضعیت عادی هستند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVar
                    )
                } else {
                    state.upcomingReminders.take(8).forEach { rem ->
                        MatteSubCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rem.title, style = MaterialTheme.typography.titleSmall, color = onSurface)
                                    Text(rem.subtitle, style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                                }
                                StatusPillBadge(status = rem.status)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    inspectedPart?.let { partType ->
        PartDetailBottomSheet(
            partType = partType,
            currentOdometerKm = profile.currentOdometerKm,
            services = state.serviceSummaries.filter { it.part.partType == partType.name },
            records = state.serviceRecords.filter { it.partType == partType.name },
            expenses = state.expenses.filter { it.partType == partType.name },
            tires = state.tires,
            onDismiss = { inspectedPart = null },
            onLogService = { existingPart ->
                inspectedPart = null
                serviceDialogPart = existingPart to partType
            },
            onAddTire = {
                inspectedPart = null
                showTireDialog = true
            },
            onDeleteRecord = { viewModel.deleteServiceRecord(it) },
            onDeleteTire = { viewModel.deleteTire(it) }
        )
    }

    serviceDialogPart?.let { (existingPart, partType) ->
        LogServiceDialog(
            initialPart = existingPart,
            initialPartType = partType,
            currentOdometerKm = profile.currentOdometerKm,
            onDismiss = { serviceDialogPart = null },
            onConfirm = { pId, name, type, km, date, pCost, lCost, nextKm, nextDate, notes ->
                viewModel.logService(pId, name, type, km, date, pCost, lCost, nextKm, nextDate, notes)
                serviceDialogPart = null
            }
        )
    }

    if (showTireDialog) {
        AddTireDialog(
            currentOdometerKm = profile.currentOdometerKm,
            onDismiss = { showTireDialog = false },
            onConfirm = { pos, date, km, cost ->
                viewModel.addTire(pos, date, km, cost)
                showTireDialog = false
            }
        )
    }

    val overallTruckStatus = state.partStatuses.values.minByOrNull { it.priority } ?: PartStatus.NORMAL

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Minimal Top Bar: Greeting + Quick Night/Day Toggle + Notification Bell
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سلام، ${profile.driverName}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleDarkMode,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(surfaceColor)
                                .border(1.dp, outlineColor, CircleShape)
                                .testTag("home_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDarkMode) "تم روز" else "حالت شب",
                                tint = if (isDarkMode) PrimaryOrange else onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showNotificationsSheet = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(surfaceColor)
                                    .border(1.dp, outlineColor, CircleShape)
                                    .testTag("home_notification_bell")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "اعلان‌ها",
                                    tint = onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (state.upcomingReminders.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(StatusOverdueRed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = state.upcomingReminders.size.coerceAtMost(9).toString().toPersianDigits(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Hero Interactive Photorealistic Truck Card (Orbix-inspired)
            item {
                InteractiveTruckCard(
                    truckTitle = "${profile.brand} ${profile.model}",
                    truckSubtitle = "مدل ${profile.buildYear.toString().toPersianDigits()} • برای مشاهده بخش‌ها لمس کنید",
                    overallStatus = overallTruckStatus,
                    partStatuses = state.partStatuses,
                    selectedPart = state.selectedPart,
                    onSelectPart = { part -> viewModel.selectPart(part) }
                )
            }

            // Selected part detail banner
            state.selectedPart?.let { selected ->
                item {
                    val partServices = state.serviceSummaries.filter { it.part.partType == selected.name }
                    val partExpenses = state.expenses.filter { it.partType == selected.name }
                    MatteCard(
                        borderColor = PrimaryOrange,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selected.persianTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryOrange
                                )
                                val subInfo = if (selected == TruckPartType.TIRES) {
                                    "${state.tires.size.toString().toPersianDigits()} لاستیک ثبت‌شده"
                                } else {
                                    "${partServices.size.toString().toPersianDigits()} سرویس • ${partExpenses.size.toString().toPersianDigits()} هزینه"
                                }
                                Text(subInfo, style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                            }
                            OrangePrimaryButton(
                                text = "سوابق و ثبت",
                                onClick = { inspectedPart = selected },
                                modifier = Modifier.height(42.dp)
                            )
                        }
                    }
                }
            }

            // 3. Clean 2x2 Summary Metric Cards (matching Orbix Overview grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricCard(
                            title = "کیلومتر فعلی",
                            value = formatNumber(profile.currentOdometerKm),
                            trailingLabel = "ویرایش",
                            icon = Icons.Outlined.Speed,
                            onClick = { showOdometerDialog = true },
                            testTag = "home_quick_odometer_button",
                            modifier = Modifier.weight(1f)
                        )
                        val nextSvc = state.nextServiceSummary
                        SummaryMetricCard(
                            title = "سرویس بعدی",
                            value = nextSvc?.part?.name ?: "ندارد",
                            trailingLabel = nextSvc?.remainingKm?.let { "${formatNumber(it)} کم" } ?: "",
                            icon = Icons.Outlined.Build,
                            onClick = {
                                if (nextSvc != null) {
                                    val pt = runCatching { TruckPartType.valueOf(nextSvc.part.partType) }
                                        .getOrDefault(TruckPartType.ENGINE)
                                    serviceDialogPart = nextSvc.part to pt
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricCard(
                            title = "هزینه این ماه",
                            value = formatTomanShort(state.thisMonthExpenseToman),
                            trailingLabel = "تومان",
                            icon = Icons.Outlined.Payments,
                            onClick = null,
                            modifier = Modifier.weight(1f)
                        )
                        val fuelText = state.avgFuelConsumption?.let {
                            String.format(Locale.US, "%.1f", it).toPersianDigits()
                        } ?: "—"
                        SummaryMetricCard(
                            title = "مصرف سوخت",
                            value = if (fuelText == "—") "ثبت نشده" else "$fuelText لیتر",
                            trailingLabel = "۱۰۰ کم",
                            icon = Icons.Outlined.LocalGasStation,
                            onClick = null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Service Status List Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "وضعیت سرویس‌ها",
                        style = MaterialTheme.typography.titleLarge,
                        color = onSurface
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(surfaceColor)
                            .border(1.dp, outlineColor, RoundedCornerShape(12.dp))
                            .clickable { serviceDialogPart = null to (state.selectedPart ?: TruckPartType.ENGINE) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("home_add_service_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = PrimaryOrange, modifier = Modifier.size(16.dp))
                        Text("سرویس جدید", style = MaterialTheme.typography.labelMedium, color = PrimaryOrange)
                    }
                }
            }

            // 5. Orbix-style Segmented Tick Service Status Rows
            items(state.serviceSummaries, key = { it.part.id }) { summary ->
                ServiceStatusRowCard(
                    summary = summary,
                    onClick = {
                        val pt = runCatching { TruckPartType.valueOf(summary.part.partType) }
                            .getOrDefault(TruckPartType.ENGINE)
                        serviceDialogPart = summary.part to pt
                    }
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    trailingLabel: String,
    icon: ImageVector,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    MatteCard(
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = PrimaryOrange,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (trailingLabel.isNotBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onClick != null && trailingLabel == "ویرایش") {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = PrimaryOrange,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                    }
                    Text(
                        text = trailingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryOrange
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceStatusRowCard(
    summary: ServiceStatusSummary,
    onClick: () -> Unit
) {
    MatteCard(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("service_row_${summary.part.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summary.part.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = summary.statusDescription,
                style = MaterialTheme.typography.labelMedium,
                color = summary.status.color,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        SegmentedTickProgressBar(
            progress = summary.progressFraction,
            activeColor = summary.status.color
        )
    }
}
