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

/** Nunito variable font (SIL OFL 1.1), instantiated at the weights the UI uses. */
val Nunito: FontFamily = FontFamily(
    nunito(FontWeight.Light),
    nunito(FontWeight.Normal),
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
)
