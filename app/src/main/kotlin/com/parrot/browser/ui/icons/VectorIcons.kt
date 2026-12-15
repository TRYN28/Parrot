package com.parrot.browser.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object VectorIcons {

    val ParrotMark: ImageVector by lazy {
        ImageVector.Builder("ParrotMark", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF181A1C))) {
                // Tail
                moveTo(9.5f, 15.5f); lineTo(7f, 21.5f); lineTo(8.5f, 21.5f); lineTo(11f, 16.5f); close()
                // Body & crest
                moveTo(12f, 3.5f)
                curveTo(10.5f, 3.5f, 9.5f, 4.5f, 9.2f, 5.5f)
                curveTo(8.8f, 7f, 8.5f, 10.5f, 9.5f, 15.2f)
                curveTo(10f, 16.5f, 11.5f, 17f, 13f, 16.5f)
                curveTo(14.8f, 15.8f, 15.8f, 13.5f, 15.5f, 10.5f)
                curveTo(15.3f, 8f, 15f, 6f, 14.2f, 4.8f)
                curveTo(13.6f, 3.9f, 12.8f, 3.5f, 12f, 3.5f)
                close()
                // Hooked beak
                moveTo(14.5f, 5.2f); curveTo(16.8f, 5f, 18.2f, 6.2f, 18.4f, 8.4f); curveTo(17.5f, 7.6f, 16.2f, 7.2f, 14.8f, 7.2f); close()
            }
        }.build()
    }

    val BackArrow: ImageVector by lazy {
        ImageVector.Builder("BackArrow", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 5.5f); lineTo(8.5f, 12f); lineTo(15f, 18.5f)
            }
        }.build()
    }

    val ForwardArrow: ImageVector by lazy {
        ImageVector.Builder("ForwardArrow", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f)
            }
        }.build()
    }

    val ReloadIcon: ImageVector by lazy {
        ImageVector.Builder("ReloadIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 17.6f, 6.3f)
                moveTo(20f, 4f); lineTo(20f, 8.5f); lineTo(15.5f, 8.5f)
            }
        }.build()
    }

    val CloseIcon: ImageVector by lazy {
        ImageVector.Builder("CloseIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }.build()
    }

    val PlusIcon: ImageVector by lazy {
        ImageVector.Builder("PlusIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }.build()
    }

    val TabsGrid: ImageVector by lazy {
        ImageVector.Builder("TabsGrid", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 7f); lineTo(17f, 7f); lineTo(17f, 19f); lineTo(5f, 19f); close()
                moveTo(8f, 4f); lineTo(20f, 4f); lineTo(20f, 16f)
            }
        }.build()
    }

    val PuzzleExtension: ImageVector by lazy {
        ImageVector.Builder("PuzzleExtension", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 7f); lineTo(10f, 7f)
                arcTo(2f, 2f, 0f, true, true, 14f, 7f)
                lineTo(18f, 7f); lineTo(18f, 11f)
                arcTo(2f, 2f, 0f, true, true, 18f, 15f)
                lineTo(18f, 19f); lineTo(5f, 19f); close()
            }
        }.build()
    }

    val LockShield: ImageVector by lazy {
        ImageVector.Builder("LockShield", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16.2f, 15.8f, 19.6f, 12f, 21f)
                curveTo(8.2f, 19.6f, 5f, 16.2f, 5f, 11.5f); lineTo(5f, 6f); close()
                moveTo(9.5f, 11.5f); lineTo(11.3f, 13.3f); lineTo(14.8f, 9.8f)
            }
        }.build()
    }

    val SearchLens: ImageVector by lazy {
        ImageVector.Builder("SearchLens", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                moveTo(16.5f, 10.5f); arcTo(6f, 6f, 0f, true, true, 4.5f, 10.5f); arcTo(6f, 6f, 0f, true, true, 16.5f, 10.5f)
                moveTo(15f, 15f); lineTo(20.5f, 20.5f)
            }
        }.build()
    }

    val BookmarkStar: ImageVector by lazy {
        ImageVector.Builder("BookmarkStar", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20f); lineTo(12f, 15.5f); lineTo(6f, 20f); close()
            }
        }.build()
    }

    val HistoryClock: ImageVector by lazy {
        ImageVector.Builder("HistoryClock", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 12f, 4f); arcTo(8f, 8f, 0f, false, true, 20f, 12f)
                moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15f, 14f)
            }
        }.build()
    }

    val DesktopMonitor: ImageVector by lazy {
        ImageVector.Builder("DesktopMonitor", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 5f); lineTo(20.5f, 5f); lineTo(20.5f, 15.5f); lineTo(3.5f, 15.5f); close()
                moveTo(9f, 19.5f); lineTo(15f, 19.5f)
                moveTo(12f, 15.5f); lineTo(12f, 19.5f)
            }
        }.build()
    }

    val SettingsSliders: ImageVector by lazy {
        ImageVector.Builder("SettingsSliders", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 7f); lineTo(9f, 7f); moveTo(13f, 7f); lineTo(20f, 7f); moveTo(11f, 5f); lineTo(11f, 9f)
                moveTo(4f, 12f); lineTo(14f, 12f); moveTo(18f, 12f); lineTo(20f, 12f); moveTo(16f, 10f); lineTo(16f, 14f)
                moveTo(4f, 17f); lineTo(6f, 17f); moveTo(10f, 17f); lineTo(20f, 17f); moveTo(8f, 15f); lineTo(8f, 19f)
            }
        }.build()
    }

    val UserAccount: ImageVector by lazy {
        ImageVector.Builder("UserAccount", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
                moveTo(15.5f, 8.5f); arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 8.5f); arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 8.5f)
                moveTo(5f, 19.5f); curveTo(5f, 16f, 8f, 14f, 12f, 14f); curveTo(16f, 14f, 19f, 16f, 19f, 19.5f)
            }
        }.build()
    }

    val DownloadArrow: ImageVector by lazy {
        ImageVector.Builder("DownloadArrow", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(7.5f, 11f); lineTo(12f, 15.5f); lineTo(16.5f, 11f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }.build()
    }

    val TrashBin: ImageVector by lazy {
        ImageVector.Builder("TrashBin", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 7f); lineTo(19.5f, 7f)
                moveTo(9f, 4f); lineTo(15f, 4f)
                moveTo(7f, 7f); lineTo(8f, 19.5f); lineTo(16f, 19.5f); lineTo(17f, 7f)
            }
        }.build()
    }

    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder("ChevronDown", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f)
            }
        }.build()
    }

    val CheckMark: ImageVector by lazy {
        ImageVector.Builder("CheckMark", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 12.5f); lineTo(10f, 17f); lineTo(18.5f, 7.5f)
            }
        }.build()
    }

    val SunSoft: ImageVector by lazy {
        ImageVector.Builder("SunSoft", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
                moveTo(16.5f, 12f); arcTo(4.5f, 4.5f, 0f, true, true, 7.5f, 12f); arcTo(4.5f, 4.5f, 0f, true, true, 16.5f, 12f)
                moveTo(12f, 2.5f); lineTo(12f, 4.8f); moveTo(12f, 19.2f); lineTo(12f, 21.5f)
                moveTo(2.5f, 12f); lineTo(4.8f, 12f); moveTo(19.2f, 12f); lineTo(21.5f, 12f)
            }
        }.build()
    }

    val MoonSoft: ImageVector by lazy {
        ImageVector.Builder("MoonSoft", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 14.5f); arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 4f); arcTo(6.8f, 6.8f, 0f, false, false, 20f, 14.5f); close()
            }
        }.build()
    }

    val ShareIcon: ImageVector by lazy {
        ImageVector.Builder("ShareIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); lineTo(12f, 14f)
                moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(5f, 13f); lineTo(5f, 19f); lineTo(19f, 19f); lineTo(19f, 13f)
            }
        }.build()
    }

    val BookReader: ImageVector by lazy {
        ImageVector.Builder("BookReader", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); lineTo(10f, 5f); curveTo(11.2f, 5f, 12f, 5.8f, 12f, 7f); lineTo(12f, 19f); curveTo(12f, 18f, 11f, 17.5f, 10f, 17.5f); lineTo(4f, 17.5f); close()
                moveTo(20f, 5f); lineTo(14f, 5f); curveTo(12.8f, 5f, 12f, 5.8f, 12f, 7f); lineTo(12f, 19f); curveTo(12f, 18f, 13f, 17.5f, 14f, 17.5f); lineTo(20f, 17.5f); close()
            }
        }.build()
    }

    val ChevronUp: ImageVector by lazy {
        ImageVector.Builder("ChevronUp", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 14.5f); lineTo(12f, 9f); lineTo(17.5f, 14.5f)
            }
        }.build()
    }

    val PipWindow: ImageVector by lazy {
        ImageVector.Builder("PipWindow", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f); lineTo(3.5f, 18.5f); close()
                moveTo(12f, 11.5f); lineTo(18.5f, 11.5f); lineTo(18.5f, 16.5f); lineTo(12f, 16.5f); close()
            }
        }.build()
    }

    val HomeHouse: ImageVector by lazy {
        ImageVector.Builder("HomeHouse", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9f); lineTo(5.5f, 19.5f); lineTo(10f, 19.5f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 9f)
            }
        }.build()
    }

    val MoreDots: ImageVector by lazy {
        ImageVector.Builder("MoreDots", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.4f, 5.5f); arcTo(1.4f, 1.4f, 0f, true, true, 10.6f, 5.5f); arcTo(1.4f, 1.4f, 0f, true, true, 13.4f, 5.5f)
                moveTo(13.4f, 12f); arcTo(1.4f, 1.4f, 0f, true, true, 10.6f, 12f); arcTo(1.4f, 1.4f, 0f, true, true, 13.4f, 12f)
                moveTo(13.4f, 18.5f); arcTo(1.4f, 1.4f, 0f, true, true, 10.6f, 18.5f); arcTo(1.4f, 1.4f, 0f, true, true, 13.4f, 18.5f)
            }
        }.build()
    }

    val Headphones: ImageVector by lazy {
        ImageVector.Builder("Headphones", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Headband arc
                moveTo(4f, 14f)
                lineTo(4f, 11.5f)
                arcTo(8f, 8f, 0f, true, true, 20f, 11.5f)
                lineTo(20f, 14f)
                // Left earcup
                moveTo(4f, 13f); lineTo(6.5f, 13f); lineTo(7.5f, 14f); lineTo(7.5f, 18.5f); lineTo(6.5f, 19.5f); lineTo(4.5f, 19.5f); lineTo(3.5f, 18.5f); lineTo(3.5f, 14f); close()
                // Right earcup
                moveTo(17.5f, 13f); lineTo(20f, 13f); lineTo(20.5f, 14f); lineTo(20.5f, 18.5f); lineTo(19.5f, 19.5f); lineTo(17.5f, 19.5f); lineTo(16.5f, 18.5f); lineTo(16.5f, 14f); close()
            }
        }.build()
    }

    val PlayTriangle: ImageVector by lazy {
        ImageVector.Builder("PlayTriangle", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5.2f)
                lineTo(19f, 12f)
                lineTo(7f, 18.8f)
                close()
            }
        }.build()
    }

    val PauseBars: ImageVector by lazy {
        ImageVector.Builder("PauseBars", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 5f); lineTo(10.2f, 5f); lineTo(10.2f, 19f); lineTo(6.5f, 19f); close()
                moveTo(13.8f, 5f); lineTo(17.5f, 5f); lineTo(17.5f, 19f); lineTo(13.8f, 19f); close()
            }
        }.build()
    }

    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder("SkipPrevious", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(5.5f, 5.5f); lineTo(7.8f, 5.5f); lineTo(7.8f, 18.5f); lineTo(5.5f, 18.5f); close()
                moveTo(18.5f, 5.8f); lineTo(9.2f, 12f); lineTo(18.5f, 18.2f); close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder("SkipNext", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(16.2f, 5.5f); lineTo(18.5f, 5.5f); lineTo(18.5f, 18.5f); lineTo(16.2f, 18.5f); close()
                moveTo(5.5f, 5.8f); lineTo(14.8f, 12f); lineTo(5.5f, 18.2f); close()
            }
        }.build()
    }

    val Rewind10: ImageVector by lazy {
        ImageVector.Builder("Rewind10", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 7f); lineTo(5f, 12f); lineTo(11f, 17f)
                moveTo(18.5f, 7f); lineTo(12.5f, 12f); lineTo(18.5f, 17f)
            }
        }.build()
    }

    val Forward10: ImageVector by lazy {
        ImageVector.Builder("Forward10", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5.5f, 7f); lineTo(11.5f, 12f); lineTo(5.5f, 17f)
                moveTo(13f, 7f); lineTo(19f, 12f); lineTo(13f, 17f)
            }
        }.build()
    }
}
