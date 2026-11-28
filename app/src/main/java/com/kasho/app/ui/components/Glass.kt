package com.kasho.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Screen container. Transparent on purpose: the single lit glass backdrop
 * ([com.kasho.app.ui.glass.GlassBackdrop]) lives behind the navigation host, so its light can
 * move smoothly between screens and the navigation bar can blur the content underneath.
 */
@Composable
fun KashoBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize(), content = content)
}
