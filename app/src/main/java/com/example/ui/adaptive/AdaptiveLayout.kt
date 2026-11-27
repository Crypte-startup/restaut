package com.example.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Classes de largeur adaptatives basées sur l'espace disponible du conteneur (`BoxWithConstraints`),
 * compatibles avec le mode multi-fenêtre, les écrans pliables et les tablettes.
 */
enum class CryptyWidthClass {
    Compact,
    Medium,
    Expanded;

    val isTabletOrWide: Boolean
        get() = this != Compact

    val gridColumns: Int
        get() = when (this) {
            Compact -> 1
            Medium -> 2
            Expanded -> 3
        }
}

val LocalCryptyWidthClass = staticCompositionLocalOf { CryptyWidthClass.Compact }

@Composable
fun ProvideCryptyWidthClass(
    modifier: Modifier = Modifier,
    content: @Composable (CryptyWidthClass) -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val widthClass = widthClassFromDp(maxWidth)
        CompositionLocalProvider(LocalCryptyWidthClass provides widthClass) {
            content(widthClass)
        }
    }
}

fun widthClassFromDp(width: Dp): CryptyWidthClass = when {
    width < 600.dp -> CryptyWidthClass.Compact
    width < 840.dp -> CryptyWidthClass.Medium
    else -> CryptyWidthClass.Expanded
}

@Composable
fun TwoPaneListDetailLayout(
    listPane: @Composable () -> Unit,
    detailPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listWeight: Float = 0.46f,
    detailWeight: Float = 0.54f
) {
    Row(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(listWeight)
                .fillMaxHeight()
        ) {
            listPane()
        }
        VerticalDivider(modifier = Modifier.width(1.dp))
        Box(
            modifier = Modifier
                .weight(detailWeight)
                .fillMaxHeight()
        ) {
            detailPane()
        }
    }
}
