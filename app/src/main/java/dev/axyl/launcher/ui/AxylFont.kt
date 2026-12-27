package dev.axyl.launcher.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.axyl.launcher.R

private fun nunito(weight: FontWeight): Font = Font(
    resId = R.font.nunito_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private fun playfair(weight: FontWeight): Font = Font(
    resId = R.font.playfair_display_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Nunito variable font (SIL OFL 1.1), instantiated at the weights the UI uses. */
val Nunito: FontFamily = FontFamily(
    nunito(FontWeight.ExtraLight),
    nunito(FontWeight.Light),
    nunito(FontWeight.Normal),
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
    nunito(FontWeight.ExtraBold),
    nunito(FontWeight.Black),
)

/** Playfair Display variable font (SIL OFL 1.1) used by Editorial. */
val PlayfairDisplay: FontFamily = FontFamily(
    playfair(FontWeight.Normal),
    playfair(FontWeight.Medium),
    playfair(FontWeight.SemiBold),
    playfair(FontWeight.Bold),
    playfair(FontWeight.ExtraBold),
    playfair(FontWeight.Black),
)

/** Anton (SIL OFL 1.1), single display weight used by Kaiju poster. */
val Anton: FontFamily = FontFamily(
    Font(resId = R.font.anton_regular, weight = FontWeight.Normal),
)

/** Platform monospace used by Prompt, so no additional font asset is bundled. */
val PromptMono: FontFamily = FontFamily.Monospace
