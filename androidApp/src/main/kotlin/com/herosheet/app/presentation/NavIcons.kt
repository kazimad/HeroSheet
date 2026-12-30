package com.herosheet.app.presentation

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/** Book icon for the Compendium tab (Material "Book" glyph; material-icons-core does not include it). */
val BookIcon: ImageVector by lazy {
    materialIcon(name = "HeroSheet.Book") {
        materialPath {
            moveTo(18f, 2f)
            horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(6f, 4f)
            horizontalLineToRelative(5f)
            verticalLineToRelative(8f)
            lineToRelative(-2.5f, -1.5f)
            lineTo(6f, 12f)
            verticalLineTo(4f)
            close()
        }
    }
}
