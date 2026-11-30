package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.TruckCatalog
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.MatteCard
import com.example.ui.components.MatteSubCard
import com.example.ui.components.MatteTextField
import com.example.ui.components.OrangePrimaryButton
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.StatusNormalGreen
import com.example.ui.theme.StatusOverdueRed
import com.example.util.JalaliCalendar
import com.example.util.formatNumber
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile

    var showEditTruckSheet by remember { mutableStateOf(false) }
    var showDocumentsSheet by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var showAppSettingsSheet by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val subSurfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    if (showEditTruckSheet && profile != null) {
        EditTruckBottomSheet(
            driverName = profile.driverName,
            brand = profile.brand,
            model = profile.model,
            buildYear = profile.buildYear,
            odometerKm = profile.currentOdometerKm,
            onDismiss = { showEditTruckSheet = false },
            onSave = { name, br, md, yr, odo ->
                viewModel.updateProfile(name, br, md, yr, odo)
                showEditTruckSheet = false
            }
        )
    }

    if (showDocumentsSheet) {
        DocumentsBottomSheet(
            documents = state.documents,
            onDismiss = { showDocumentsSheet = false },
            onSaveDocument = { title, expiryMillis ->
                viewModel.upsertDocument(title = title, expiryDateMillis = expiryMillis)
            },
            onDeleteDocument = { viewModel.deleteDocument(it) }
        )
    }

    if (showAlertsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAlertsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = surfaceColor,
            contentColor = onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("تنظیمات هشدار و صدا", style = MaterialTheme.typography.titleLarge)

                MatteSubCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("یادآوری هفتگی ثبت کیلومتر", style = MaterialTheme.typography.titleSmall)
                            Text("هر ۷ روز در صورت ثبت نشدن کیلومتر جدید", style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                        }
                        Switch(
                            checked = state.preferences.odometerReminderEnabled,
                            onCheckedChange = { viewModel.setOdometerReminderEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = onPrimary, checkedTrackColor = PrimaryOrange)
                        )
                    }
                }

                MatteSubCard {
                    Text(
                        "ساعت یادآوری: ${state.preferences.reminderHour.toString().toPersianDigits()}:۰۰",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 8, 9, 10, 14, 18, 20).forEach { hr ->
                            val selected = state.preferences.reminderHour == hr
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) PrimaryOrange else surfaceColor)
                                    .clickable { viewModel.setReminderHour(hr) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "${hr.toString().toPersianDigits()}:۰۰",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) onPrimary else onSurface
                                )
                            }
                        }
                    }
                }

                MatteSubCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("صدای هشدار یادآوری", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = state.preferences.reminderSoundEnabled,
                            onCheckedChange = { viewModel.setSoundEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = onPrimary, checkedTrackColor = PrimaryOrange)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("لرزش هنگام اعلان", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = state.preferences.reminderVibrationEnabled,
                            onCheckedChange = { viewModel.setVibrationEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = onPrimary, checkedTrackColor = PrimaryOrange)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OrangePrimaryButton(
                            text = "مجوز اعلان",
                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OrangePrimaryButton(
                        text = "تست اعلان",
                        onClick = { viewModel.testReminderNow() },
                        modifier = Modifier.weight(1f)
                    )
                }

                MatteSubCard(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = PrimaryOrange)
                        Column {
                            Text("مستثنی کردن از بهینه‌سازی باتری", style = MaterialTheme.typography.titleSmall)
                            Text("برای اجرای مطمئن یادآوری‌ها هنگام بسته بودن برنامه", style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showBackupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBackupSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = surfaceColor,
            contentColor = onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("پشتیبان‌گیری و بازیابی", style = MaterialTheme.typography.titleLarge)
                Text(
                    "همه اطلاعات اول روی گوشی ذخیره می‌شوند و بدون اینترنت کار می‌کنند. می‌توانید فایل پشتیبان بسازید یا آن را بازیابی کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVar
                )
                OrangePrimaryButton(
                    text = "ساخت فایل پشتیبان (JSON)",
                    icon = Icons.Outlined.Backup,
                    testTag = "backup_export_button",
                    onClick = {
                        val todayStr = JalaliCalendar.today().formatNumeric().replace("/", "-")
                        exportLauncher.launch("kamioun-man-backup-$todayStr.json")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                MatteSubCard(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, tint = PrimaryOrange)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("بازیابی از فایل پشتیبان", style = MaterialTheme.typography.labelLarge, color = onSurface)
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showAppSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppSettingsSheet = false },
            containerColor = surfaceColor,
            contentColor = onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("تنظیمات عمومی", style = MaterialTheme.typography.titleLarge)

                MatteSubCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حالت شب (رانندگی در شب)", style = MaterialTheme.typography.titleSmall)
                            Text("تغییر ظاهر برنامه به رنگ تیره و کم‌نور", style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                        }
                        Switch(
                            checked = state.preferences.isDarkMode,
                            onCheckedChange = { viewModel.setDarkMode(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = onPrimary, checkedTrackColor = PrimaryOrange)
                        )
                    }
                }

                MatteSubCard {
                    Text(
                        "سقف پرسش روزانه دستیار هوشمند: ${state.preferences.dailyAiLimit.toString().toPersianDigits()} پیام",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 50, 100).forEach { cap ->
                            val selected = state.preferences.dailyAiLimit == cap
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) PrimaryOrange else surfaceColor)
                                    .clickable { viewModel.setDailyAiLimit(cap) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    cap.toString().toPersianDigits(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) onPrimary else onSurface
                                )
                            }
                        }
                    }
                }
                MatteSubCard {
                    Text("ذخیره‌سازی محلی + آمادگی همگام‌سازی ابری", style = MaterialTheme.typography.titleSmall, color = onSurface)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "نسخه ۱.۰ • همه سوابق با شناسه یکتای همگام‌سازی روی حافظه امن گوشی نگهداری می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVar
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar matching Reference Image 2 ("Profil" + circular bell)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پروفایل",
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface
                    )
                    IconButton(
                        onClick = { showAlertsSheet = true },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(surfaceColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "تنظیمات اعلان",
                            tint = onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            state.feedbackMessage?.let { msg ->
                item {
                    MatteCard(borderColor = StatusNormalGreen, contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusNormalGreen)
                                Text(msg, style = MaterialTheme.typography.bodyMedium, color = onSurface)
                            }
                            TextButton(onClick = { viewModel.clearFeedback() }) {
                                Text("بستن", color = PrimaryOrange)
                            }
                        }
                    }
                }
            }

            // Reference Image 2 Profile Card with Overlapping Avatar & 3 Clean Stat Tiles
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    MatteCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 34.dp),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 46.dp, bottom = 18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = profile?.driverName ?: "راننده عزیز",
                                style = MaterialTheme.typography.titleLarge,
                                color = onSurface
                            )
                            Text(
                                text = "${profile?.brand.orEmpty()} ${profile?.model.orEmpty()} • مدل ${profile?.buildYear?.toString()?.toPersianDigits().orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVar
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 3 Horizontal Clean Stat Tiles (matching Reference Image 2)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileStatTile(
                                value = formatNumber((profile?.currentOdometerKm ?: 0L) / 1000L) + " هـ",
                                label = "کیلومتر",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatTile(
                                value = state.serviceCount.toString().toPersianDigits(),
                                label = "سرویس‌ها",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatTile(
                                value = state.documents.size.toString().toPersianDigits(),
                                label = "مدارک",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Compact Expiring Document Banner inside the card
                        if (state.expiringDocuments.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val firstDoc = state.expiringDocuments.first()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(subSurfaceColor)
                                    .clickable { showDocumentsSheet = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = "هشدار مدرک",
                                        tint = StatusOverdueRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "${state.expiringDocuments.size.toString().toPersianDigits()} مدرک نزدیک انقضا",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = onSurface
                                        )
                                        Text(
                                            text = "${firstDoc.doc.title} • ${firstDoc.daysLeft.toString().toPersianDigits()} روز",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onSurfaceVar
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PrimaryOrange)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("بررسی", style = MaterialTheme.typography.labelSmall, color = onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Overlapping Circular Truck/Driver Avatar centered at top edge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(PrimaryOrange)
                            .border(4.dp, MaterialTheme.colorScheme.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = "پروفایل کامیون",
                            tint = onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // Rounded Grouped Menu List with Night Mode Switch + Hairline Dividers (matching Reference Image 2)
            item {
                MatteCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.setDarkMode(!state.preferences.isDarkMode) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("profile_dark_mode_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = "حالت شب", tint = PrimaryOrange, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حالت شب", style = MaterialTheme.typography.titleMedium, color = onSurface)
                            Text(
                                text = if (state.preferences.isDarkMode) "تم تیره مخصوص شب فعال است" else "تم روشن فعال است",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVar
                            )
                        }
                        Switch(
                            checked = state.preferences.isDarkMode,
                            onCheckedChange = { viewModel.setDarkMode(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = onPrimary, checkedTrackColor = PrimaryOrange),
                            modifier = Modifier.testTag("profile_dark_mode_switch")
                        )
                    }
                    MenuDivider()
                    ProfileMenuRow(
                        icon = Icons.Outlined.LocalShipping,
                        title = "مشخصات کامیون",
                        testTag = "profile_menu_truck",
                        onClick = { showEditTruckSheet = true }
                    )
                    MenuDivider()
                    ProfileMenuRow(
                        icon = Icons.Outlined.Badge,
                        title = "مدارک",
                        badgeCount = state.expiringDocuments.size,
                        testTag = "profile_menu_documents",
                        onClick = { showDocumentsSheet = true }
                    )
                    MenuDivider()
                    ProfileMenuRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "تنظیمات هشدار و صدا",
                        testTag = "profile_menu_alerts",
                        onClick = { showAlertsSheet = true }
                    )
                    MenuDivider()
                    ProfileMenuRow(
                        icon = Icons.Outlined.Backup,
                        title = "پشتیبان‌گیری",
                        testTag = "profile_menu_backup",
                        onClick = { showBackupSheet = true }
                    )
                    MenuDivider()
                    ProfileMenuRow(
                        icon = Icons.Outlined.Settings,
                        title = "تنظیمات",
                        testTag = "profile_menu_settings",
                        onClick = { showAppSettingsSheet = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    MatteSubCard(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    )
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    badgeCount: Int = 0,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = title, tint = PrimaryOrange, modifier = Modifier.size(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(StatusOverdueRed)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    badgeCount.toString().toPersianDigits(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTruckBottomSheet(
    driverName: String,
    brand: String,
    model: String,
    buildYear: Int,
    odometerKm: Long,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, Long) -> Unit
) {
    var name by remember { mutableStateOf(driverName) }
    var br by remember { mutableStateOf(brand) }
    var md by remember { mutableStateOf(model) }
    var yr by remember { mutableStateOf(buildYear.toString()) }
    var odo by remember { mutableStateOf(odometerKm.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("ویرایش مشخصات کامیون", style = MaterialTheme.typography.titleLarge)
            MatteTextField(value = name, onValueChange = { name = it }, label = "نام راننده")
            MatteTextField(value = br, onValueChange = { br = it }, label = "برند")
            MatteTextField(value = md, onValueChange = { md = it }, label = "مدل")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MatteTextField(value = yr, onValueChange = { yr = it }, label = "سال ساخت", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                MatteTextField(value = odo, onValueChange = { odo = it }, label = "کیلومتر فعلی", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1.3f))
            }
            OrangePrimaryButton(
                text = "ذخیره تغییرات",
                onClick = {
                    onSave(
                        name.trim(),
                        br.trim(),
                        md.trim(),
                        yr.toIntOrNull() ?: buildYear,
                        odo.toLongOrNull() ?: odometerKm
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DocumentsBottomSheet(
    documents: List<DocumentWithStatus>,
    onDismiss: () -> Unit,
    onSaveDocument: (title: String, expiryMillis: Long) -> Unit,
    onDeleteDocument: (Long) -> Unit
) {
    var selectedDocTitle by remember { mutableStateOf(TruckCatalog.defaultDocuments.first()) }
    var customTitle by remember { mutableStateOf("") }
    var expiryMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 60L * 24 * 60 * 60 * 1000) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = JalaliCalendar.fromMillis(expiryMillis),
            onDismiss = { showDatePicker = false },
            onConfirm = { expiryMillis = JalaliCalendar.toMillis(it); showDatePicker = false }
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
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("مدیریت مدارک (یادآوری ۳۰ و ۷ روز قبل)", style = MaterialTheme.typography.titleLarge)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (TruckCatalog.defaultDocuments + "مورد دلخواه").forEach { docName ->
                    val active = selectedDocTitle == docName
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) PrimaryOrange else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { selectedDocTitle = docName }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            docName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else onSurface
                        )
                    }
                }
            }

            if (selectedDocTitle == "مورد دلخواه") {
                MatteTextField(value = customTitle, onValueChange = { customTitle = it }, label = "عنوان مدرک")
            }

            MatteSubCard(onClick = { showDatePicker = true }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تاریخ انقضا", style = MaterialTheme.typography.bodyMedium, color = onSurfaceVar)
                    Text(
                        JalaliCalendar.fromMillis(expiryMillis).formatReadable(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrimaryOrange
                    )
                }
            }

            OrangePrimaryButton(
                text = "ثبت تاریخ انقضا",
                onClick = {
                    val finalTitle = if (selectedDocTitle == "مورد دلخواه") customTitle.trim() else selectedDocTitle
                    if (finalTitle.isNotBlank()) {
                        onSaveDocument(finalTitle, expiryMillis)
                        customTitle = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (documents.isNotEmpty()) {
                Text("مدارک ثبت‌شده", style = MaterialTheme.typography.titleSmall, color = onSurfaceVar)
                documents.forEach { item ->
                    MatteSubCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.doc.title, style = MaterialTheme.typography.titleSmall, color = onSurface)
                                Text(
                                    "انقضا: ${JalaliCalendar.fromMillis(item.doc.expiryDateMillis).formatNumeric()} (${item.daysLeft.toString().toPersianDigits()} روز مانده)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVar
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPillBadge(status = item.status)
                                IconButton(onClick = { onDeleteDocument(item.doc.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = onSurfaceVar)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
