package com.example.core.lab

import java.util.UUID

enum class GoalCategory(val labelId: String) {
    EMERGENCY("Dana Darurat"),
    EDUCATION("Pendidikan"),
    HOUSE("Rumah / DP"),
    WORSHIP("Ibadah"),
    VEHICLE("Kendaraan"),
    TRAVEL("Liburan"),
    CUSTOM("Lainnya");

    companion object {
        fun fromCode(code: String): GoalCategory =
            entries.firstOrNull { it.name == code } ?: CUSTOM
    }
}

data class GoalItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: GoalCategory = GoalCategory.EMERGENCY,
    val targetMinor: Long,
    val savedMinor: Long = 0L,
    val targetDateLabel: String = "",
    val note: String = "",
    val createdAtUtc: Long = System.currentTimeMillis()
) {
    val progressRatio: Float
        get() = if (targetMinor <= 0L) 0f else (savedMinor.toDouble() / targetMinor.toDouble()).toFloat().coerceIn(0f, 1f)

    val remainingMinor: Long
        get() = (targetMinor - savedMinor).coerceAtLeast(0L)

    val isCompleted: Boolean
        get() = targetMinor > 0L && savedMinor >= targetMinor
}

enum class RabItemStatus(val labelId: String) {
    DRAFT("Rencana"),
    DP("DP / Termin"),
    PAID("Lunas");

    companion object {
        fun fromCode(code: String): RabItemStatus =
            entries.firstOrNull { it.name == code } ?: DRAFT
    }
}

data class RabItem(
    val id: String = UUID.randomUUID().toString(),
    val groupName: String,
    val itemName: String,
    val estimatedMinor: Long,
    val actualMinor: Long = 0L,
    val status: RabItemStatus = RabItemStatus.DRAFT,
    val note: String = ""
) {
    val varianceMinor: Long
        get() = estimatedMinor - actualMinor
}

data class ProjectRab(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val fundingSource: String = "Kas Utama",
    val downPaymentMinor: Long = 0L,
    val items: List<RabItem> = emptyList(),
    val createdAtUtc: Long = System.currentTimeMillis()
) {
    val totalEstimatedMinor: Long get() = items.sumOf { it.estimatedMinor }
    val totalActualMinor: Long get() = items.sumOf { it.actualMinor }
    val varianceMinor: Long get() = totalEstimatedMinor - totalActualMinor
    val realizationRatio: Float
        get() = if (totalEstimatedMinor <= 0L) 0f else (totalActualMinor.toDouble() / totalEstimatedMinor.toDouble()).toFloat().coerceIn(0f, 1f)
}

enum class VendorPaymentStatus(val labelId: String) {
    BOOKED("Booked"),
    DP("Sudah DP"),
    PAID("Lunas");

    companion object {
        fun fromCode(code: String): VendorPaymentStatus =
            entries.firstOrNull { it.name == code } ?: BOOKED
    }
}

data class WeddingVendor(
    val id: String = UUID.randomUUID().toString(),
    val category: String,
    val vendorName: String,
    val contractMinor: Long,
    val paidMinor: Long = 0L,
    val status: VendorPaymentStatus = VendorPaymentStatus.BOOKED,
    val dueLabel: String = ""
) {
    val remainingMinor: Long get() = (contractMinor - paidMinor).coerceAtLeast(0L)
}

data class WeddingPlan(
    val coupleTitle: String = "Rencana Pernikahan",
    val guestCount: Int = 200,
    val cateringPerPaxMinor: Long = 120_000L,
    val totalBudgetTargetMinor: Long = 100_000_000L,
    val vendors: List<WeddingVendor> = emptyList()
) {
    val estimatedCateringMinor: Long get() = guestCount.toLong().coerceAtLeast(0L) * cateringPerPaxMinor.coerceAtLeast(0L)
    val totalVendorContractMinor: Long get() = vendors.sumOf { it.contractMinor }
    val totalVendorPaidMinor: Long get() = vendors.sumOf { it.paidMinor }
    val totalVendorRemainingMinor: Long get() = (totalVendorContractMinor - totalVendorPaidMinor).coerceAtLeast(0L)
    val budgetDeltaMinor: Long get() = totalBudgetTargetMinor - totalVendorContractMinor
}

data class LabStoreData(
    val goals: List<GoalItem> = emptyList(),
    val projects: List<ProjectRab> = emptyList(),
    val weddingPlan: WeddingPlan = WeddingPlan()
)
