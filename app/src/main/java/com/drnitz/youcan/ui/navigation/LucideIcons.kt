package com.drnitz.youcan.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * A hand-vendored subset of Lucide icons (https://lucide.dev), rendered from the
 * original 24x24 stroke geometry.
 *
 * Lucide is licensed under the ISC License:
 * Copyright (c) for portions of Lucide are held by Cole Bemis 2013-2022 as part of
 * Feather (MIT). All other copyright (c) for Lucide are held by Lucide Contributors 2022.
 *
 * Permission to use, copy, modify, and/or distribute this software for any purpose with
 * or without fee is hereby granted, provided that the above copyright notice and this
 * permission notice appear in all copies.
 *
 * Vendoring ~10 vectors keeps the APK small and avoids another Compose icon dependency.
 */
object LucideIcons {

    val House: ImageVector = lucide(
        "Lucide.House",
        "M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
        "M9 22V12h6v10"
    )

    val Timer: ImageVector = lucide(
        "Lucide.Timer",
        "M10 2L14 2",
        "M12 14L15 11",
        "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0"
    )

    val Flame: ImageVector = lucide(
        "Lucide.Flame",
        "M12 3q1 4 4 6.5t3 5.5a1 1 0 0 1-14 0 5 5 0 0 1 1-3 1 1 0 0 0 5 0c0-2-1.5-3-1.5-5q0-2 2.5-4"
    )

    val CalendarDays: ImageVector = lucide(
        "Lucide.CalendarDays",
        "M8 2v3",
        "M16 2v3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M3 9h18",
        "M8 13h.01",
        "M12 13h.01",
        "M16 13h.01",
        "M8 17h.01",
        "M12 17h.01",
        "M16 17h.01"
    )

    val ChartColumn: ImageVector = lucide(
        "Lucide.ChartColumn",
        "M5 21v-6",
        "M12 21V3",
        "M19 21V9"
    )

    val CircleCheckBig: ImageVector = lucide(
        "Lucide.CircleCheckBig",
        "M21.801 10A10 10 0 1 1 17 3.335",
        "m9 11 3 3L22 4"
    )

    val Smartphone: ImageVector = lucide(
        "Lucide.Smartphone",
        "M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z",
        "M12 18h.01"
    )

    val LayoutGrid: ImageVector = lucide(
        "Lucide.LayoutGrid",
        "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
        "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
        "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
        "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z"
    )

    val Settings: ImageVector = lucide(
        "Lucide.Settings",
        "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
        "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0"
    )

    val Ellipsis: ImageVector = lucide(
        "Lucide.Ellipsis",
        "M12 12h.01",
        "M19 12h.01",
        "M5 12h.01"
    )

    val ChevronRight: ImageVector = lucide(
        "Lucide.ChevronRight",
        "m9 18 6-6-6-6"
    )

    val ChevronsRight: ImageVector = lucide(
        "Lucide.ChevronsRight",
        "m6 17 5-5-5-5",
        "m13 17 5-5-5-5"
    )

    val Bell: ImageVector = lucide(
        "Lucide.Bell",
        "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9",
        "M10.3 21a1.94 1.94 0 0 0 3.4 0"
    )

    val Plus: ImageVector = lucide(
        "Lucide.Plus",
        "M5 12h14",
        "M12 5v14"
    )

    val Play: ImageVector = lucide(
        "Lucide.Play",
        "M6 3l14 9-14 9V3z"
    )

    val Hourglass: ImageVector = lucide(
        "Lucide.Hourglass",
        "M5 22h14",
        "M5 2h14",
        "M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22",
        "M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2"
    )

    val Target: ImageVector = lucide(
        "Lucide.Target",
        "M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2z",
        "M12 6a6 6 0 1 0 6 6 6 6 0 0 0-6-6z",
        "M12 10a2 2 0 1 0 2 2 2 2 0 0 0-2-2z"
    )

    val Share2: ImageVector = lucide(
        "Lucide.Share2",
        "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
        "M6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
        "M18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
        "M8.59 13.51l6.83 3.98",
        "M15.41 6.51l-6.82 3.98"
    )

    val Sparkles: ImageVector = lucide(
        "Lucide.Sparkles",
        "M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z",
        "M20 3v4",
        "M22 5h-4"
    )

    val Trash2: ImageVector = lucide(
        "Lucide.Trash2",
        "M3 6h18",
        "M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6",
        "M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2",
        "M10 11v6",
        "M14 11v6"
    )

    val Pin: ImageVector = lucide(
        "Lucide.Pin",
        "M12 17v5",
        "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16h14v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V5h1a1 1 0 0 0 0-2H8a1 1 0 0 0 0 2h1z"
    )

    private fun lucide(name: String, vararg pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            for (d in pathData) {
                addPath(
                    pathData = PathParser().parsePathString(d).toNodes(),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()
}
