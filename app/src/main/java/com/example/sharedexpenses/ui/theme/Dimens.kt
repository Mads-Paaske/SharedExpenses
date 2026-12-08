package com.example.sharedexpenses.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Spacing scale used by every screen, so gaps stay consistent (4 dp grid). */
object Spacing {
    /** Border width of cards and rows. */
    val hairline = 1.dp
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp

    /** Minimum height of anything tappable (Android accessibility guideline). */
    val minTouch = 48.dp
}

/** Lo-fi buttons and cards have small, equal corners. */
val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
)
