package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TruckAiRepository"

enum class AssistantMode {
    LOG_ENTRY,
    QA_ADVICE
}

enum class AssistantLogType {
    SERVICE,
    EXPENSE,
    FUEL,
    INCOME
}

enum class SuggestedActionType {
    ADD_REMINDER,
    ADD_REPAIR_TASK,
    LOG_EXPENSE
}

data class ParsedLogDraft(
    val logType: AssistantLogType,
    val title: String,
    val amountToman: Long?,
    val odometerKm: Long?,
    val liters: Double?,
    val expenseCategory: String?,
    val matchedPartName: String?,
    val origin: String?,
    val destination: String?,
    val unclearFields: List<String>
)

data class SuggestedAction(
    val type: SuggestedActionType,
    val label: String,
    val title: String,
    val estimatedAmount: Long?
)

data class AiAssistantResponse(
    val mode: AssistantMode,
    val replyText: String,
    val isDangerousSafetyWarning: Boolean,
    val logDraft: ParsedLogDraft?,
    val suggestedActions: List<SuggestedAction>
)

class TruckAiRepository {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "mode" to Schema.enumeration(
                values = listOf("LOG_ENTRY", "QA_ADVICE"),
                description = "LOG_ENTRY if the driver wants to record a service, part replacement, expense, fuel fill-up, or trip income. QA_ADVICE if asking a question, reporting a fault/symptom/warning light, or seeking advice."
            ),
            "replyText" to Schema.string(
                description = "Short, clear, friendly Persian response suitable for a truck driver while driving. If dangerous (brakes, steering, smoke/burning smell, red oil or temperature light), start IMMEDIATELY with a safety stop warning. Never give definitive mechanical diagnosis; use احتمالاً and suggest a trusted mechanic for serious issues."
            ),
            "isDangerousSafetyWarning" to Schema.boolean(
                description = "True if the message mentions brake failure, steering failure, smoke, burning smell, or red oil/temperature warning light."
            ),
            "logType" to Schema.enumeration(
                values = listOf("SERVICE", "EXPENSE", "FUEL", "INCOME"),
                description = "Only when mode is LOG_ENTRY."
            ),
            "title" to Schema.string(
                description = "Short Persian title of the service, expense, fuel, or freight trip."
            ),
            "amountToman" to Schema.integer(
                description = "Amount in Toman (e.g., 4 میلیون تومان = 4000000). Null if unclear or not mentioned.",
                nullable = true
            ),
            "odometerKm" to Schema.integer(
                description = "Odometer in km (e.g., 320 هزار کیلومتر = 320000). Null if unclear or not mentioned.",
                nullable = true
            ),
            "liters" to Schema.double(
                description = "Fuel volume in liters if logType is FUEL. Null otherwise.",
                nullable = true
            ),
            "expenseCategory" to Schema.enumeration(
                values = listOf("PARTS", "LABOR", "SERVICE", "REPAIR", "OIL_FILTER", "TIRES", "FUEL", "OTHER"),
                description = "Best matching expense category."
            ),
            "matchedPartName" to Schema.string(
                description = "Exact matching service/part name from the provided truck service list if applicable.",
                nullable = true
            ),
            "origin" to Schema.string(description = "Trip origin city if INCOME", nullable = true),
            "destination" to Schema.string(description = "Trip destination city if INCOME", nullable = true),
            "unclearFields" to Schema.array(
                items = Schema.string(),
                description = "List of missing or ambiguous field keys among: title, amountToman, odometerKm, liters"
            ),
            "suggestedActions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "actionType" to Schema.enumeration(
                            values = listOf("ADD_REMINDER", "ADD_REPAIR_TASK", "LOG_EXPENSE")
                        ),
                        "label" to Schema.string(description = "Short Persian button label"),
                        "title" to Schema.string(description = "Persian task/reminder/expense title"),
                        "estimatedAmount" to Schema.integer(nullable = true)
                    ),
                    optionalProperties = listOf("estimatedAmount")
                ),
                description = "0 to 3 actionable buttons for QA_ADVICE responses."
            )
        ),
        optionalProperties = listOf(
            "logType", "title", "amountToman", "odometerKm", "liters",
            "expenseCategory", "matchedPartName", "origin", "destination",
            "unclearFields", "suggestedActions"
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@TruckAiRepository.responseSchema
                temperature = 0.3f
            },
            systemInstruction = content {
                text(
                    """
                    تو دستیار صوتی و هوشمند «کامیون من» هستی و به راننده کامیون به زبان فارسی ساده، کوتاه، محترمانه و کاربردی کمک می‌کنی.
                    قوانین مهم:
                    1. تشخیص خودکار قصد کاربر:
                       - اگر کاربر گزارشی از انجام سرویس، تعویض قطعه، هزینه، سوخت‌گیری یا کرایه بار داد -> mode = LOG_ENTRY.
                       - اگر سؤال فنی، خرابی، چراغ هشدار داشبورد، کد خطا یا راهنمایی پرسید -> mode = QA_ADVICE.
                    2. در LOG_ENTRY:
                       - اعداد فارسی و گفتاری را دقیق تبدیل کن (مثلاً «۴ میلیون تومان» = 4000000، «۳۲۰ هزار کیلومتر» = 320000).
                       - اگر عددی نامفهوم یا ذکر نشده بود، مقدار آن را null بگذار و نام فیلد را در unclearFields قرار بده تا راننده پر کند. هرگز عدد حدسی ننویس.
                       - اگر سرویس یا قطعه با فهرست سرویس‌های کامیون مطابقت دارد، نام دقیق آن را در matchedPartName بنویس.
                    3. در QA_ADVICE:
                       - پاسخ‌ها کوتاه، روان و قابل خواندن در حین رانندگی باشند (حداکثر ۳ تا ۵ جمله کوتاه).
                       - ایمنی اولویت مطلق است: اگر درباره ترمز، فرمان، دود، بوی سوختگی، چراغ قرمز روغن یا دمای بالا صحبت شد، حتماً در ابتدای پاسخ توصیه به توقف امن کن و isDangerousSafetyWarning را true بگذار.
                       - هرگز تشخیص قطعی نده؛ با عبارت «احتمالاً» علت‌های محتمل را به ترتیب احتمال بگو و در موارد مهم مراجعه به مکانیک معتمد را توصیه کن.
                       - در صورت مرتبط بودن، ۱ تا ۲ اقدام پیشنهادی (افزودن به کارهای تعمیر، ثبت یادآوری، یا ثبت هزینه) در suggestedActions برگردان.
                    """.trimIndent()
                )
            }
        )
    }

    suspend fun analyzeDriverMessage(
        userMessage: String,
        truckContextSummary: String,
        recentHistorySummary: String
    ): Result<AiAssistantResponse> {
        return try {
            val prompt = buildString {
                appendLine("اطلاعات فعلی کامیون راننده:")
                appendLine(truckContextSummary)
                if (recentHistorySummary.isNotBlank()) {
                    appendLine("گفتگوی قبلی:")
                    appendLine(recentHistorySummary)
                }
                appendLine("پیام جدید راننده:")
                appendLine(userMessage)
            }

            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val jsonString = response.text ?: throw IllegalStateException("پاسخ خالی از هوش مصنوعی دریافت شد.")
            Result.success(parseResponse(jsonString))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out", e)
            Result.failure(Exception("زمان پاسخ‌گویی دستیار تمام شد. لطفاً دوباره تلاش کنید."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "خطا در ارتباط با دستیار هوشمند."))
        }
    }

    private fun parseResponse(jsonString: String): AiAssistantResponse {
        val json = JSONObject(jsonString)
        val modeStr = json.optString("mode", "QA_ADVICE")
        val mode = if (modeStr == "LOG_ENTRY") AssistantMode.LOG_ENTRY else AssistantMode.QA_ADVICE
        val replyText = json.optString("replyText", "")
        val isDangerous = json.optBoolean("isDangerousSafetyWarning", false)

        val logDraft = if (mode == AssistantMode.LOG_ENTRY) {
            val logTypeStr = json.optString("logType", "EXPENSE")
            val logType = runCatching { AssistantLogType.valueOf(logTypeStr) }.getOrDefault(AssistantLogType.EXPENSE)

            val unclearArr = json.optJSONArray("unclearFields")
            val unclear = if (unclearArr != null) {
                (0 until unclearArr.length()).map { unclearArr.getString(it) }
            } else emptyList()

            ParsedLogDraft(
                logType = logType,
                title = json.optString("title", "").ifBlank { "ثبت جدید" },
                amountToman = if (json.isNull("amountToman") || !json.has("amountToman")) null else json.optLong("amountToman"),
                odometerKm = if (json.isNull("odometerKm") || !json.has("odometerKm")) null else json.optLong("odometerKm"),
                liters = if (json.isNull("liters") || !json.has("liters")) null else json.optDouble("liters"),
                expenseCategory = json.optString("expenseCategory").takeIf { it.isNotBlank() && it != "null" },
                matchedPartName = json.optString("matchedPartName").takeIf { it.isNotBlank() && it != "null" },
                origin = json.optString("origin").takeIf { it.isNotBlank() && it != "null" },
                destination = json.optString("destination").takeIf { it.isNotBlank() && it != "null" },
                unclearFields = unclear
            )
        } else null

        val actions = mutableListOf<SuggestedAction>()
        val actionsArr = json.optJSONArray("suggestedActions")
        if (actionsArr != null) {
            for (i in 0 until actionsArr.length()) {
                val obj = actionsArr.optJSONObject(i) ?: continue
                val typeStr = obj.optString("actionType", "ADD_REPAIR_TASK")
                val actionType = runCatching { SuggestedActionType.valueOf(typeStr) }
                    .getOrDefault(SuggestedActionType.ADD_REPAIR_TASK)
                actions.add(
                    SuggestedAction(
                        type = actionType,
                        label = obj.optString("label", "ثبت اقدام"),
                        title = obj.optString("title", "بررسی فنی"),
                        estimatedAmount = if (obj.isNull("estimatedAmount") || !obj.has("estimatedAmount")) null else obj.optLong("estimatedAmount")
                    )
                )
            }
        }

        return AiAssistantResponse(
            mode = mode,
            replyText = replyText,
            isDangerousSafetyWarning = isDangerous,
            logDraft = logDraft,
            suggestedActions = actions
        )
    }
}
