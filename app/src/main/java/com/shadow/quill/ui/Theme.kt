package com.shadow.quill.ui

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shadow.quill.R
import com.shadow.quill.domain.NoteColor

object QC {
    val Bg = Color(0xFFF3F5F8)
    val Ink = Color(0xFF1A2230)
    val Secondary = Color(0xFF516070)
    val Body = Color(0xFF2C3746)
    val Border = Color(0xFFDDE3EA)
    val ChipBorder = Color(0xFFCBD3DC)
    val Accent = Color(0xFF2A44D4)
    val AccentSoft = Color(0xFFEEF1FD)
    val AccentSoftBorder = Color(0xFFC9D1F7)
    val AccentDeep = Color(0xFF1F34A8)
    val Neutral = Color(0xFFE9EDF2)
    val Struck = Color(0xFF5B6878)
    val Danger = Color(0xFFB3261E)
}

fun NoteColor.tint(): Color = when (this) {
    NoteColor.SLATE -> Color(0xFFE3E8EF)
    NoteColor.SAGE -> Color(0xFFDDEAE5)
    NoteColor.SKY -> Color(0xFFD9E6F4)
    NoteColor.BLUSH -> Color(0xFFEBE2E8)
    NoteColor.WHITE -> Color(0xFFFFFFFF)
}

fun NoteColor.boxBorder(): Color = when (this) {
    NoteColor.SLATE -> Color(0xFF7A8697)
    NoteColor.SAGE -> Color(0xFF6B8379)
    NoteColor.SKY -> Color(0xFF6F8296)
    NoteColor.BLUSH -> Color(0xFF86798B)
    NoteColor.WHITE -> Color(0xFF7A8697)
}

/** Darker strip behind the colour picker and a hairline, derived from the note tint. */
fun NoteColor.barTint(): Color = when (this) {
    NoteColor.SLATE -> Color(0xFFD9E0E8)
    NoteColor.SAGE -> Color(0xFFD3E2DB)
    NoteColor.SKY -> Color(0xFFCEDDED)
    NoteColor.BLUSH -> Color(0xFFE1D6DE)
    NoteColor.WHITE -> Color(0xFFF3F5F8)
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)
val Grotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
)

val LocalMotion = staticCompositionLocalOf { false }

fun <T> FiniteAnimationSpec<T>.orSnap(enabled: Boolean): FiniteAnimationSpec<T> = if (enabled) this else snap()

@Composable
fun QuillTheme(motion: Boolean? = null, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val enabled = motion ?: remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter, color = QC.Ink)
    val type = Typography(
        displayLarge = base.displayLarge.inter(), displayMedium = base.displayMedium.inter(), displaySmall = base.displaySmall.inter(),
        headlineLarge = base.headlineLarge.inter(), headlineMedium = base.headlineMedium.inter(), headlineSmall = base.headlineSmall.inter(),
        titleLarge = base.titleLarge.inter(), titleMedium = base.titleMedium.inter(), titleSmall = base.titleSmall.inter(),
        bodyLarge = base.bodyLarge.inter(), bodyMedium = base.bodyMedium.inter(), bodySmall = base.bodySmall.inter(),
        labelLarge = base.labelLarge.inter(), labelMedium = base.labelMedium.inter(), labelSmall = base.labelSmall.inter(),
    )
    val scheme = lightColorScheme(
        primary = QC.Accent, onPrimary = Color.White, background = QC.Bg, onBackground = QC.Ink,
        surface = Color.White, onSurface = QC.Ink, surfaceVariant = QC.Neutral, onSurfaceVariant = QC.Secondary,
        outline = QC.Border, secondaryContainer = QC.Neutral, onSecondaryContainer = QC.Body,
        surfaceContainerHigh = Color.White, surfaceContainer = Color.White, surfaceTint = Color.White,
    )
    CompositionLocalProvider(LocalMotion provides enabled) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
