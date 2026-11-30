package com.example.domain

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.StatusDueOrange
import com.example.ui.theme.StatusNormalGreen
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusSoonYellow
import kotlinx.serialization.Serializable

enum class TruckPartType(val persianTitle: String, val shortTitle: String) {
    ENGINE("موتور و فیلترها", "موتور"),
    DRIVETRAIN("گیربکس و دیفرانسیل", "گیربکس"),
    BRAKES("سیستم ترمز", "ترمز"),
    TIRES("لاستیک‌ها", "لاستیک"),
    FUEL("سیستم سوخت و باک", "سوخت"),
    CABIN_DOCS("کابین، برق و مدارک", "کابین")
}

enum class PartStatus(val persianLabel: String, val color: Color, val priority: Int) {
    OVERDUE("عقب‌افتاده", StatusOverdueRed, 0),
    DUE("رسیده", StatusDueOrange, 1),
    SOON("نزدیک موعد", StatusSoonYellow, 2),
    NORMAL("عادی", StatusNormalGreen, 3)
}

enum class ExpenseCategory(val persianTitle: String) {
    PARTS("قطعات"),
    LABOR("دستمزد"),
    SERVICE("سرویس"),
    REPAIR("تعمیر"),
    OIL_FILTER("روغن و فیلتر"),
    TIRES("لاستیک"),
    FUEL("سوخت"),
    OTHER("سایر")
}

enum class TirePosition(val persianTitle: String) {
    FRONT_LEFT("جلو چپ"),
    FRONT_RIGHT("جلو راست"),
    DRIVE_LEFT_OUTER("دوبل عقب چپ بیرون"),
    DRIVE_LEFT_INNER("دوبل عقب چپ داخل"),
    DRIVE_RIGHT_OUTER("دوبل عقب راست بیرون"),
    DRIVE_RIGHT_INNER("دوبل عقب راست داخل"),
    REAR_AXLE_LEFT("اکسل عقب چپ"),
    REAR_AXLE_RIGHT("اکسل عقب راست")
}

@Serializable
data class TruckCatalogPreset(
    val brand: String,
    val models: List<String>
)

object TruckCatalog {
    val presets = listOf(
        TruckCatalogPreset("ولوو", listOf("FH500", "FH480", "FH460", "FH440", "FH420", "FM460")),
        TruckCatalogPreset("اسکانیا", listOf("R450", "R500", "S500", "G410", "G450", "R420")),
        TruckCatalogPreset("مرسدس بنز", listOf("آکتروس 1848", "آکتروس 1844", "آکسور 1843", "آتگو", "1924 / مایلر")),
        TruckCatalogPreset("داف", listOf("XF480", "XF460", "XF530", "CF440")),
        TruckCatalogPreset("فاو (FAW)", listOf("J6 420", "J6 460", "J7 550", "تک‌محور 380")),
        TruckCatalogPreset("فوتون", listOf("اومان H4 430", "اومان H5 490")),
        TruckCatalogPreset("رنو", listOf("T480", "T460", "پریمیوم 460")),
        TruckCatalogPreset("مان", listOf("TGX 18.480", "TGX 18.500", "TGS 18.440")),
        TruckCatalogPreset("ایسوزو / آمیکو / دیگر", listOf("آمیکو 1929", "دنگ‌فنگ KX480", "جک 460", "سایر"))
    )

    val defaultDocuments = listOf(
        "بیمه شخص ثالث",
        "بیمه بدنه",
        "معاینه فنی",
        "کارت هوشمند",
        "گواهینامه"
    )
}
