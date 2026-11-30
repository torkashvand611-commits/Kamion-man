package com.example

import com.example.data.local.DocumentEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.ServicePartEntity
import com.example.domain.PartStatus
import com.example.domain.TruckCalculators
import com.example.domain.TruckPartType
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.toEnglishDigits
import com.example.util.toPersianDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class TruckDomainTests {

    @Test
    fun jalaliConversionRoundTrip_isAccurate() {
        // 1403 was a Jalali leap year (1403/12/30 = 2025/03/20)
        val leapEnd = JalaliCalendar.gregorianToJalali(2025, 3, 20)
        assertEquals(JalaliDate(1403, 12, 30), leapEnd)
        assertEquals(Triple(2025, 3, 20), JalaliCalendar.jalaliToGregorian(1403, 12, 30))

        val nowruz1405 = JalaliCalendar.gregorianToJalali(2026, 3, 21)
        assertEquals(JalaliDate(1405, 1, 1), nowruz1405)
        assertEquals(Triple(2026, 3, 21), JalaliCalendar.jalaliToGregorian(1405, 1, 1))
    }

    @Test
    fun persianDigitsConversion_roundTrip() {
        val raw = "320500"
        val fa = raw.toPersianDigits()
        assertEquals("۳۲۰۵۰۰", fa)
        assertEquals(raw, fa.toEnglishDigits())
    }

    @Test
    fun serviceEvaluation_detectsStatusesCorrectly() {
        val part = ServicePartEntity(
            id = 1,
            name = "روغن موتور",
            partType = TruckPartType.ENGINE.name,
            intervalKm = 15_000L,
            lastPerformedKm = 300_000L,
            nextDueKm = 315_000L
        )
        assertEquals(PartStatus.NORMAL, TruckCalculators.evaluateService(part, 305_000L, 300.0).status)
        assertEquals(PartStatus.SOON, TruckCalculators.evaluateService(part, 313_800L, 300.0).status)
        assertEquals(PartStatus.DUE, TruckCalculators.evaluateService(part, 314_900L, 300.0).status)
        assertEquals(PartStatus.OVERDUE, TruckCalculators.evaluateService(part, 315_600L, 300.0).status)
    }

    @Test
    fun fuelLogs_computeLitersPer100AndDetectSpike() {
        val logs = listOf(
            FuelLogEntity(id = 1, liters = 300.0, amount = 100_000L, odometerKm = 100_000L, dateMillis = 1000L),
            FuelLogEntity(id = 2, liters = 300.0, amount = 100_000L, odometerKm = 101_000L, dateMillis = 2000L), // 30 L/100km
            FuelLogEntity(id = 3, liters = 300.0, amount = 100_000L, odometerKm = 102_000L, dateMillis = 3000L), // 30 L/100km
            FuelLogEntity(id = 4, liters = 500.0, amount = 200_000L, odometerKm = 103_000L, dateMillis = 4000L)  // 50 L/100km -> Spike!
        )
        val (evaluated, avg) = TruckCalculators.evaluateFuelLogs(logs)
        assertEquals(36.666, avg!!, 0.1)
        assertTrue(evaluated.first().isSpike) // newest is id=4 (50 >= 36.66 * 1.2 = 44.0)
        assertFalse(evaluated[1].isSpike)
    }

    @Test
    fun documentStatus_respects30And7DayThresholds() {
        val now = 1_700_000_000_000L
        val doc40 = DocumentEntity(id = 1, title = "بیمه", expiryDateMillis = now + TimeUnit.DAYS.toMillis(40))
        val doc20 = DocumentEntity(id = 2, title = "معاینه", expiryDateMillis = now + TimeUnit.DAYS.toMillis(20))
        val doc5 = DocumentEntity(id = 3, title = "کارت هوشمند", expiryDateMillis = now + TimeUnit.DAYS.toMillis(5))
        val docPast = DocumentEntity(id = 4, title = "گواهینامه", expiryDateMillis = now - TimeUnit.DAYS.toMillis(2))

        assertEquals(PartStatus.NORMAL, TruckCalculators.evaluateDocumentStatus(doc40, now).first)
        assertEquals(PartStatus.SOON, TruckCalculators.evaluateDocumentStatus(doc20, now).first)
        assertEquals(PartStatus.DUE, TruckCalculators.evaluateDocumentStatus(doc5, now).first)
        assertEquals(PartStatus.OVERDUE, TruckCalculators.evaluateDocumentStatus(docPast, now).first)
    }
}
