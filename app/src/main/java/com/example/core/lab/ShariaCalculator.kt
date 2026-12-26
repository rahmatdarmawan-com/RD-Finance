package com.example.core.lab

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

enum class ZakatType(
    val labelId: String,
    val shortLabel: String,
    val amountLabel: String,
    val secondaryLabel: String,
    val thresholdInfo: String
) {
    FITRAH(
        labelId = "Zakat fitrah",
        shortLabel = "Fitrah",
        amountLabel = "Berapa orang yang dibayarkan?",
        secondaryLabel = "Takaran beras per orang",
        thresholdInfo = "Asalnya satu sha’ makanan pokok per jiwa (HR. Bukhari dan Muslim). Ukuran kg berbeda menurut bahan dan panduan daerah."
    ),
    GOLD(
        labelId = "Zakat emas",
        shortLabel = "Emas",
        amountLabel = "Berat emas yang dimiliki (gram)",
        secondaryLabel = "Harga emas per gram (opsional)",
        thresholdInfo = "Nisab 85 gram emas, zakat 2,5%."
    ),
    SILVER(
        labelId = "Zakat perak",
        shortLabel = "Perak",
        amountLabel = "Berat perak yang dimiliki (gram)",
        secondaryLabel = "Harga perak per gram (opsional)",
        thresholdInfo = "Nisab 595 gram perak, zakat 2,5%."
    ),
    SAVINGS(
        labelId = "Zakat uang / tabungan",
        shortLabel = "Uang/Tabungan",
        amountLabel = "Total uang dan tabungan (Rp)",
        secondaryLabel = "Harga emas per gram untuk nisab (Rp)",
        thresholdInfo = "Nisab = nilai 85 gram emas; kadar 2,5%."
    ),
    TRADE(
        labelId = "Zakat harta dagangan",
        shortLabel = "Dagangan",
        amountLabel = "Nilai uang + stok dagangan + piutang (Rp)",
        secondaryLabel = "Harga emas per gram untuk nisab (Rp)",
        thresholdInfo = "Harta bersih usaha dengan nisab emas 85 gram."
    );

    val isGrams: Boolean get() = this == GOLD || this == SILVER
}

enum class FitrahMeasure(val kg: Double, val labelId: String) {
    STANDARD_2_5(2.5, "2,5 kg — acuan BAZNAS Indonesia"),
    ALT_3_0(3.0, "3 kg — perkiraan lain, konfirmasi amil")
}

data class ZakatCalculationResult(
    val title: String,
    val primaryValue: String,
    val detail: String,
    val isError: Boolean = false,
    val isPayableNow: Boolean = false
)

enum class DeceasedSex(val labelId: String) {
    MALE("Laki-laki"),
    FEMALE("Perempuan")
}

data class WarisEstateInput(
    val deceasedSex: DeceasedSex?,
    val grossEstateMinor: Long,
    val funeralCostMinor: Long,
    val debtsMinor: Long,
    val willMinor: Long,
    val otherPropertyMinor: Long
)

data class WarisEstateValidation(
    val isValid: Boolean,
    val estateBeforeWillMinor: Long = 0L,
    val netEstateMinor: Long = 0L,
    val errorTitle: String? = null,
    val errorMessage: String? = null
)

data class WarisHeirsInput(
    val spouses: Int = 0,
    val hasFather: Boolean = false,
    val hasMother: Boolean = false,
    val sons: Int = 0,
    val daughters: Int = 0,
    val grandsons: Int = 0,
    val granddaughters: Int = 0,
    val hasGrandfather: Boolean = false,
    val hasGrandmaMaternal: Boolean = false,
    val hasGrandmaPaternal: Boolean = false,
    val fullBrothers: Int = 0,
    val fullSisters: Int = 0,
    val paternalBrothers: Int = 0,
    val paternalSisters: Int = 0,
    val maternalBrothers: Int = 0,
    val maternalSisters: Int = 0,
    val nephews: Int = 0,
    val uncles: Int = 0
)

data class HeirShareRow(
    val name: String,
    val count: Int,
    val fractionText: String,
    val percentText: String,
    val totalAmountMinor: Long,
    val perPersonMinor: Long,
    val extraRp1Count: Int,
    val detail: String
)

data class WarisCalculationResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val netEstateMinor: Long = 0L,
    val rows: List<HeirShareRow> = emptyList(),
    val appliedAwl: Boolean = false,
    val appliedRadd: Boolean = false,
    val allocatedTotalMinor: Long = 0L,
    val methodNote: String = ""
)

/**
 * Exact rational number backed by [BigInteger] for Faraid calculations,
 * matching RD Sharia V9.1 exact arithmetic.
 */
data class Rational private constructor(val n: BigInteger, val d: BigInteger) {
    operator fun plus(other: Rational): Rational = of(n * other.d + other.n * d, d * other.d)
    operator fun minus(other: Rational): Rational = of(n * other.d - other.n * d, d * other.d)
    operator fun times(other: Rational): Rational = of(n * other.n, d * other.d)
    operator fun div(other: Rational): Rational = of(n * other.d, d * other.n)
    operator fun compareTo(other: Rational): Int = (n * other.d).compareTo(other.n * d)

    fun toFractionString(): String = if (d == BigInteger.ONE) n.toString() else "$n/$d"

    fun toPercentId(): String {
        val scaled = BigDecimal(n).multiply(BigDecimal(100))
            .divide(BigDecimal(d), 2, RoundingMode.HALF_UP)
        return ShariaCalculator.formatNumberId(scaled.toDouble(), 2) + "%"
    }

    companion object {
        val ZERO: Rational = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE: Rational = Rational(BigInteger.ONE, BigInteger.ONE)

        fun of(num: Long, den: Long = 1L): Rational =
            of(BigInteger.valueOf(num), BigInteger.valueOf(den))

        fun of(num: Int, den: Int = 1): Rational =
            of(BigInteger.valueOf(num.toLong()), BigInteger.valueOf(den.toLong()))

        fun of(num: BigInteger, den: BigInteger): Rational {
            require(den != BigInteger.ZERO) { "Zero divisor" }
            var rn = num
            var rd = den
            if (rd < BigInteger.ZERO) {
                rn = -rn
                rd = -rd
            }
            val g = rn.abs().gcd(rd)
            val divisor = if (g == BigInteger.ZERO) BigInteger.ONE else g
            return Rational(rn / divisor, rd / divisor)
        }
    }
}

/**
 * Deterministic educational Sharia engine aligned with RD Sharia V9.1
 * (sharia.rahmatdarmawan.com):
 * - 5 Zakat forms (fitrah, gold, silver, savings, trade) with no hardcoded market prices.
 * - Full Faraid/Waris engine using exact BigInteger rationals, blocking rules,
 *   Umariyyatain, Mushtaraka, Aul, Radd, merged fixed+residuary groups, and
 *   largest-remainder distribution to the exact last rupiah.
 */
object ShariaCalculator {

    private const val NISAB_GOLD_GRAMS = 85.0
    private const val NISAB_SILVER_GRAMS = 595.0
    private const val ZAKAT_RATE = 0.025
    private const val MAX_MONEY = 1_000_000_000_000_000.0
    private const val MAX_HEIR_COUNT = 300
    private const val MAX_FITRAH_PEOPLE = 100_000

    private val idSymbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val idInputRegex = Regex("""^(?:\d{1,3}(?:\.\d{3})+|\d+)(?:,\d+)?$""")

    fun formatNumberId(value: Double, decimals: Int = 0): String {
        val pattern = if (decimals > 0) {
            "#,##0." + "0".repeat(decimals)
        } else {
            "#,##0"
        }
        return DecimalFormat(pattern, idSymbols).format(value)
    }

    fun formatRupiahId(value: Long): String {
        return "Rp${formatNumberId(value.toDouble(), 0)}"
    }

    /**
     * Parses Indonesian-formatted numeric input (e.g., "150.000.000" or "85,5").
     * Blank input resolves to 0.0, matching RD Sharia V9.1.
     */
    fun parseIdNumber(raw: String): Double? {
        val clean = raw.trim().replace(" ", "").replace("\u00A0", "")
        if (clean.isEmpty()) return 0.0
        if (!idInputRegex.matches(clean)) return null
        return clean.replace(".", "").replace(",", ".").toDoubleOrNull()
    }

    fun parseIdWholeNumber(raw: String, max: Int = MAX_HEIR_COUNT): Int? {
        val parsed = parseIdNumber(raw) ?: return null
        if (parsed < 0.0 || parsed > max.toDouble() || parsed % 1.0 != 0.0) return null
        return parsed.toInt()
    }

    fun parseIdMoney(raw: String): Long? {
        val parsed = parseIdNumber(raw) ?: return null
        if (!parsed.isFinite() || parsed < 0.0 || parsed > MAX_MONEY || parsed % 1.0 != 0.0) return null
        return parsed.toLong()
    }

    /**
     * Calculates Zakat matching RD Sharia V9.1 exact messages and rules.
     * Note: No default gold/silver prices are pre-filled.
     */
    fun calculateZakat(
        type: ZakatType,
        peopleRaw: String = "",
        fitrahMeasure: FitrahMeasure = FitrahMeasure.STANDARD_2_5,
        amountRaw: String = "",
        pricePerGramRaw: String = "",
        shortTermDebtRaw: String = "",
        haulReached: Boolean = false
    ): ZakatCalculationResult {
        if (type == ZakatType.FITRAH) {
            val people = parseIdWholeNumber(peopleRaw, MAX_FITRAH_PEOPLE)
            if (people == null || people <= 0) {
                return ZakatCalculationResult(
                    title = "Periksa jumlah jiwa",
                    primaryValue = "—",
                    detail = "Isi jumlah orang mulai dari 1.",
                    isError = true
                )
            }
            val totalKg = people * fitrahMeasure.kg
            val decimals = if (totalKg % 1.0 != 0.0) 1 else 0
            return ZakatCalculationResult(
                title = "Zakat fitrah yang disiapkan",
                primaryValue = "${formatNumberId(totalKg, decimals)} kg",
                detail = "Untuk ${formatNumberId(people.toDouble(), 0)} jiwa × ${formatNumberId(fitrahMeasure.kg, 1)} kg makanan pokok.",
                isError = false,
                isPayableNow = true
            )
        }

        val amount = parseIdNumber(amountRaw)
        val pricePerGram = parseIdNumber(pricePerGramRaw)
        val debt = parseIdNumber(shortTermDebtRaw)
        if (amount == null || pricePerGram == null || debt == null ||
            amount < 0 || pricePerGram < 0 || debt < 0 ||
            amount > MAX_MONEY || pricePerGram > MAX_MONEY || debt > MAX_MONEY
        ) {
            return ZakatCalculationResult(
                title = "Periksa angka",
                primaryValue = "—",
                detail = "Gunakan angka seperti 150.000.000 atau desimal dengan koma seperti 85,5.",
                isError = true
            )
        }

        val net = if (type == ZakatType.TRADE) amount - debt else amount
        if (net < 0.0) {
            return ZakatCalculationResult(
                title = "Periksa utang",
                primaryValue = "—",
                detail = "Utang tidak boleh melebihi nilai barang dan kas yang diisikan.",
                isError = true
            )
        }

        val isGold = type == ZakatType.GOLD
        val isSilver = type == ZakatType.SILVER
        val isGrams = isGold || isSilver
        val thresholdGrams = when {
            isGold -> NISAB_GOLD_GRAMS
            isSilver -> NISAB_SILVER_GRAMS
            else -> NISAB_GOLD_GRAMS
        }

        if (amount <= 0.0) {
            return ZakatCalculationResult(
                title = "Isi jumlah harta",
                primaryValue = "—",
                detail = "Masukkan berat atau jumlah harta yang dimiliki.",
                isError = true
            )
        }

        if (!isGrams && pricePerGram <= 0.0) {
            return ZakatCalculationResult(
                title = "Isi harga emas acuan",
                primaryValue = "—",
                detail = "Masukkan harga satu gram emas dalam rupiah untuk menghitung batas nisab 85 gram.",
                isError = true
            )
        }

        val passed = if (isGrams) amount >= thresholdGrams else net >= NISAB_GOLD_GRAMS * pricePerGram
        val due = if (isGrams) amount * ZAKAT_RATE else net * ZAKAT_RATE

        if (!passed || !haulReached) {
            val detail = if (!passed) {
                "Harta yang dimasukkan belum mencapai nisab."
            } else {
                val estimate = if (isGrams) {
                    "${formatNumberId(due, 2)} gram"
                } else {
                    formatRupiahId(due.roundToLong())
                }
                "Harta belum dimiliki selama satu tahun Hijriah. Bila satu tahun telah terpenuhi, perkiraannya $estimate."
            }
            return ZakatCalculationResult(
                title = "Zakat yang wajib dibayar sekarang",
                primaryValue = if (isGrams) "0 gram" else "Rp0",
                detail = detail,
                isError = false,
                isPayableNow = false
            )
        }

        val resultValue = if (isGrams) {
            val base = "${formatNumberId(due, 2)} gram"
            if (pricePerGram > 0.0) "$base • ${formatRupiahId((due * pricePerGram).roundToLong())}" else base
        } else {
            formatRupiahId(due.roundToLong())
        }

        val detail = if (isGrams) {
            val amountDec = if (amount % 1.0 != 0.0) 2 else 0
            "Kadar 2,5% × ${formatNumberId(amount, amountDec)} gram; nisab ${formatNumberId(thresholdGrams, 0)} gram."
        } else {
            val nisabNote = if (pricePerGram > 0.0) {
                "nisab ${formatRupiahId((NISAB_GOLD_GRAMS * pricePerGram).roundToLong())}"
            } else {
                "nisab setara harga 85 gram emas"
            }
            "Kadar 2,5% × ${formatRupiahId(net.roundToLong())}; $nisabNote."
        }

        return ZakatCalculationResult(
            title = "Perkiraan zakat yang dibayarkan",
            primaryValue = resultValue,
            detail = detail,
            isError = false,
            isPayableNow = true
        )
    }

    fun validateEstate(input: WarisEstateInput): WarisEstateValidation {
        if (input.deceasedSex == null) {
            return WarisEstateValidation(
                isValid = false,
                errorTitle = "Pilih jenis kelamin pewaris",
                errorMessage = "Pilih laki-laki atau perempuan untuk menentukan bagian pasangan."
            )
        }
        val before = input.grossEstateMinor - input.funeralCostMinor - input.debtsMinor - input.otherPropertyMinor
        if (before <= 0L) {
            return WarisEstateValidation(
                isValid = false,
                errorTitle = "Periksa isian Anda",
                errorMessage = "Harta setelah biaya dan utang harus lebih dari nol."
            )
        }
        if (input.willMinor.toDouble() > before.toDouble() / 3.0 + 0.001) {
            return WarisEstateValidation(
                isValid = false,
                errorTitle = "Periksa isian Anda",
                errorMessage = "Wasiat yang bukan untuk ahli waris dibatasi sepertiga harta setelah biaya dan utang."
            )
        }
        val net = before - input.willMinor
        if (net <= 0L) {
            return WarisEstateValidation(
                isValid = false,
                errorTitle = "Periksa isian Anda",
                errorMessage = "Harta bersih tidak boleh nol."
            )
        }
        return WarisEstateValidation(
            isValid = true,
            estateBeforeWillMinor = before,
            netEstateMinor = net
        )
    }

    /**
     * Exact RD Sharia V9.1 Faraid/Waris engine using [Rational] arithmetic.
     */
    fun calculateWaris(
        estateInput: WarisEstateInput,
        heirs: WarisHeirsInput
    ): WarisCalculationResult {
        val estateCheck = validateEstate(estateInput)
        if (!estateCheck.isValid) {
            return WarisCalculationResult(
                success = false,
                errorMessage = estateCheck.errorMessage ?: "Periksa angka harta dan kewajiban."
            )
        }
        val sex = estateInput.deceasedSex!!
        val estate = estateCheck.netEstateMinor

        val maxSpouses = if (sex == DeceasedSex.MALE) 4 else 1
        if (heirs.spouses < 0 || heirs.spouses > maxSpouses) {
            return WarisCalculationResult(
                success = false,
                errorMessage = "Periksa jumlah suami/istri."
            )
        }

        val allCounts = listOf(
            heirs.sons, heirs.daughters, heirs.grandsons, heirs.granddaughters,
            heirs.fullBrothers, heirs.fullSisters, heirs.paternalBrothers, heirs.paternalSisters,
            heirs.maternalBrothers, heirs.maternalSisters, heirs.nephews, heirs.uncles
        )
        if (allCounts.any { it < 0 || it > MAX_HEIR_COUNT }) {
            return WarisCalculationResult(
                success = false,
                errorMessage = "Jumlah ahli waris harus berupa angka bulat yang tidak negatif."
            )
        }

        val f = heirs.hasFather
        val m = heirs.hasMother
        val gf = heirs.hasGrandfather && !f
        val gMat = heirs.hasGrandmaMaternal && !m
        val gPat = heirs.hasGrandmaPaternal && !m && !f

        val child = heirs.sons + heirs.daughters > 0
        val descendant = child || heirs.grandsons + heirs.granddaughters > 0
        val maleDesc = heirs.sons + heirs.grandsons > 0
        val siblingCount = heirs.fullBrothers + heirs.fullSisters +
            heirs.paternalBrothers + heirs.paternalSisters +
            heirs.maternalBrothers + heirs.maternalSisters

        data class Group(
            var key: String,
            val count: Int,
            var share: Rational,
            var why: String,
            val type: String
        )

        val groups = mutableListOf<Group>()
        var fixedSum = Rational.ZERO

        fun push(key: String, count: Int, share: Rational, why: String, type: String = "fixed") {
            if (count <= 0 || share.n == BigInteger.ZERO) return
            groups.add(Group(key, count, share, why, type))
            if (type != "residue") {
                fixedSum += share
            }
        }

        fun fixed(key: String, count: Int, num: Int, den: Int, why: String) {
            push(key, count, Rational.of(num, den), why, "fixed")
        }

        fun residue(key: String, count: Int, q: Rational, why: String) {
            push(key, count, q, why, "residue")
        }

        // 1. Spouse
        if (heirs.spouses > 0) {
            if (sex == DeceasedSex.MALE) {
                fixed("Istri", heirs.spouses, 1, if (descendant) 8 else 4, "QS An-Nisa’ 4:12: bagian istri.")
            } else {
                fixed("Suami", 1, 1, if (descendant) 4 else 2, "QS An-Nisa’ 4:12: bagian suami.")
            }
        }

        // 2. Mother (including Umariyyatain)
        val umar = f && m && heirs.spouses > 0 && !descendant && siblingCount < 2
        if (m) {
            when {
                descendant || siblingCount >= 2 ->
                    fixed("Ibu", 1, 1, 6, "QS An-Nisa’ 4:11: ibu mendapat 1/6.")
                umar -> {
                    val spousePart = if (sex == DeceasedSex.MALE) Rational.of(1, 4) else Rational.of(1, 2)
                    push(
                        "Ibu",
                        1,
                        (Rational.ONE - spousePart) / Rational.of(3),
                        "Kasus Umariyyatain: ibu mendapat 1/3 dari sisa setelah pasangan.",
                        "fixed"
                    )
                }
                else -> fixed("Ibu", 1, 1, 3, "QS An-Nisa’ 4:11: bagian ibu.")
            }
        }

        // 3. Qualifying grandmothers
        val grannies = (if (gMat) 1 else 0) + (if (gPat) 1 else 0)
        if (grannies > 0) {
            push("Nenek", grannies, Rational.of(1, 6), "Bagian nenek yang memenuhi syarat: 1/6 bersama.", "fixed")
        }

        // 4. Father & Grandfather fixed 1/6 when descendants exist
        if (f && descendant) {
            fixed("Ayah", 1, 1, 6, "QS An-Nisa’ 4:11: ayah mendapat 1/6 jika ada keturunan.")
        }
        if (gf && descendant) {
            fixed("Kakek dari ayah", 1, 1, 6, "Bagian kakek sebagai pengganti ayah pada ketentuan yang dipakai.")
        }

        // 5. Daughters without sons
        if (heirs.sons == 0 && heirs.daughters > 0) {
            fixed(
                "Anak perempuan",
                heirs.daughters,
                if (heirs.daughters == 1) 1 else 2,
                if (heirs.daughters == 1) 2 else 3,
                "QS An-Nisa’ 4:11: bagian anak perempuan tanpa anak laki-laki."
            )
        }

        // 6. Granddaughters through sons
        val hasMaleGrand = heirs.sons == 0 && heirs.grandsons > 0
        if (heirs.sons == 0 && !hasMaleGrand && heirs.granddaughters > 0) {
            if (heirs.daughters == 0) {
                fixed(
                    "Cucu perempuan dari putra",
                    heirs.granddaughters,
                    if (heirs.granddaughters == 1) 1 else 2,
                    if (heirs.granddaughters == 1) 2 else 3,
                    "Bagian cucu perempuan melalui putra."
                )
            } else if (heirs.daughters == 1) {
                fixed(
                    "Cucu perempuan dari putra",
                    heirs.granddaughters,
                    1,
                    6,
                    "Penyempurna bagian 2/3 bersama satu anak perempuan."
                )
            }
        }

        // 7. Maternal siblings (including Mushtaraka)
        val hasAncestor = f || gf
        if (!descendant && !hasAncestor) {
            val uter = heirs.maternalBrothers + heirs.maternalSisters
            val mushtaraka = sex == DeceasedSex.FEMALE && heirs.spouses == 1 && m && uter >= 2 && heirs.fullBrothers > 0
            if (mushtaraka) {
                val all = uter + heirs.fullBrothers + heirs.fullSisters
                push(
                    "Saudara seibu",
                    uter,
                    Rational.of(uter, 3 * all),
                    "Kasus mushtaraka: saudara seibu dan kandung berbagi 1/3 secara setara.",
                    "fixed"
                )
                push(
                    "Saudara laki-laki kandung",
                    heirs.fullBrothers,
                    Rational.of(heirs.fullBrothers, 3 * all),
                    "Mushtaraka: bagian bersama 1/3 secara setara.",
                    "fixed"
                )
                if (heirs.fullSisters > 0) {
                    push(
                        "Saudara perempuan kandung",
                        heirs.fullSisters,
                        Rational.of(heirs.fullSisters, 3 * all),
                        "Mushtaraka: bagian bersama 1/3 secara setara.",
                        "fixed"
                    )
                }
            } else if (uter > 0) {
                fixed(
                    "Saudara seibu",
                    uter,
                    1,
                    if (uter == 1) 6 else 3,
                    "QS An-Nisa’ 4:12: saudara seibu mendapat bagian sama rata."
                )
            }
        }

        // 8. Full sisters
        val fullBlocked = hasAncestor || maleDesc
        val fullFemaleAsaba = !fullBlocked && heirs.fullBrothers == 0 && heirs.fullSisters > 0 &&
            (heirs.daughters > 0 || heirs.granddaughters > 0)
        if (!fullBlocked && heirs.fullBrothers == 0 && heirs.fullSisters > 0 && !fullFemaleAsaba) {
            fixed(
                "Saudara perempuan kandung",
                heirs.fullSisters,
                if (heirs.fullSisters == 1) 1 else 2,
                if (heirs.fullSisters == 1) 2 else 3,
                "QS An-Nisa’ 4:176: bagian saudara perempuan."
            )
        }

        // 9. Paternal half sisters
        val paternalBlocked = hasAncestor || maleDesc || heirs.fullBrothers > 0 || fullFemaleAsaba
        if (!paternalBlocked && heirs.paternalBrothers == 0 && heirs.paternalSisters > 0 && heirs.fullSisters <= 1) {
            if (heirs.fullSisters == 0 && !descendant) {
                fixed(
                    "Saudara perempuan seayah",
                    heirs.paternalSisters,
                    if (heirs.paternalSisters == 1) 1 else 2,
                    if (heirs.paternalSisters == 1) 2 else 3,
                    "Bagian saudara perempuan seayah ketika tidak ada penghalang."
                )
            } else if (heirs.fullSisters == 1 && !descendant) {
                fixed(
                    "Saudara perempuan seayah",
                    heirs.paternalSisters,
                    1,
                    6,
                    "Melengkapi bagian saudara perempuan kandung menjadi 2/3."
                )
            }
        }

        // 10. Residuary (Asabah) priority
        val residueKind = when {
            heirs.sons > 0 -> "children"
            heirs.grandsons > 0 -> "grandchildren"
            f -> "father"
            gf -> "grandfather"
            heirs.fullBrothers > 0 -> "fullsiblings"
            fullFemaleAsaba -> "fullsisters"
            heirs.paternalBrothers > 0 -> "paternalsiblings"
            !paternalBlocked && heirs.paternalSisters > 0 && descendant -> "paternalsisters"
            heirs.nephews > 0 -> "nephews"
            heirs.uncles > 0 -> "uncles"
            else -> ""
        }

        var adjustedAwl = false
        var returnedRadd = false

        if (fixedSum > Rational.ONE) {
            adjustedAwl = true
            groups.forEach { it.share = it.share / fixedSum }
        } else {
            val left = Rational.ONE - fixedSum
            if (left.n > BigInteger.ZERO) {
                when (residueKind) {
                    "children" -> {
                        val units = 2 * heirs.sons + heirs.daughters
                        residue("Anak laki-laki", heirs.sons, left * Rational.of(2 * heirs.sons, units), "Anak laki-laki : anak perempuan = 2 : 1.")
                        if (heirs.daughters > 0) {
                            residue("Anak perempuan", heirs.daughters, left * Rational.of(heirs.daughters, units), "Bagian sisa, perbandingan laki-laki dan perempuan 2 : 1.")
                        }
                    }
                    "grandchildren" -> {
                        val units = 2 * heirs.grandsons + heirs.granddaughters
                        residue("Cucu laki-laki dari putra", heirs.grandsons, left * Rational.of(2 * heirs.grandsons, units), "Cucu laki-laki dari garis putra sebagai penerima sisa.")
                        if (heirs.granddaughters > 0) {
                            residue("Cucu perempuan dari putra", heirs.granddaughters, left * Rational.of(heirs.granddaughters, units), "Sisa dibagi dengan perbandingan 2 : 1.")
                        }
                    }
                    "father" -> residue("Ayah (sisa)", 1, left, "Ayah menerima sisa sesudah bagian tetap.")
                    "grandfather" -> residue("Kakek dari ayah (sisa)", 1, left, "Kakek penerima sisa ketika ayah tidak ada.")
                    "fullsiblings" -> {
                        val units = 2 * heirs.fullBrothers + heirs.fullSisters
                        residue("Saudara laki-laki kandung", heirs.fullBrothers, left * Rational.of(2 * heirs.fullBrothers, units), "Saudara kandung: laki-laki dan perempuan 2 : 1.")
                        if (heirs.fullSisters > 0) {
                            residue("Saudara perempuan kandung", heirs.fullSisters, left * Rational.of(heirs.fullSisters, units), "Saudara kandung: laki-laki dan perempuan 2 : 1.")
                        }
                    }
                    "fullsisters" -> residue("Saudara perempuan kandung (sisa)", heirs.fullSisters, left, "Saudara perempuan kandung menerima sisa bersama anak perempuan.")
                    "paternalsiblings" -> {
                        val units = 2 * heirs.paternalBrothers + heirs.paternalSisters
                        residue("Saudara laki-laki seayah", heirs.paternalBrothers, left * Rational.of(2 * heirs.paternalBrothers, units), "Saudara seayah sebagai penerima sisa.")
                        if (heirs.paternalSisters > 0) {
                            residue("Saudara perempuan seayah", heirs.paternalSisters, left * Rational.of(heirs.paternalSisters, units), "Sisa dibagi 2 : 1.")
                        }
                    }
                    "paternalsisters" -> residue("Saudara perempuan seayah (sisa)", heirs.paternalSisters, left, "Penerima sisa bersama keturunan perempuan ketika memenuhi ketentuan.")
                    "nephews" -> residue("Keponakan laki-laki dari saudara kandung", heirs.nephews, left, "Penerima sisa dari kerabat laki-laki yang lebih jauh.")
                    "uncles" -> residue("Paman dari ayah", heirs.uncles, left, "Penerima sisa pada lapis kerabat yang relevan.")
                    else -> if (fixedSum.n > BigInteger.ZERO) {
                        returnedRadd = true
                        groups.forEach { it.share = it.share / fixedSum }
                    }
                }
            }
        }

        // 11. Merge fixed and residuary entries for the same heir type
        fun mergeKey(k: String): String = k.replace(" (sisa)", "")
        val merged = mutableListOf<Group>()
        groups.forEach { g ->
            val mk = mergeKey(g.key)
            val existing = merged.firstOrNull { mergeKey(it.key) == mk }
            if (existing != null) {
                existing.share = existing.share + g.share
                existing.why = "${existing.why} ${g.why}"
            } else {
                g.key = mk
                merged.add(g)
            }
        }

        // 12. Verify sum == 1/1
        val checkSum = merged.fold(Rational.ZERO) { acc, g -> acc + g.share }
        if (checkSum.n == BigInteger.ZERO) {
            return WarisCalculationResult(
                success = false,
                errorMessage = "Masukkan ahli waris yang masih hidup."
            )
        }
        if (checkSum.n != checkSum.d) {
            return WarisCalculationResult(
                success = false,
                errorMessage = "Masukkan kerabat yang berhak menerima sisa, seperti saudara atau paman dari garis ayah."
            )
        }

        // 13. Exact rupiah allocation using BigInteger largest-remainder method
        val totalBi = BigInteger.valueOf(estate)
        val allocated = merged.map { g -> (totalBi * g.share.n) / g.share.d }.toMutableList()
        val used = allocated.fold(BigInteger.ZERO) { acc, v -> acc + v }
        val leftover = (totalBi - used).toInt()

        if (leftover > 0) {
            val remainders = merged.mapIndexed { idx, g ->
                val rem = (totalBi * g.share.n) % g.share.d
                Triple(idx, rem, g.share.d)
            }.sortedWith { a, b ->
                // Compare exact fractions remA/denA vs remB/denB descending
                (b.second * a.third).compareTo(a.second * b.third)
            }
            for (j in 0 until leftover) {
                val targetIndex = remainders[j % remainders.size].first
                allocated[targetIndex] = allocated[targetIndex] + BigInteger.ONE
            }
        }

        val rows = merged.mapIndexed { idx, g ->
            val groupTotal = allocated[idx].toLong()
            val perPerson = groupTotal / g.count.toLong()
            val extra = (groupTotal - perPerson * g.count.toLong()).toInt()
            HeirShareRow(
                name = g.key,
                count = g.count,
                fractionText = g.share.toFractionString(),
                percentText = g.share.toPercentId(),
                totalAmountMinor = groupTotal,
                perPersonMinor = perPerson,
                extraRp1Count = extra,
                detail = g.why
            )
        }

        val methodNote = when {
            adjustedAwl -> "Perhitungan menerapkan aul karena jumlah bagian tetap melampaui satu harta."
            returnedRadd -> "Perhitungan menggunakan radd agar sisa harta dibagikan proporsional menurut metode simulasi ini."
            else -> "Bagian tetap didahulukan, kemudian sisa diberikan kepada penerima asabah yang relevan."
        }

        return WarisCalculationResult(
            success = true,
            netEstateMinor = estate,
            rows = rows,
            appliedAwl = adjustedAwl,
            appliedRadd = returnedRadd,
            allocatedTotalMinor = allocated.fold(BigInteger.ZERO) { acc, v -> acc + v }.toLong(),
            methodNote = methodNote
        )
    }
}
