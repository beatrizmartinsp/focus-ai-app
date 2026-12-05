package com.novaera.focusia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.novaera.focusia.ui.theme.CardBackground
import com.novaera.focusia.ui.theme.CardBorder

private val FocusCardShape = RoundedCornerShape(16.dp)

/** Dark rounded card surface with a thin border, shared by the home screen sections. */
fun Modifier.focusCard(): Modifier = this
    .fillMaxWidth()
    .clip(FocusCardShape)
    .background(CardBackground)
    .border(1.dp, CardBorder, FocusCardShape)
