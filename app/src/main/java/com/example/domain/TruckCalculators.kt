package com.example.domain

import com.example.data.local.DocumentEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.OdometerHistoryEntity
import com.example.data.local.ServicePartEntity
import com.example.data.local.TruckProfileEntity
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.toPersianDigits
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToLong

data class ServiceStatusSummary(
    val part: ServicePartEntity,
    val status: PartStatus,
    val remainingKm: Long?,
    val remainingDays: Int?,
    val progressFraction: Float, // 0f = freshly done, 1f+ = due/overdue
    val estimatedDueMillis: Long?,
    val statusDescription: String
)

data class FuelEntryWithConsumption(
    val log: FuelLogEntity,
    val litersPer100Km: Double?,
    val distanceKm: Long?,
    val isSpike: Boolean
)

data class UpcomingReminderItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val status: PartStatus,
    val kind: ReminderKind,
    val sortUrgencyDays: Int,
    val partId: Long? = null,
    val documentId: Long? = null
)

enum class ReminderKind {
    SERVICE, DOCUMENT, ODOMETER
}

object TruckCalculators {

    private const val DEFAULT_AVG_DAILY_KM = 300.0
    private const val SOON_THRESHOLD_KM = 1500L
    private const val SOON_THRESHOLD_DAYS = 14

    fun computeAverageDailyKm(history: List<OdometerHistoryEntity>): Double {
        if (history.size < 2) return DEFAULT_AVG_DAILY_KM
        val sorted = history.sortedBy { it.recordedDateMillis }
        val first = sorted.first()
        val last = sorted.last()
        val kmDiff = last.odometerKm - first.odometerKm
        val daysDiff = JalaliCalendar.daysBetween(first.recordedDateMillis, last.recordedDateMillis)
        if (daysDiff <= 0 || kmDiff <= 0) return DEFAULT_AVG_DAILY_KM
        return (kmDiff.toDouble() / daysDiff.toDouble()).coerceIn(50.0, 1500.0)
    }

    fun evaluateService(
        part: ServicePartEntity,
        currentOdometerKm: Long,
        avgDailyKm: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): ServiceStatusSummary {
        val remKm = part.nextDueKm?.let { it - currentOdometerKm }
        val remDaysFromDate = part.nextDueDateMillis?.let {
            JalaliCalendar.daysBetween(nowMillis, it)
        }

        val kmStatus = when {
            remKm == null -> null
            remKm < 0L -> PartStatus.OVERDUE
            remKm <= 250L -> PartStatus.DUE
            remKm <= max(SOON_THRESHOLD_KM, ((part.intervalKm ?: 10000L) * 0.12).toLong()) -> PartStatus.SOON
            else -> PartStatus.NORMAL
        }

        val dateStatus = when {
            remDaysFromDate == null -> null
            remDaysFromDate < 0 -> PartStatus.OVERDUE
            remDaysFromDate == 0 -> PartStatus.DUE
            remDaysFromDate <= SOON_THRESHOLD_DAYS -> PartStatus.SOON
            else -> PartStatus.NORMAL
        }

        val combinedStatus = listOfNotNull(kmStatus, dateStatus)
            .minByOrNull { it.priority } ?: PartStatus.NORMAL

        val kmProgress = if (part.nextDueKm != null) {
            val totalSpan = (part.nextDueKm - part.lastPerformedKm).coerceAtLeast(1L)
            val used = (currentOdometerKm - part.lastPerformedKm).coerceAtLeast(0L)
            (used.toFloat() / totalSpan.toFloat()).coerceIn(0f, 1.25f)
        } else 0f

        val dateProgress = if (part.nextDueDateMillis != null) {
            val totalDays = JalaliCalendar.daysBetween(part.lastPerformedDateMillis, part.nextDueDateMillis).coerceAtLeast(1)
            val elapsedDays = JalaliCalendar.daysBetween(part.lastPerformedDateMillis, nowMillis).coerceAtLeast(0)
            (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1.25f)
        } else 0f

        val progress = max(kmProgress, dateProgress)

        val estimatedMillis = when {
            part.nextDueDateMillis != null -> part.nextDueDateMillis
            remKm != null -> {
                val estDays = (remKm.toDouble() / avgDailyKm).roundToLong()
                nowMillis + TimeUnit.DAYS.toMillis(estDays)
            }
            else -> null
        }

        val estDaysTotal = remDaysFromDate ?: remKm?.let {
            (it.toDouble() / avgDailyKm).roundToLong().toInt()
        }

        val desc = buildString {
            if (remKm != null) {
                when {
                    remKm < 0L -> append("${(-remKm).toString().toPersianDigits()} کیلومتر عقب‌افتاده")
                    remKm == 0L -> append("موعد سرویس رسیده")
                    else -> append("${remKm.toString().toPersianDigits()} کیلومتر مانده")
                }
            } else if (remDaysFromDate != null) {
                when {
                    remDaysFromDate < 0 -> append("${(-remDaysFromDate).toString().toPersianDigits()} روز عقب‌افتاده")
                    remDaysFromDate == 0 -> append("موعد امروز است")
                    else -> append("${remDaysFromDate.toString().toPersianDigits()} روز مانده")
                }
            } else {
                append("ثبت شده")
            }
        }

        return ServiceStatusSummary(
            part = part,
            status = combinedStatus,
            remainingKm = remKm,
            remainingDays = estDaysTotal,
            progressFraction = progress,
            estimatedDueMillis = estimatedMillis,
            statusDescription = desc
        )
    }

    fun evaluateDocumentStatus(
        doc: DocumentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<PartStatus, Int> {
        val daysLeft = JalaliCalendar.daysBetween(nowMillis, doc.expiryDateMillis)
        val status = when {
            daysLeft < 0 -> PartStatus.OVERDUE
            daysLeft <= 7 -> PartStatus.DUE
            daysLeft <= 30 -> PartStatus.SOON
            else -> PartStatus.NORMAL
        }
        return status to daysLeft
    }

    fun computePartStatusesMap(
        services: List<ServiceStatusSummary>,
        documents: List<DocumentEntity>,
        tiresCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Map<TruckPartType, PartStatus> {
        val result = mutableMapOf<TruckPartType, PartStatus>()
        for (partType in TruckPartType.entries) {
            val serviceWorst = services
                .filter { it.part.partType == partType.name }
                .minByOrNull { it.status.priority }
                ?.status

            val docWorst = if (partType == TruckPartType.CABIN_DOCS && documents.isNotEmpty()) {
                documents.map { evaluateDocumentStatus(it, nowMillis).first }
                    .minByOrNull { it.priority }
            } else null

            result[partType] = listOfNotNull(serviceWorst, docWorst)
                .minByOrNull { it.priority } ?: PartStatus.NORMAL
        }
        return result
    }

    fun evaluateFuelLogs(logs: List<FuelLogEntity>): Pair<List<FuelEntryWithConsumption>, Double?> {
        if (logs.isEmpty()) return emptyList<FuelEntryWithConsumption>() to null

        val ascending = logs.sortedWith(compareBy<FuelLogEntity> { it.odometerKm }.thenBy { it.dateMillis })
        val rawConsumptions = mutableListOf<Double?>()

        for (i in ascending.indices) {
            if (i == 0) {
                rawConsumptions.add(null)
            } else {
                val dist = ascending[i].odometerKm - ascending[i - 1].odometerKm
                if (dist > 10L && ascending[i].liters > 0) {
                    val lPer100 = (ascending[i].liters / dist.toDouble()) * 100.0
                    rawConsumptions.add(lPer100)
                } else {
                    rawConsumptions.add(null)
                }
            }
        }

        val validValues = rawConsumptions.filterNotNull()
        val avg = if (validValues.isNotEmpty()) validValues.average() else null

        val enrichedAsc = ascending.mapIndexed { idx, entry ->
            val l100 = rawConsumptions[idx]
            val dist = if (idx > 0) (entry.odometerKm - ascending[idx - 1].odometerKm).takeIf { it > 0 } else null
            val spike = l100 != null && avg != null && validValues.size >= 2 && l100 >= avg * 1.20
            FuelEntryWithConsumption(
                log = entry,
                litersPer100Km = l100,
                distanceKm = dist,
                isSpike = spike
            )
        }

        return enrichedAsc.reversed() to avg
    }

    fun buildUpcomingReminders(
        profile: TruckProfileEntity?,
        serviceSummaries: List<ServiceStatusSummary>,
        documents: List<DocumentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<UpcomingReminderItem> {
        val items = mutableListOf<UpcomingReminderItem>()

        // Services due/soon/overdue
        for (summary in serviceSummaries) {
            if (summary.status != PartStatus.NORMAL || (summary.remainingDays != null && summary.remainingDays <= 30) || summary.part.isRepairTask) {
                items.add(
                    UpcomingReminderItem(
                        id = "svc_${summary.part.id}",
                        title = summary.part.name,
                        subtitle = if (summary.part.isRepairTask && summary.part.nextDueKm == null) {
                            "کار تعمیر ثبت‌شده"
                        } else {
                            summary.statusDescription
                        },
                        status = if (summary.part.isRepairTask && summary.status == PartStatus.NORMAL) PartStatus.DUE else summary.status,
                        kind = ReminderKind.SERVICE,
                        sortUrgencyDays = summary.remainingDays ?: 0,
                        partId = summary.part.id
                    )
                )
            }
        }

        // Documents expiring within 30 days or expired
        for (doc in documents) {
            val (status, daysLeft) = evaluateDocumentStatus(doc, nowMillis)
            if (daysLeft <= 30) {
                val sub = when {
                    daysLeft < 0 -> "${(-daysLeft).toString().toPersianDigits()} روز از انقضا گذشته"
                    daysLeft == 0 -> "امروز منقضی می‌شود"
                    daysLeft <= 7 -> "هشدار فوری: ${daysLeft.toString().toPersianDigits()} روز تا انقضا"
                    else -> "${daysLeft.toString().toPersianDigits()} روز تا انقضا"
                }
                items.add(
                    UpcomingReminderItem(
                        id = "doc_${doc.id}",
                        title = doc.title,
                        subtitle = sub,
                        status = status,
                        kind = ReminderKind.DOCUMENT,
                        sortUrgencyDays = daysLeft,
                        documentId = doc.id
                    )
                )
            }
        }

        // 7-day odometer update check
        if (profile != null) {
            val daysSinceOdo = JalaliCalendar.daysBetween(profile.lastOdometerUpdateMillis, nowMillis)
            if (daysSinceOdo >= 7) {
                items.add(
                    UpcomingReminderItem(
                        id = "odo_7day",
                        title = "به‌روزرسانی کیلومتر",
                        subtitle = "${daysSinceOdo.toString().toPersianDigits()} روز است کیلومتر جدید ثبت نشده",
                        status = PartStatus.SOON,
                        kind = ReminderKind.ODOMETER,
                        sortUrgencyDays = 0
                    )
                )
            }
        }

        return items.sortedWith(compareBy<UpcomingReminderItem> { it.status.priority }.thenBy { it.sortUrgencyDays })
    }

    fun isSameJalaliMonth(millis: Long, target: JalaliDate): Boolean {
        val d = JalaliCalendar.fromMillis(millis)
        return d.year == target.year && d.month == target.month
    }

    fun isSameJalaliYear(millis: Long, targetYear: Int): Boolean {
        val d = JalaliCalendar.fromMillis(millis)
        return d.year == targetYear
    }
}
