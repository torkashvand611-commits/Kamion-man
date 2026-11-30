package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.AssistantLogType
import com.example.data.ai.ParsedLogDraft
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
import com.example.util.toPersianDigits
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    onQuickOpenFinance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Text-To-Speech for "بخوان" button
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val faLocale = Locale("fa", "IR")
                val res = instance?.setLanguage(faLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale.getDefault())
                }
                ttsReady = true
            }
        }
        instance
    }

    // SpeechRecognizer for Persian voice input
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
            speechRecognizer?.destroy()
        }
    }

    fun startVoiceRecognition() {
        if (speechRecognizer == null) {
            inputText = ""
            viewModel.sendMessage("تشخیص گفتار روی این دستگاه فعال نیست؛ لطفاً پیام را بنویسید.")
            return
        }
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                viewModel.setListening(true, "در حال شنیدن...")
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                viewModel.setListening(false)
            }
            override fun onError(error: Int) {
                viewModel.setListening(false)
            }
            override fun onResults(results: Bundle?) {
                viewModel.setListening(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.sendMessage(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    viewModel.setListening(true, partial)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecognition()
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(bottom = 96.dp)
        ) {
            // Header with daily usage cap & online/offline pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "دستیار صوتی و هوشمند",
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface
                    )
                    Text(
                        text = if (state.isOnline) "آماده ثبت سریع و پاسخ به سؤالات فنی" else "حالت آفلاین — ثبت با فرم ساده فعال است",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isOnline) onSurfaceVar else PrimaryOrange
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceColor)
                        .border(1.dp, outlineColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${state.dailyUsed.toString().toPersianDigits()}/${state.dailyLimit.toString().toPersianDigits()} امروز",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVar
                    )
                }
            }

            // Status Banner (after confirmation/action)
            state.statusBanner?.let { banner ->
                MatteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    borderColor = StatusNormalGreen,
                    contentPadding = PaddingValues(12.dp)
                ) {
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
                            Text(banner, style = MaterialTheme.typography.bodyMedium, color = onSurface)
                        }
                        TextButton(onClick = { viewModel.clearBanner() }) {
                            Text("بستن", color = PrimaryOrange)
                        }
                    }
                }
            }

            // Offline Quick-Form Bar (Section 7 safety fallback when offline)
            if (!state.isOnline) {
                MatteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    borderColor = PrimaryOrange,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = "بدون اینترنت هم می‌توانید سریع ثبت کنید:",
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryOrange
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OrangePrimaryButton(
                        text = "باز کردن فرم ثبت هزینه، سوخت و درآمد",
                        onClick = onQuickOpenFinance,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Chat Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    AssistantMessageBubble(
                        message = msg,
                        currentOdometerKm = state.currentOdometerKm,
                        onReadAloud = {
                            if (ttsReady) {
                                tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                            }
                        },
                        onConfirmDraft = { logType, title, amt, odo, liters, cat, date, orig, dest ->
                            viewModel.confirmDraft(msg.id, logType, title, amt, odo, liters, cat, date, orig, dest)
                        },
                        onActionClick = { action ->
                            viewModel.executeSuggestedAction(action)
                        }
                    )
                }

                if (state.isLoading) {
                    item {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = PrimaryOrange,
                                strokeWidth = 2.5.dp
                            )
                            Text("در حال بررسی...", style = MaterialTheme.typography.bodyMedium, color = onSurfaceVar)
                        }
                    }
                }
            }

            // Voice listening indicator
            if (state.isListening) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PrimaryOrange.copy(alpha = 0.14f))
                        .border(1.dp, PrimaryOrange, RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = state.partialSpeechText.ifBlank { "صحبت کنید... مثال: تعویض روغن موتور ۴ میلیون تومان ۳۲۰ هزار کیلومتر" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurface
                    )
                }
            }

            // Bottom Big Microphone + Single-line Text Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Big Mic Button
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (state.isListening) StatusOverdueRed else PrimaryOrange)
                        .clickable {
                            if (state.isListening) {
                                speechRecognizer?.stopListening()
                                viewModel.setListening(false)
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startVoiceRecognition()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                        .testTag("assistant_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                        contentDescription = if (state.isListening) "توقف ضبط" else "صحبت با دستیار",
                        tint = onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Single-line text input
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "بپرسید یا بگویید چه ثبت شود...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceVar.copy(alpha = 0.65f)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = surfaceColor,
                        unfocusedContainerColor = surfaceColor,
                        focusedBorderColor = PrimaryOrange,
                        unfocusedBorderColor = outlineColor,
                        focusedTextColor = onSurface,
                        unfocusedTextColor = onSurface,
                        cursorColor = PrimaryOrange
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_text_input")
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            viewModel.sendMessage(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PrimaryOrange)
                        .testTag("assistant_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "ارسال پیام",
                        tint = onPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantMessageBubble(
    message: ChatMessageItem,
    currentOdometerKm: Long,
    onReadAloud: () -> Unit,
    onConfirmDraft: (
        logType: AssistantLogType,
        title: String,
        amountToman: Long?,
        odometerKm: Long?,
        liters: Double?,
        category: ExpenseCategory,
        dateMillis: Long,
        origin: String,
        destination: String
    ) -> Unit,
    onActionClick: (com.example.data.ai.SuggestedAction) -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val subSurfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.Start else Alignment.End
    ) {
        MatteCard(
            containerColor = if (message.isUser) subSurfaceColor else surfaceColor,
            borderColor = when {
                message.isDangerousWarning -> StatusOverdueRed
                message.isError -> StatusOverdueRed.copy(alpha = 0.6f)
                else -> outlineColor.copy(alpha = 0.65f)
            },
            modifier = Modifier.fillMaxWidth(if (message.pendingDraft != null) 1f else 0.92f),
            contentPadding = PaddingValues(14.dp)
        ) {
            if (message.isDangerousWarning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StatusOverdueRed.copy(alpha = 0.16f))
                        .padding(8.dp)
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusOverdueRed)
                    Text(
                        "هشدار ایمنی — ابتدا توقف امن",
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusOverdueRed
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = onSurface
            )

            // Read aloud ("بخوان") button on assistant answers
            if (!message.isUser && !message.isError) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(subSurfaceColor)
                            .clickable { onReadAloud() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("assistant_read_aloud"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = "بخوان",
                            tint = PrimaryOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("بخوان", style = MaterialTheme.typography.labelSmall, color = onSurface)
                    }
                }
            }

            // Mode A: Editable Log Confirmation Card (Nothing saved until driver taps تأیید!)
            message.pendingDraft?.let { draft ->
                Spacer(modifier = Modifier.height(10.dp))
                DraftConfirmationCard(
                    draft = draft,
                    isConfirmed = message.isDraftConfirmed,
                    currentOdometerKm = currentOdometerKm,
                    onConfirm = onConfirmDraft
                )
            }

            // Mode B: Action Chips ("تبدیل جواب به اقدام")
            if (message.suggestedActions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    message.suggestedActions.forEach { action ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PrimaryOrange.copy(alpha = 0.14f))
                                .border(1.dp, PrimaryOrange, RoundedCornerShape(12.dp))
                                .clickable { onActionClick(action) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryOrange
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftConfirmationCard(
    draft: ParsedLogDraft,
    isConfirmed: Boolean,
    currentOdometerKm: Long,
    onConfirm: (
        logType: AssistantLogType,
        title: String,
        amountToman: Long?,
        odometerKm: Long?,
        liters: Double?,
        category: ExpenseCategory,
        dateMillis: Long,
        origin: String,
        destination: String
    ) -> Unit
) {
    var selectedType by remember(draft) { mutableStateOf(draft.logType) }
    var title by remember(draft) { mutableStateOf(draft.title) }
    var amountText by remember(draft) { mutableStateOf(draft.amountToman?.toString() ?: "") }
    var odoText by remember(draft) {
        mutableStateOf(
            draft.odometerKm?.toString()
                ?: if ("odometerKm" in draft.unclearFields) "" else currentOdometerKm.toString()
        )
    }
    var litersText by remember(draft) { mutableStateOf(draft.liters?.toString() ?: "") }
    var origin by remember(draft) { mutableStateOf(draft.origin ?: "") }
    var destination by remember(draft) { mutableStateOf(draft.destination ?: "") }
    var dateMillis by remember(draft) { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val category = remember(draft) {
        draft.expenseCategory?.let { runCatching { ExpenseCategory.valueOf(it) }.getOrNull() }
            ?: ExpenseCategory.SERVICE
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDate = JalaliCalendar.fromMillis(dateMillis),
            onDismiss = { showDatePicker = false },
            onConfirm = {
                dateMillis = JalaliCalendar.toMillis(it)
                showDatePicker = false
            }
        )
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    MatteSubCard(contentPadding = PaddingValues(12.dp)) {
        Text(
            text = if (isConfirmed) "ثبت و تأیید شد ✓" else "خلاصه ثبت (قبل از ذخیره بررسی کنید)",
            style = MaterialTheme.typography.titleSmall,
            color = if (isConfirmed) StatusNormalGreen else PrimaryOrange
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Type chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                AssistantLogType.SERVICE to "سرویس",
                AssistantLogType.EXPENSE to "هزینه",
                AssistantLogType.FUEL to "سوخت",
                AssistantLogType.INCOME to "درآمد"
            ).forEach { (type, label) ->
                val active = type == selectedType
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) PrimaryOrange else surfaceColor)
                        .clickable(enabled = !isConfirmed) { selectedType = type }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) onPrimary else onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        MatteTextField(
            value = title,
            onValueChange = { if (!isConfirmed) title = it },
            label = "عنوان",
            isError = title.isBlank()
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MatteTextField(
                value = amountText,
                onValueChange = { if (!isConfirmed) amountText = it },
                label = "مبلغ (تومان)",
                placeholder = "نامشخص — وارد کنید",
                keyboardType = KeyboardType.Number,
                isError = amountText.isBlank(),
                modifier = Modifier.weight(1f)
            )
            if (selectedType != AssistantLogType.INCOME) {
                MatteTextField(
                    value = odoText,
                    onValueChange = { if (!isConfirmed) odoText = it },
                    label = "کیلومتر",
                    placeholder = "نامشخص — وارد کنید",
                    keyboardType = KeyboardType.Number,
                    isError = odoText.isBlank(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedType == AssistantLogType.FUEL) {
            Spacer(modifier = Modifier.height(8.dp))
            MatteTextField(
                value = litersText,
                onValueChange = { if (!isConfirmed) litersText = it },
                label = "مقدار سوخت (لیتر)",
                placeholder = "مثلاً 400",
                keyboardType = KeyboardType.Decimal,
                isError = litersText.isBlank()
            )
        }

        if (selectedType == AssistantLogType.INCOME) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MatteTextField(
                    value = origin,
                    onValueChange = { if (!isConfirmed) origin = it },
                    label = "مبدأ (اختیاری)",
                    modifier = Modifier.weight(1f)
                )
                MatteTextField(
                    value = destination,
                    onValueChange = { if (!isConfirmed) destination = it },
                    label = "مقصد (اختیاری)",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(surfaceColor)
                .clickable(enabled = !isConfirmed) { showDatePicker = true }
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("تاریخ:", style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
            Text(JalaliCalendar.fromMillis(dateMillis).formatNumeric(), style = MaterialTheme.typography.bodySmall, color = PrimaryOrange)
        }

        if (!isConfirmed) {
            Spacer(modifier = Modifier.height(10.dp))
            OrangePrimaryButton(
                text = "تأیید و ثبت نهایی",
                testTag = "assistant_confirm_draft",
                onClick = {
                    onConfirm(
                        selectedType,
                        title.ifBlank { "ثبت جدید" },
                        amountText.toLongOrNull(),
                        odoText.toLongOrNull(),
                        litersText.toDoubleOrNull(),
                        category,
                        dateMillis,
                        origin.trim(),
                        destination.trim()
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
