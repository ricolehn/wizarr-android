package io.github.ricolehn.wizarr.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.ricolehn.wizarr.R

private fun inter(opticalSize: Float) =
    FontFamily(
        listOf(400, 500, 600, 700, 800).map { weight ->
            Font(
                resId = R.font.inter,
                weight = FontWeight(weight),
                variationSettings =
                    FontVariation.Settings(
                        FontVariation.weight(weight),
                        FontVariation.Setting("opsz", opticalSize),
                    ),
            )
        }
    )

val InterText = inter(opticalSize = 14f)
val InterDisplay = inter(opticalSize = 32f)

const val TabularFigures = "tnum"

private fun style(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: TextUnit = 0.em,
    family: FontFamily = InterText,
) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),

    lineBreak = if (family == InterDisplay) LineBreak.Heading else LineBreak.Paragraph,
)

private val W400 = FontWeight.Normal
private val W500 = FontWeight.Medium
private val W600 = FontWeight.SemiBold
private val W700 = FontWeight.Bold
private val W800 = FontWeight.ExtraBold

private val displayLarge = style(48, 52, W700, (-0.03).em, InterDisplay)
private val displayMedium = style(40, 44, W700, (-0.03).em, InterDisplay)
private val displaySmall = style(34, 40, W700, (-0.025).em, InterDisplay)
private val headlineLarge = style(30, 36, W700, (-0.02).em, InterDisplay)
private val headlineMedium = style(28, 34, W700, (-0.02).em, InterDisplay)
private val headlineSmall = style(24, 30, W700, (-0.015).em, InterDisplay)
private val titleLarge = style(22, 28, W600, (-0.01).em, InterDisplay)
private val titleMedium = style(17, 24, W600)
private val titleSmall = style(15, 20, W600)
private val bodyLarge = style(16, 24, W400)
private val bodyMedium = style(14, 20, W400)
private val bodySmall = style(13, 18, W400)
private val labelLarge = style(15, 20, W600)
private val labelMedium = style(13, 16, W500)
private val labelSmall = style(12, 16, W500)

val WizarrTypography =
    Typography(
        displayLarge = displayLarge,
        displayMedium = displayMedium,
        displaySmall = displaySmall,
        headlineLarge = headlineLarge,
        headlineMedium = headlineMedium,
        headlineSmall = headlineSmall,
        titleLarge = titleLarge,
        titleMedium = titleMedium,
        titleSmall = titleSmall,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        bodySmall = bodySmall,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall,
        displayLargeEmphasized = displayLarge.copy(fontWeight = W800),
        displayMediumEmphasized = displayMedium.copy(fontWeight = W800),
        displaySmallEmphasized = displaySmall.copy(fontWeight = W800),
        headlineLargeEmphasized = headlineLarge.copy(fontWeight = W800),
        headlineMediumEmphasized = headlineMedium.copy(fontWeight = W800),
        headlineSmallEmphasized = headlineSmall.copy(fontWeight = W800),
        titleLargeEmphasized = titleLarge.copy(fontWeight = W700),
        titleMediumEmphasized = titleMedium.copy(fontWeight = W700),
        titleSmallEmphasized = titleSmall.copy(fontWeight = W700),
        bodyLargeEmphasized = bodyLarge.copy(fontWeight = W600),
        bodyMediumEmphasized = bodyMedium.copy(fontWeight = W600),
        bodySmallEmphasized = bodySmall.copy(fontWeight = W600),
        labelLargeEmphasized = labelLarge.copy(fontWeight = W700),
        labelMediumEmphasized = labelMedium.copy(fontWeight = W600),
        labelSmallEmphasized = labelSmall.copy(fontWeight = W600),
    )
