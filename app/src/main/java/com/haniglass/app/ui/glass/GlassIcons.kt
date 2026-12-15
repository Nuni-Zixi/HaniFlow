package com.haniglass.app.ui.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 极轻量纯矢量图标集，替代 15MB+ 的 material-icons-extended 依赖。
 */
object GlassIcons {
    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.fillPath(block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }

    val Home: ImageVector by lazy {
        icon("Home") {
            strokePath {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
                moveTo(5.5f, 9.5f)
                verticalLineTo(20f)
                horizontalLineTo(18.5f)
                verticalLineTo(9.5f)
                moveTo(9.5f, 20f)
                verticalLineTo(14f)
                horizontalLineTo(14.5f)
                verticalLineTo(20f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                moveTo(11f, 4f)
                arcTo(7f, 7f, 0f, true, false, 11f, 18f)
                arcTo(7f, 7f, 0f, true, false, 11f, 4f)
                moveTo(16.2f, 16.2f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    val Library: ImageVector by lazy {
        icon("Library") {
            strokePath {
                moveTo(5f, 4.5f)
                horizontalLineTo(19f)
                verticalLineTo(19.5f)
                horizontalLineTo(5f)
                close()
                moveTo(9.5f, 9f)
                lineTo(15.5f, 12f)
                lineTo(9.5f, 15f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            strokePath {
                moveTo(12f, 8.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 15.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 8.5f)
                moveTo(12f, 3f)
                verticalLineTo(5.2f)
                moveTo(12f, 18.8f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(5.2f)
                moveTo(18.8f, 12f)
                horizontalLineTo(21f)
                moveTo(5.6f, 5.6f)
                lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f)
                lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f)
                lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f)
                lineTo(5.6f, 18.4f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        icon("Sparkles") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(14.2f, 9.8f)
                lineTo(21f, 12f)
                lineTo(14.2f, 14.2f)
                lineTo(12f, 21f)
                lineTo(9.8f, 14.2f)
                lineTo(3f, 12f)
                lineTo(9.8f, 9.8f)
                close()
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            fillPath {
                moveTo(7.5f, 5.2f)
                lineTo(19f, 12f)
                lineTo(7.5f, 18.8f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            fillPath {
                moveTo(6.5f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(6.5f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(17.5f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    val Back: ImageVector by lazy {
        icon("Back") {
            strokePath {
                moveTo(15f, 5f)
                lineTo(8f, 12f)
                lineTo(15f, 19f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath {
                moveTo(9f, 6f)
                lineTo(15f, 12f)
                lineTo(9f, 18f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            strokePath {
                moveTo(4f, 9f)
                verticalLineTo(4f)
                horizontalLineTo(9f)
                moveTo(15f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(9f)
                moveTo(20f, 15f)
                verticalLineTo(20f)
                horizontalLineTo(15f)
                moveTo(9f, 20f)
                horizontalLineTo(4f)
                verticalLineTo(15f)
            }
        }
    }

    val FullscreenExit: ImageVector by lazy {
        icon("FullscreenExit") {
            strokePath {
                moveTo(9f, 4f)
                verticalLineTo(9f)
                horizontalLineTo(4f)
                moveTo(20f, 9f)
                horizontalLineTo(15f)
                verticalLineTo(4f)
                moveTo(15f, 20f)
                verticalLineTo(15f)
                horizontalLineTo(20f)
                moveTo(4f, 15f)
                horizontalLineTo(9f)
                verticalLineTo(20f)
            }
        }
    }

    val Heart: ImageVector by lazy {
        icon("Heart") {
            strokePath {
                moveTo(12f, 20f)
                lineTo(4.8f, 13.2f)
                curveTo(2.4f, 10.8f, 2.8f, 6.8f, 5.8f, 5.4f)
                curveTo(8.1f, 4.3f, 10.6f, 5.4f, 12f, 7.4f)
                curveTo(13.4f, 5.4f, 15.9f, 4.3f, 18.2f, 5.4f)
                curveTo(21.2f, 6.8f, 21.6f, 10.8f, 19.2f, 13.2f)
                close()
            }
        }
    }

    val HeartFilled: ImageVector by lazy {
        icon("HeartFilled") {
            fillPath {
                moveTo(12f, 20.5f)
                lineTo(4.6f, 13.4f)
                curveTo(2.1f, 10.9f, 2.5f, 6.6f, 5.7f, 5.1f)
                curveTo(8.1f, 4.0f, 10.6f, 5.1f, 12f, 7.2f)
                curveTo(13.4f, 5.1f, 15.9f, 4.0f, 18.3f, 5.1f)
                curveTo(21.5f, 6.6f, 21.9f, 10.9f, 19.4f, 13.4f)
                close()
            }
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            strokePath {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, true, true, 4.8f, 15.5f)
                moveTo(4f, 9f)
                verticalLineTo(4.5f)
                horizontalLineTo(8.5f)
                moveTo(12f, 8f)
                verticalLineTo(12.5f)
                lineTo(15f, 14.5f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            strokePath {
                moveTo(20f, 11f)
                arcTo(8f, 8f, 0f, true, false, 18.3f, 16.5f)
                moveTo(20f, 4.5f)
                verticalLineTo(11f)
                horizontalLineTo(13.5f)
            }
        }
    }

    val Add: ImageVector by lazy {
        icon("Add") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("Delete") {
            strokePath {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(9f, 7f)
                verticalLineTo(4.5f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(6.5f, 7f)
                lineTo(7.5f, 20f)
                horizontalLineTo(16.5f)
                lineTo(17.5f, 7f)
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            strokePath {
                moveTo(6f, 14f)
                lineTo(12f, 8f)
                lineTo(18f, 14f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            strokePath {
                moveTo(6f, 10f)
                lineTo(12f, 16f)
                lineTo(18f, 10f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(19.5f, 6.2f)
                verticalLineTo(11.8f)
                curveTo(19.5f, 16.2f, 16.2f, 19.6f, 12f, 21f)
                curveTo(7.8f, 19.6f, 4.5f, 16.2f, 4.5f, 11.8f)
                verticalLineTo(6.2f)
                close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            strokePath {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(4f, 12f)
                horizontalLineTo(20f)
                moveTo(4f, 17f)
                horizontalLineTo(20f)
                moveTo(9f, 5f)
                verticalLineTo(9f)
                moveTo(15f, 10f)
                verticalLineTo(14f)
                moveTo(10f, 15f)
                verticalLineTo(19f)
            }
        }
    }

    val Forward10: ImageVector by lazy {
        icon("Forward10") {
            strokePath {
                moveTo(13f, 6f)
                lineTo(19f, 12f)
                lineTo(13f, 18f)
                moveTo(6f, 6f)
                lineTo(12f, 12f)
                lineTo(6f, 18f)
            }
        }
    }

    val Replay10: ImageVector by lazy {
        icon("Replay10") {
            strokePath {
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
                moveTo(18f, 6f)
                lineTo(12f, 12f)
                lineTo(18f, 18f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath {
                moveTo(6f, 11f)
                horizontalLineTo(18f)
                verticalLineTo(20f)
                horizontalLineTo(6f)
                close()
                moveTo(8.5f, 11f)
                verticalLineTo(7.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 7.5f)
                verticalLineTo(11f)
            }
        }
    }

    val Unlock: ImageVector by lazy {
        icon("Unlock") {
            strokePath {
                moveTo(6f, 11f)
                horizontalLineTo(18f)
                verticalLineTo(20f)
                horizontalLineTo(6f)
                close()
                moveTo(8.5f, 11f)
                verticalLineTo(7.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 7.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19f, 7f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            strokePath {
                moveTo(12f, 4f)
                verticalLineTo(15f)
                moveTo(7.5f, 10.5f)
                lineTo(12f, 15.2f)
                lineTo(16.5f, 10.5f)
                moveTo(5f, 19f)
                horizontalLineTo(19f)
            }
        }
    }

    val Account: ImageVector by lazy {
        icon("Account") {
            strokePath {
                moveTo(12f, 4.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 11.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 4.5f)
                moveTo(5.5f, 19.5f)
                curveTo(6.2f, 15.8f, 8.8f, 14.2f, 12f, 14.2f)
                curveTo(15.2f, 14.2f, 17.8f, 15.8f, 18.5f, 19.5f)
            }
        }
    }

    val Info: ImageVector by lazy {
        icon("Info") {
            strokePath {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 3.5f)
                moveTo(12f, 11f)
                verticalLineTo(16f)
                moveTo(12f, 8f)
                verticalLineTo(8.4f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            strokePath {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") {
            strokePath {
                moveTo(3.5f, 7f)
                horizontalLineTo(9.5f)
                lineTo(11.5f, 9f)
                horizontalLineTo(20.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(3.5f)
                close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        icon("Sun") {
            strokePath {
                moveTo(12f, 8f)
                arcTo(4f, 4f, 0f, true, false, 12f, 16f)
                arcTo(4f, 4f, 0f, true, false, 12f, 8f)
                moveTo(12f, 3f)
                verticalLineTo(5f)
                moveTo(12f, 19f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(5f)
                moveTo(19f, 12f)
                horizontalLineTo(21f)
                moveTo(5.6f, 5.6f)
                lineTo(7.1f, 7.1f)
                moveTo(16.9f, 16.9f)
                lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f)
                lineTo(16.9f, 7.1f)
                moveTo(7.1f, 16.9f)
                lineTo(5.6f, 18.4f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        icon("Moon") {
            strokePath {
                moveTo(19.5f, 14.5f)
                arcTo(7.5f, 7.5f, 0f, true, true, 9.5f, 4.5f)
                arcTo(6f, 6f, 0f, false, false, 19.5f, 14.5f)
                close()
            }
        }
    }

    val ThumbUp: ImageVector by lazy {
        icon("ThumbUp") {
            strokePath {
                moveTo(7f, 11f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                verticalLineTo(11f)
                close()
                moveTo(7f, 11f)
                lineTo(11.2f, 4.5f)
                curveTo(12.2f, 3.8f, 13.8f, 4.5f, 13.5f, 6.2f)
                lineTo(12.8f, 10f)
                horizontalLineTo(18.5f)
                curveTo(19.8f, 10f, 20.6f, 11.2f, 20.2f, 12.5f)
                lineTo(18.6f, 18.4f)
                curveTo(18.3f, 19.4f, 17.4f, 20f, 16.3f, 20f)
                horizontalLineTo(7f)
            }
        }
    }

    val Follow: ImageVector by lazy {
        icon("Follow") {
            strokePath {
                moveTo(9.5f, 5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 9.5f, 12f)
                arcTo(3.5f, 3.5f, 0f, true, false, 9.5f, 5f)
                moveTo(3.5f, 19.5f)
                curveTo(4.2f, 16f, 6.6f, 14.5f, 9.5f, 14.5f)
                curveTo(12.4f, 14.5f, 14.8f, 16f, 15.5f, 19.5f)
                moveTo(18f, 8.5f)
                verticalLineTo(14.5f)
                moveTo(15f, 11.5f)
                horizontalLineTo(21f)
            }
        }
    }

    val Playlist: ImageVector by lazy {
        icon("Playlist") {
            strokePath {
                moveTo(4f, 6.5f)
                horizontalLineTo(16f)
                moveTo(4f, 11.5f)
                horizontalLineTo(16f)
                moveTo(4f, 16.5f)
                horizontalLineTo(11f)
                moveTo(15f, 14.5f)
                lineTo(20f, 17.5f)
                lineTo(15f, 20.5f)
                close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            strokePath {
                moveTo(9f, 9f)
                horizontalLineTo(19f)
                verticalLineTo(19f)
                horizontalLineTo(9f)
                close()
                moveTo(5f, 15f)
                verticalLineTo(5f)
                horizontalLineTo(15f)
            }
        }
    }

    val WatchLater: ImageVector by lazy {
        icon("WatchLater") {
            strokePath {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, true, false, 12f, 20f)
                arcTo(8f, 8f, 0f, true, false, 12f, 4f)
                moveTo(12f, 8f)
                verticalLineTo(12.2f)
                lineTo(15.2f, 14f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        icon("EyeOff") {
            strokePath {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(10.6f, 6.2f)
                curveTo(11.1f, 6.1f, 11.5f, 6f, 12f, 6f)
                curveTo(16.5f, 6f, 20f, 9.5f, 21f, 12f)
                curveTo(20.4f, 13.4f, 19.3f, 15f, 17.7f, 16.2f)
                moveTo(6.3f, 7.8f)
                curveTo(4.7f, 9f, 3.6f, 10.6f, 3f, 12f)
                curveTo(4f, 14.5f, 7.5f, 18f, 12f, 18f)
                curveTo(13.2f, 18f, 14.3f, 17.7f, 15.3f, 17.3f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            strokePath {
                moveTo(2.5f, 12f)
                curveTo(4.2f, 8.2f, 7.8f, 6f, 12f, 6f)
                curveTo(16.2f, 6f, 19.8f, 8.2f, 21.5f, 12f)
                curveTo(19.8f, 15.8f, 16.2f, 18f, 12f, 18f)
                curveTo(7.8f, 18f, 4.2f, 15.8f, 2.5f, 12f)
                close()
                moveTo(12f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, true, false, 12f, 9.5f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        icon("Globe") {
            strokePath {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 3.5f)
                moveTo(3.5f, 12f)
                horizontalLineTo(20.5f)
                moveTo(12f, 3.5f)
                curveTo(9.4f, 6.2f, 9.4f, 17.8f, 12f, 20.5f)
                moveTo(12f, 3.5f)
                curveTo(14.6f, 6.2f, 14.6f, 17.8f, 12f, 20.5f)
            }
        }
    }

    val Grid: ImageVector by lazy {
        icon("Grid") {
            strokePath {
                moveTo(4f, 4f)
                horizontalLineTo(10.2f)
                verticalLineTo(10.2f)
                horizontalLineTo(4f)
                close()
                moveTo(13.8f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10.2f)
                horizontalLineTo(13.8f)
                close()
                moveTo(4f, 13.8f)
                horizontalLineTo(10.2f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(13.8f, 13.8f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(13.8f)
                close()
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        icon("BookOpen") {
            strokePath {
                moveTo(3f, 6f)
                curveTo(5.5f, 5f, 9.5f, 5f, 12f, 7f)
                curveTo(14.5f, 5f, 18.5f, 5f, 21f, 6f)
                verticalLineTo(18.5f)
                curveTo(18.5f, 17.5f, 14.5f, 17.5f, 12f, 19.5f)
                curveTo(9.5f, 17.5f, 5.5f, 17.5f, 3f, 18.5f)
                close()
                moveTo(12f, 7f)
                verticalLineTo(19.5f)
            }
        }
    }

    val VerticalScroll: ImageVector by lazy {
        icon("VerticalScroll") {
            strokePath {
                moveTo(6f, 3.5f)
                horizontalLineTo(18f)
                verticalLineTo(10.5f)
                horizontalLineTo(6f)
                close()
                moveTo(6f, 13.5f)
                horizontalLineTo(18f)
                verticalLineTo(20.5f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val Image: ImageVector by lazy {
        icon("Image") {
            strokePath {
                moveTo(4f, 5f)
                horizontalLineTo(20f)
                verticalLineTo(19f)
                horizontalLineTo(4f)
                close()
                moveTo(9f, 9.5f)
                arcTo(1.2f, 1.2f, 0f, true, false, 9f, 11.9f)
                arcTo(1.2f, 1.2f, 0f, true, false, 9f, 9.5f)
                moveTo(4.5f, 16.5f)
                lineTo(9.5f, 12.2f)
                lineTo(13.2f, 15.2f)
                lineTo(16f, 12.8f)
                lineTo(19.5f, 16.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            strokePath {
                moveTo(18f, 5f)
                arcTo(2.2f, 2.2f, 0f, true, false, 18f, 9.4f)
                arcTo(2.2f, 2.2f, 0f, true, false, 18f, 5f)
                moveTo(6f, 10f)
                arcTo(2.2f, 2.2f, 0f, true, false, 6f, 14.4f)
                arcTo(2.2f, 2.2f, 0f, true, false, 6f, 10f)
                moveTo(18f, 15f)
                arcTo(2.2f, 2.2f, 0f, true, false, 18f, 19.4f)
                arcTo(2.2f, 2.2f, 0f, true, false, 18f, 15f)
                moveTo(8.1f, 11.1f)
                lineTo(15.9f, 8.2f)
                moveTo(8.1f, 13.3f)
                lineTo(15.9f, 16.2f)
            }
        }
    }

    val AspectRatio: ImageVector by lazy {
        icon("AspectRatio") {
            strokePath {
                moveTo(3.5f, 5.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(3.5f)
                close()
                moveTo(7f, 11.5f)
                verticalLineTo(8.5f)
                horizontalLineTo(10f)
                moveTo(17f, 12.5f)
                verticalLineTo(15.5f)
                horizontalLineTo(14f)
            }
        }
    }

    val ScreenRotate: ImageVector by lazy {
        icon("ScreenRotate") {
            strokePath {
                moveTo(15.5f, 4.5f)
                lineTo(19.5f, 8.5f)
                lineTo(10.5f, 17.5f)
                lineTo(6.5f, 13.5f)
                close()
                moveTo(6.5f, 7.5f)
                arcTo(7.5f, 7.5f, 0f, false, true, 12.5f, 3.5f)
                moveTo(17.5f, 16.5f)
                arcTo(7.5f, 7.5f, 0f, false, true, 11.5f, 20.5f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        icon("Calendar") {
            strokePath {
                moveTo(4f, 6.5f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 10.5f)
                horizontalLineTo(20f)
                moveTo(8f, 3.5f)
                verticalLineTo(7f)
                moveTo(16f, 3.5f)
                verticalLineTo(7f)
            }
        }
    }

    val Cpu: ImageVector by lazy {
        icon("Cpu") {
            strokePath {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                horizontalLineTo(7f)
                close()
                moveTo(10f, 10f)
                horizontalLineTo(14f)
                verticalLineTo(14f)
                horizontalLineTo(10f)
                close()
                moveTo(9.5f, 3.5f)
                verticalLineTo(7f)
                moveTo(14.5f, 3.5f)
                verticalLineTo(7f)
                moveTo(9.5f, 17f)
                verticalLineTo(20.5f)
                moveTo(14.5f, 17f)
                verticalLineTo(20.5f)
                moveTo(3.5f, 9.5f)
                horizontalLineTo(7f)
                moveTo(3.5f, 14.5f)
                horizontalLineTo(7f)
                moveTo(17f, 9.5f)
                horizontalLineTo(20.5f)
                moveTo(17f, 14.5f)
                horizontalLineTo(20.5f)
            }
        }
    }

    val Camera: ImageVector by lazy {
        icon("Camera") {
            strokePath {
                moveTo(4f, 8.5f)
                horizontalLineTo(7.5f)
                lineTo(9.2f, 5.5f)
                horizontalLineTo(14.8f)
                lineTo(16.5f, 8.5f)
                horizontalLineTo(20f)
                verticalLineTo(19f)
                horizontalLineTo(4f)
                close()
                moveTo(12f, 10.5f)
                arcTo(3.2f, 3.2f, 0f, true, false, 12f, 16.9f)
                arcTo(3.2f, 3.2f, 0f, true, false, 12f, 10.5f)
            }
        }
    }

    val PictureInPicture: ImageVector by lazy {
        icon("PictureInPicture") {
            strokePath {
                // 外层主屏边框
                moveTo(3.5f, 6.5f)
                verticalLineTo(17.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 5f, 19f)
                horizontalLineTo(19f)
                arcTo(1.5f, 1.5f, 0f, false, false, 20.5f, 17.5f)
                verticalLineTo(6.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 19f, 5f)
                horizontalLineTo(5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 3.5f, 6.5f)
                close()
                // 右下角悬浮小窗框
                moveTo(12f, 11.5f)
                horizontalLineTo(18f)
                verticalLineTo(16.5f)
                horizontalLineTo(12f)
                close()
            }
        }
    }
}
