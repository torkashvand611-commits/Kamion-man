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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.LocalTruckRepository
import com.example.domain.TruckCatalog
import com.example.ui.components.MatteCard
import com.example.ui.components.MatteSubCard
import com.example.ui.components.MatteTextField
import com.example.ui.components.OrangePrimaryButton
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.StatusNormalGreen
import com.example.util.formatKm

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onCompleteSetup: (
        driverName: String,
        brand: String,
        model: String,
        buildYear: Int,
        currentOdometerKm: Long
    ) -> Unit
) {
    val context = LocalContext.current
    var driverName by remember { mutableStateOf("") }
    var selectedBrand by remember { mutableStateOf(TruckCatalog.presets.first().brand) }
    var selectedModel by remember { mutableStateOf(TruckCatalog.presets.first().models.first()) }
    var customModel by remember { mutableStateOf("") }
    var buildYearText by remember { mutableStateOf("1399") }
    var odometerText by remember { mutableStateOf("") }
    var showChecklistPreview by remember { mutableStateOf(false) }
    var notificationPermissionGranted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPermissionGranted = granted
    }

    val currentBrandPreset = TruckCatalog.presets.firstOrNull { it.brand == selectedBrand }
    val resolvedModel = if (selectedModel == "سایر") customModel.trim() else selectedModel

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val subSurface = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(PrimaryOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = "کامیون من",
                        tint = onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column {
                    Text(
                        text = "خوش آمدید به کامیون من",
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface
                    )
                    Text(
                        text = "مشخصات کامیون را وارد کنید تا فهرست سرویس‌ها آماده شود",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceVar
                    )
                }
            }

            // Form Card
            MatteCard {
                MatteTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = "نام راننده (اختیاری)",
                    placeholder = "مثلاً رضا محمدی",
                    testTag = "onboarding_driver_name"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "برند کامیون",
                    style = MaterialTheme.typography.titleSmall,
                    color = onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TruckCatalog.presets.forEach { preset ->
                        val active = preset.brand == selectedBrand
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) PrimaryOrange else subSurface)
                                .border(
                                    1.dp,
                                    if (active) PrimaryOrange else outlineColor,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    selectedBrand = preset.brand
                                    selectedModel = preset.models.first()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("brand_${preset.brand}")
                        ) {
                            Text(
                                text = preset.brand,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) onPrimary else onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "مدل کامیون",
                    style = MaterialTheme.typography.titleSmall,
                    color = onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentBrandPreset?.models?.forEach { model ->
                        val active = model == selectedModel
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) PrimaryOrange else subSurface)
                                .border(
                                    1.dp,
                                    if (active) PrimaryOrange else outlineColor,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedModel = model }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = model,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) onPrimary else onSurface
                            )
                        }
                    }
                }

                if (selectedModel == "سایر") {
                    Spacer(modifier = Modifier.height(10.dp))
                    MatteTextField(
                        value = customModel,
                        onValueChange = { customModel = it },
                        label = "نام مدل کامیون",
                        placeholder = "مثلاً کینگ‌لانگ ۴۶۰"
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MatteTextField(
                        value = buildYearText,
                        onValueChange = { if (it.length <= 4) buildYearText = it },
                        label = "سال ساخت",
                        placeholder = "1399",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                        testTag = "onboarding_year"
                    )
                    MatteTextField(
                        value = odometerText,
                        onValueChange = { odometerText = it; errorMessage = null },
                        label = "کیلومتر فعلی",
                        placeholder = "320000",
                        keyboardType = KeyboardType.Number,
                        suffixText = "کم",
                        modifier = Modifier.weight(1.4f),
                        isError = errorMessage != null,
                        testTag = "onboarding_odometer"
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Auto-generated service checklist preview
            MatteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "فهرست آماده سرویس‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            color = onSurface
                        )
                        Text(
                            text = "بر اساس $selectedBrand $resolvedModel خودکار ساخته می‌شود",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVar
                        )
                    }
                    TextButton(onClick = { showChecklistPreview = !showChecklistPreview }) {
                        Text(
                            text = if (showChecklistPreview) "بستن" else "مشاهده",
                            color = PrimaryOrange
                        )
                    }
                }

                if (showChecklistPreview) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val previewOdo = odometerText.toLongOrNull() ?: 320000L
                    val previewItems = LocalTruckRepository.buildDefaultServicesForModel(
                        selectedBrand, resolvedModel, previewOdo, System.currentTimeMillis()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        previewItems.forEach { item ->
                            MatteSubCard(contentPadding = PaddingValues(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = onSurface
                                    )
                                    Text(
                                        text = "هر ${formatKm(item.intervalKm ?: 0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryOrange
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Background Reminder & Battery Optimization Card (Section 6 requirement)
            MatteCard {
                Text(
                    text = "اطمینان از عملکرد یادآوری‌ها",
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "برای اینکه هشدار سرویس‌ها و مدارک حتی در زمان بسته بودن برنامه نمایش داده شوند، اعلان و استثنای باتری را فعال کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVar
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        MatteSubCard(
                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (notificationPermissionGranted) Icons.Outlined.CheckCircle else Icons.Outlined.NotificationsActive,
                                    contentDescription = "اجازه اعلان",
                                    tint = if (notificationPermissionGranted) StatusNormalGreen else PrimaryOrange,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (notificationPermissionGranted) "اعلان فعال شد" else "اجازه اعلان",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onSurface
                                )
                            }
                        }
                    }
                    MatteSubCard(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BatteryChargingFull,
                                contentDescription = "بهینه‌سازی باتری",
                                tint = PrimaryOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "استثنای باتری",
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurface
                            )
                        }
                    }
                }
            }

            OrangePrimaryButton(
                text = "شروع و ساخت فهرست سرویس‌ها",
                testTag = "onboarding_submit_button",
                onClick = {
                    val odo = odometerText.toLongOrNull()
                    val year = buildYearText.toIntOrNull() ?: 1399
                    when {
                        resolvedModel.isBlank() -> errorMessage = "لطفاً مدل کامیون را وارد کنید."
                        odo == null || odo < 0 -> errorMessage = "لطفاً کیلومتر فعلی کامیون را به عدد وارد کنید."
                        else -> onCompleteSetup(
                            driverName.trim(),
                            selectedBrand,
                            resolvedModel,
                            year,
                            odo
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
