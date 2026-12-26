package com.example.core.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.domain.AccountKind
import com.example.ui.theme.ForestInk

data class InstitutionPreset(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val kind: AccountKind,
    val bgColor: Color,
    val fgColor: Color = Color.White,
    val accentBorder: Color = ForestInk
)

/**
 * Curated offline catalog of popular Indonesian banks, e-wallets, investment platforms,
 * and cash presets with vibrant monogram badges (zero external network fetches).
 */
object IndonesianInstitutions {

    val bankPresets: List<InstitutionPreset> = listOf(
        InstitutionPreset("bca", "BCA", "BCA", AccountKind.BANK, Color(0xFF00529C)),
        InstitutionPreset("bri", "BRI", "BRI", AccountKind.BANK, Color(0xFF003B73)),
        InstitutionPreset("mandiri", "Mandiri", "MDR", AccountKind.BANK, Color(0xFF003D79), Color(0xFFFFCA28)),
        InstitutionPreset("bni", "BNI", "BNI", AccountKind.BANK, Color(0xFFF15A22)),
        InstitutionPreset("bsi", "BSI (Syariah)", "BSI", AccountKind.BANK, Color(0xFF00A39D)),
        InstitutionPreset("cimb", "CIMB Niaga", "CIMB", AccountKind.BANK, Color(0xFF790008)),
        InstitutionPreset("permata", "PermataBank", "PRM", AccountKind.BANK, Color(0xFF00A651)),
        InstitutionPreset("danamon", "Danamon", "DNM", AccountKind.BANK, Color(0xFFE87722)),
        InstitutionPreset("btn", "BTN", "BTN", AccountKind.BANK, Color(0xFF004B8D)),
        InstitutionPreset("jago", "Bank Jago", "JGO", AccountKind.BANK, Color(0xFFFDB913), ForestInk),
        InstitutionPreset("seabank", "SeaBank", "SEA", AccountKind.BANK, Color(0xFFEE4D2D)),
        InstitutionPreset("blu", "blu by BCA Digital", "blu", AccountKind.BANK, Color(0xFF00A3E0)),
        InstitutionPreset("jenius", "Jenius (SMBC)", "JNS", AccountKind.BANK, Color(0xFF0099DA)),
        InstitutionPreset("muamalat", "Bank Muamalat", "BMT", AccountKind.BANK, Color(0xFF4B286D)),
        InstitutionPreset("mega", "Bank Mega", "MGA", AccountKind.BANK, Color(0xFF003A70)),
        InstitutionPreset("ocbc", "OCBC", "OCB", AccountKind.BANK, Color(0xFFDA291C)),
        InstitutionPreset("panin", "Panin Bank", "PNN", AccountKind.BANK, Color(0xFF0B5FA5)),
        InstitutionPreset("neocommerce", "Bank Neo (BNC)", "BNC", AccountKind.BANK, Color(0xFFFFD600), ForestInk)
    )

    val ewalletPresets: List<InstitutionPreset> = listOf(
        InstitutionPreset("gopay", "GoPay", "Go", AccountKind.EWALLET, Color(0xFF00AED6)),
        InstitutionPreset("ovo", "OVO", "OVO", AccountKind.EWALLET, Color(0xFF4C3494)),
        InstitutionPreset("dana", "DANA", "DANA", AccountKind.EWALLET, Color(0xFF118EEA)),
        InstitutionPreset("shopeepay", "ShopeePay", "SPay", AccountKind.EWALLET, Color(0xFFEE4D2D)),
        InstitutionPreset("linkaja", "LinkAja", "LAja", AccountKind.EWALLET, Color(0xFFE82529)),
        InstitutionPreset("isaku", "i.saku", "iSk", AccountKind.EWALLET, Color(0xFF00529C)),
        InstitutionPreset("astrapay", "AstraPay", "AP", AccountKind.EWALLET, Color(0xFF005CA9)),
        InstitutionPreset("motionpay", "MotionPay", "MP", AccountKind.EWALLET, Color(0xFFC62828))
    )

    val investmentPresets: List<InstitutionPreset> = listOf(
        InstitutionPreset("bibit", "Bibit", "BBT", AccountKind.INVESTMENT, Color(0xFF00AB6B)),
        InstitutionPreset("bareksa", "Bareksa", "BRK", AccountKind.INVESTMENT, Color(0xFF00529C)),
        InstitutionPreset("ajaib", "Ajaib", "AJB", AccountKind.INVESTMENT, Color(0xFF2962FF)),
        InstitutionPreset("stockbit", "Stockbit", "STB", AccountKind.INVESTMENT, Color(0xFF00AA13)),
        InstitutionPreset("pluang", "Pluang", "PLG", AccountKind.INVESTMENT, Color(0xFF00C853), ForestInk),
        InstitutionPreset("pegadaian", "Pegadaian Emas", "PGD", AccountKind.INVESTMENT, Color(0xFF006837))
    )

    val cashPresets: List<InstitutionPreset> = listOf(
        InstitutionPreset("tunai", "Dompet Tunai", "IDR", AccountKind.CASH, Color(0xFF174E38), Color(0xFFD9F0B2)),
        InstitutionPreset("kas_kecil", "Kas Kecil", "KAS", AccountKind.CASH, Color(0xFF3E6B48)),
        InstitutionPreset("brankas", "Brankas Rumah", "BRK", AccountKind.CASH, Color(0xFF5D4037))
    )

    val all: List<InstitutionPreset> = bankPresets + ewalletPresets + investmentPresets + cashPresets

    fun presetsForKind(kind: AccountKind): List<InstitutionPreset> = when (kind) {
        AccountKind.BANK -> bankPresets
        AccountKind.EWALLET -> ewalletPresets
        AccountKind.INVESTMENT -> investmentPresets
        AccountKind.CASH -> cashPresets
    }

    /** Matches an existing account name (e.g., "BCA Payroll" or "GoPay Utama") to a known preset badge. */
    fun matchByName(accountName: String, kind: AccountKind? = null): InstitutionPreset? {
        val lower = accountName.trim().lowercase()
        if (lower.isEmpty()) return null
        val pool = if (kind != null) presetsForKind(kind) + all else all
        return pool.firstOrNull { preset ->
            val nameToken = preset.displayName.substringBefore(" (").lowercase()
            lower == nameToken ||
                lower.startsWith("$nameToken ") ||
                lower.contains(" $nameToken") ||
                lower == preset.id
        }
    }
}

@Composable
fun InstitutionLogoBadge(
    preset: InstitutionPreset,
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp
) {
    Surface(
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = preset.bgColor,
        border = BorderStroke(1.25.dp, preset.accentBorder.copy(alpha = 0.25f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = preset.shortCode,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (preset.shortCode.length >= 4) 9.sp else 11.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = preset.fgColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
