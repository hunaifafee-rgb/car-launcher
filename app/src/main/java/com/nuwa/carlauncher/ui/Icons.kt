package com.nuwa.carlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CarIcons {
    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder(
            name = "SkipPrevious",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f)
                horizontalLineTo(8.2f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
                moveTo(9.8f, 12f)
                lineTo(18.5f, 18f)
                verticalLineTo(6f)
                close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "SkipNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(15.8f, 6f)
                horizontalLineTo(18f)
                verticalLineTo(18f)
                horizontalLineTo(15.8f)
                close()
                moveTo(5.5f, 18f)
                lineTo(14.2f, 12f)
                lineTo(5.5f, 6f)
                close()
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "Play",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5.5f)
                verticalLineTo(18.5f)
                lineTo(18.5f, 12f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 5.5f)
                horizontalLineTo(10.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(7f)
                close()
                moveTo(13.5f, 5.5f)
                horizontalLineTo(17f)
                verticalLineTo(18.5f)
                horizontalLineTo(13.5f)
                close()
            }
        }.build()
    }

    val MusicNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "MusicNote",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 18f)
                verticalLineTo(6f)
                lineTo(19f, 4f)
                verticalLineTo(16f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(9f, 18f)
                arcTo(2.5f, 2.5f, 0f, true, true, 4f, 18f)
                arcTo(2.5f, 2.5f, 0f, true, true, 9f, 18f)
                close()
                moveTo(19f, 16f)
                arcTo(2.5f, 2.5f, 0f, true, true, 14f, 16f)
                arcTo(2.5f, 2.5f, 0f, true, true, 19f, 16f)
                close()
            }
        }.build()
    }

    val Plus: ImageVector by lazy {
        ImageVector.Builder(
            name = "Plus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "StarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2.5f)
                lineTo(14.9f, 8.4f)
                lineTo(21.4f, 9.3f)
                lineTo(16.7f, 13.9f)
                lineTo(17.8f, 20.4f)
                lineTo(12f, 17.3f)
                lineTo(6.2f, 20.4f)
                lineTo(7.3f, 13.9f)
                lineTo(2.6f, 9.3f)
                lineTo(9.1f, 8.4f)
                close()
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "Close",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }.build()
    }


    private inline fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    val Navigation: ImageVector by lazy {
        icon("Navigation") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                lineTo(4.5f, 20.29f)
                lineTo(5.21f, 21f)
                lineTo(12f, 18f)
                lineTo(18.79f, 21f)
                lineTo(19.5f, 20.29f)
                close()
            }
        }
    }

    val Equalizer: ImageVector by lazy {
        icon("Equalizer") {
            path(fill = SolidColor(Color.White)) {
                moveTo(10f, 20f)
                horizontalLineTo(14f)
                verticalLineTo(4f)
                horizontalLineTo(10f)
                close()
                moveTo(4f, 20f)
                horizontalLineTo(8f)
                verticalLineTo(12f)
                horizontalLineTo(4f)
                close()
                moveTo(16f, 9f)
                verticalLineTo(20f)
                horizontalLineTo(20f)
                verticalLineTo(9f)
                close()
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(4f)
                lineTo(7f, 9f)
                close()
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(16.02f)
                curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f)
                close()
                moveTo(14f, 3.23f)
                verticalLineTo(5.29f)
                curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
                curveTo(19f, 15.17f, 16.89f, 17.85f, 14f, 18.71f)
                verticalLineTo(20.77f)
                curveTo(18.01f, 19.86f, 21f, 16.28f, 21f, 12f)
                curveTo(21f, 7.72f, 18.01f, 4.14f, 14f, 3.23f)
                close()
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff") {
            path(fill = SolidColor(Color.White)) {
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(10.18f)
                lineTo(16.45f, 12.63f)
                curveTo(16.48f, 12.43f, 16.5f, 12.22f, 16.5f, 12f)
                close()
                moveTo(4.27f, 3f)
                lineTo(3f, 4.27f)
                lineTo(7.73f, 9f)
                horizontalLineTo(3f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(13.27f)
                lineTo(16.25f, 17.52f)
                curveTo(15.58f, 18.04f, 14.83f, 18.45f, 14f, 18.7f)
                verticalLineTo(20.76f)
                curveTo(15.38f, 20.45f, 16.63f, 19.81f, 17.69f, 18.95f)
                lineTo(19.73f, 21f)
                lineTo(21f, 19.73f)
                lineTo(12f, 10.73f)
                close()
                moveTo(12f, 4f)
                lineTo(9.91f, 6.09f)
                lineTo(12f, 8.18f)
                close()
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        icon("VisibilityOff") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 7f)
                curveTo(14.76f, 7f, 17f, 9.24f, 17f, 12f)
                curveTo(17f, 12.65f, 16.87f, 13.26f, 16.64f, 13.83f)
                lineTo(19.56f, 16.75f)
                curveTo(21.07f, 15.49f, 22.26f, 13.86f, 23f, 12f)
                curveTo(21.27f, 7.61f, 17f, 4.5f, 12f, 4.5f)
                curveTo(10.6f, 4.5f, 9.26f, 4.75f, 8.04f, 5.2f)
                lineTo(10.17f, 7.33f)
                curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f)
                close()
                moveTo(2f, 4.27f)
                lineTo(4.28f, 6.55f)
                lineTo(4.74f, 7.01f)
                curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1f, 12f)
                curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
                curveTo(13.55f, 19.5f, 15.03f, 19.2f, 16.38f, 18.66f)
                lineTo(16.8f, 19.08f)
                lineTo(19.73f, 22f)
                lineTo(21f, 20.73f)
                lineTo(3.27f, 3f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19.14f, 12.94f)
                curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12.0f)
                curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
                lineTo(21.16f, 9.48f)
                curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
                lineTo(19.36f, 5.55f)
                curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
                lineTo(16.38f, 6.29f)
                curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
                lineTo(14.4f, 2.81f)
                curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
                horizontalLineTo(10.08f)
                curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
                lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                lineTo(5.24f, 5.33f)
                curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
                lineTo(2.74f, 8.87f)
                curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                lineTo(4.89f, 11.06f)
                curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12.0f)
                curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
                lineTo(2.84f, 14.52f)
                curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
                lineTo(4.64f, 18.45f)
                curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
                lineTo(7.62f, 17.71f)
                curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
                lineTo(9.6f, 21.19f)
                curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
                horizontalLineTo(13.92f)
                curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
                lineTo(14.75f, 18.65f)
                curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
                lineTo(18.76f, 18.67f)
                curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
                lineTo(21.27f, 15.13f)
                curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
                lineTo(19.14f, 12.94f)
                close()
                moveTo(12.0f, 15.6f)
                curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12.0f)
                curveTo(8.4f, 10.02f, 10.02f, 8.4f, 12.0f, 8.4f)
                curveTo(13.98f, 8.4f, 15.6f, 10.02f, 15.6f, 12.0f)
                curveTo(15.6f, 13.98f, 13.98f, 15.6f, 12.0f, 15.6f)
                close()
            }
        }
    }

    val Radio: ImageVector by lazy {
        icon("Radio") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3.24f, 6.15f)
                curveTo(2.51f, 6.43f, 2.0f, 7.17f, 2.0f, 8.0f)
                verticalLineTo(20.0f)
                curveTo(2.0f, 21.1f, 2.89f, 22.0f, 4.0f, 22.0f)
                horizontalLineTo(20.0f)
                curveTo(21.11f, 22.0f, 22.0f, 21.1f, 22.0f, 20.0f)
                verticalLineTo(8.0f)
                curveTo(22.0f, 6.89f, 21.11f, 6.0f, 20.0f, 6.0f)
                horizontalLineTo(8.3f)
                lineTo(16.56f, 2.68f)
                lineTo(15.88f, 1.0f)
                lineTo(3.24f, 6.15f)
                close()
                moveTo(7.0f, 20.0f)
                curveTo(5.34f, 20.0f, 4.0f, 18.66f, 4.0f, 17.0f)
                curveTo(4.0f, 15.34f, 5.34f, 14.0f, 7.0f, 14.0f)
                curveTo(8.66f, 14.0f, 10.0f, 15.34f, 10.0f, 17.0f)
                curveTo(10.0f, 18.66f, 8.66f, 20.0f, 7.0f, 20.0f)
                close()
                moveTo(20.0f, 12.0f)
                horizontalLineTo(18.0f)
                verticalLineTo(10.0f)
                horizontalLineTo(16.0f)
                verticalLineTo(12.0f)
                horizontalLineTo(4.0f)
                verticalLineTo(8.0f)
                horizontalLineTo(20.0f)
                verticalLineTo(12.0f)
                close()
            }
        }
    }

    val PhoneLink: ImageVector by lazy {
        icon("PhoneLink") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4.0f, 6.0f)
                horizontalLineTo(22.0f)
                verticalLineTo(4.0f)
                horizontalLineTo(4.0f)
                curveTo(2.9f, 4.0f, 2.0f, 4.9f, 2.0f, 6.0f)
                verticalLineTo(17.0f)
                horizontalLineTo(0.0f)
                verticalLineTo(20.0f)
                horizontalLineTo(14.0f)
                verticalLineTo(17.0f)
                horizontalLineTo(4.0f)
                verticalLineTo(6.0f)
                close()
                moveTo(23.0f, 8.0f)
                horizontalLineTo(17.0f)
                curveTo(16.45f, 8.0f, 16.0f, 8.45f, 16.0f, 9.0f)
                verticalLineTo(19.0f)
                curveTo(16.0f, 19.55f, 16.45f, 20.0f, 17.0f, 20.0f)
                horizontalLineTo(23.0f)
                curveTo(23.55f, 20.0f, 24.0f, 19.55f, 24.0f, 19.0f)
                verticalLineTo(9.0f)
                curveTo(24.0f, 8.45f, 23.55f, 8.0f, 23.0f, 8.0f)
                close()
                moveTo(22.0f, 17.0f)
                horizontalLineTo(18.0f)
                verticalLineTo(10.0f)
                horizontalLineTo(22.0f)
                verticalLineTo(17.0f)
                close()
            }
        }
    }

    val VideoInput: ImageVector by lazy {
        icon("VideoInput") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21.0f, 3.0f)
                horizontalLineTo(3.0f)
                curveTo(1.9f, 3.0f, 1.0f, 3.9f, 1.0f, 5.0f)
                verticalLineTo(17.0f)
                curveTo(1.0f, 18.1f, 1.9f, 19.0f, 3.0f, 19.0f)
                horizontalLineTo(8.0f)
                verticalLineTo(21.0f)
                horizontalLineTo(16.0f)
                verticalLineTo(19.0f)
                horizontalLineTo(21.0f)
                curveTo(22.1f, 19.0f, 23.0f, 18.1f, 23.0f, 17.0f)
                verticalLineTo(5.0f)
                curveTo(23.0f, 3.9f, 22.1f, 3.0f, 21.0f, 3.0f)
                close()
                moveTo(21.0f, 17.0f)
                horizontalLineTo(3.0f)
                verticalLineTo(5.0f)
                horizontalLineTo(21.0f)
                verticalLineTo(17.0f)
                close()
                moveTo(9.0f, 8.0f)
                verticalLineTo(14.0f)
                lineTo(15.0f, 11.0f)
                lineTo(9.0f, 8.0f)
                close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        ImageVector.Builder(
            name = "Grid",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                for (x in listOf(4f, 13.5f)) for (y in listOf(4f, 13.5f)) {
                    moveTo(x, y)
                    horizontalLineToRelative(6.5f)
                    verticalLineToRelative(6.5f)
                    horizontalLineToRelative(-6.5f)
                    close()
                }
            }
        }.build()
    }

    val Pin: ImageVector by lazy {
        ImageVector.Builder(
            name = "Pin",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f)
                curveTo(8f, 2f, 5f, 5f, 5f, 9f)
                curveTo(5f, 14f, 12f, 22f, 12f, 22f)
                curveTo(12f, 22f, 19f, 14f, 19f, 9f)
                curveTo(19f, 5f, 16f, 2f, 12f, 2f)
                close()
                moveTo(12f, 6.2f)
                lineTo(14.8f, 9f)
                lineTo(12f, 11.8f)
                lineTo(9.2f, 9f)
                close()
            }
        }.build()
    }

    val Power: ImageVector by lazy {
        icon("Power") {
            path(fill = SolidColor(Color.White)) {
                moveTo(13f, 3f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                verticalLineTo(3f)
                close()
                moveTo(17.83f, 5.17f)
                lineTo(16.41f, 6.59f)
                curveTo(17.99f, 7.86f, 19f, 9.81f, 19f, 12f)
                curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f)
                curveTo(8.13f, 19f, 5f, 15.87f, 5f, 12f)
                curveTo(5f, 9.81f, 6.01f, 7.86f, 7.58f, 6.58f)
                lineTo(6.17f, 5.17f)
                curveTo(4.23f, 6.82f, 3f, 9.26f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
                curveTo(21f, 9.26f, 19.77f, 6.82f, 17.83f, 5.17f)
                close()
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19.0f, 9.0f)
                horizontalLineTo(15.0f)
                verticalLineTo(3.0f)
                horizontalLineTo(9.0f)
                verticalLineTo(9.0f)
                horizontalLineTo(5.0f)
                lineTo(12.0f, 16.0f)
                lineTo(19.0f, 9.0f)
                close()
                moveTo(5.0f, 18.0f)
                verticalLineTo(20.0f)
                horizontalLineTo(19.0f)
                verticalLineTo(18.0f)
                horizontalLineTo(5.0f)
                close()
            }
        }
    }

    val Car: ImageVector by lazy {
        icon("Car") {
            path(fill = SolidColor(Color.White)) {
                moveTo(18.92f, 6.01f)
                curveTo(18.72f, 5.42f, 18.16f, 5.0f, 17.5f, 5.0f)
                horizontalLineTo(6.5f)
                curveTo(5.84f, 5.0f, 5.29f, 5.42f, 5.08f, 6.01f)
                lineTo(3.0f, 12.0f)
                verticalLineTo(20.0f)
                curveTo(3.0f, 20.55f, 3.45f, 21.0f, 4.0f, 21.0f)
                horizontalLineTo(5.0f)
                curveTo(5.55f, 21.0f, 6.0f, 20.55f, 6.0f, 20.0f)
                verticalLineTo(19.0f)
                horizontalLineTo(18.0f)
                verticalLineTo(20.0f)
                curveTo(18.0f, 20.55f, 18.45f, 21.0f, 19.0f, 21.0f)
                horizontalLineTo(20.0f)
                curveTo(20.55f, 21.0f, 21.0f, 20.55f, 21.0f, 20.0f)
                verticalLineTo(12.0f)
                lineTo(18.92f, 6.01f)
                close()
                moveTo(6.5f, 16.0f)
                curveTo(5.67f, 16.0f, 5.0f, 15.33f, 5.0f, 14.5f)
                curveTo(5.0f, 13.67f, 5.67f, 13.0f, 6.5f, 13.0f)
                curveTo(7.33f, 13.0f, 8.0f, 13.67f, 8.0f, 14.5f)
                curveTo(8.0f, 15.33f, 7.33f, 16.0f, 6.5f, 16.0f)
                close()
                moveTo(17.5f, 16.0f)
                curveTo(16.67f, 16.0f, 16.0f, 15.33f, 16.0f, 14.5f)
                curveTo(16.0f, 13.67f, 16.67f, 13.0f, 17.5f, 13.0f)
                curveTo(18.33f, 13.0f, 19.0f, 13.67f, 19.0f, 14.5f)
                curveTo(19.0f, 15.33f, 18.33f, 16.0f, 17.5f, 16.0f)
                close()
                moveTo(5.0f, 11.0f)
                lineTo(6.5f, 6.5f)
                horizontalLineTo(17.5f)
                lineTo(19.0f, 11.0f)
                horizontalLineTo(5.0f)
                close()
            }
        }
    }

    val WeatherNight: ImageVector by lazy {
        icon("WeatherNight") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12.3f, 4.9f)
                curveTo(11.9f, 5.9f, 11.7f, 7.0f, 11.7f, 8.1f)
                curveTo(11.7f, 12.6f, 15.3f, 16.2f, 19.8f, 16.2f)
                curveTo(20.1f, 16.2f, 20.4f, 16.2f, 20.7f, 16.1f)
                curveTo(19.4f, 19.0f, 16.4f, 21.0f, 13.0f, 21.0f)
                curveTo(8.0f, 21.0f, 4.0f, 17.0f, 4.0f, 12.0f)
                curveTo(4.0f, 7.8f, 6.9f, 4.2f, 10.9f, 3.3f)
                curveTo(11.5f, 3.2f, 12.5f, 4.3f, 12.3f, 4.9f)
                close()
            }
        }
    }

    val WeatherSun: ImageVector by lazy {
        icon("WeatherSun") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12.0f, 7.0f)
                curveTo(9.24f, 7.0f, 7.0f, 9.24f, 7.0f, 12.0f)
                curveTo(7.0f, 14.76f, 9.24f, 17.0f, 12.0f, 17.0f)
                curveTo(14.76f, 17.0f, 17.0f, 14.76f, 17.0f, 12.0f)
                curveTo(17.0f, 9.24f, 14.76f, 7.0f, 12.0f, 7.0f)
                close()
                moveTo(11.0f, 2.0f)
                horizontalLineTo(13.0f)
                verticalLineTo(5.0f)
                horizontalLineTo(11.0f)
                close()
                moveTo(11.0f, 19.0f)
                horizontalLineTo(13.0f)
                verticalLineTo(22.0f)
                horizontalLineTo(11.0f)
                close()
                moveTo(2.0f, 11.0f)
                horizontalLineTo(5.0f)
                verticalLineTo(13.0f)
                horizontalLineTo(2.0f)
                close()
                moveTo(19.0f, 11.0f)
                horizontalLineTo(22.0f)
                verticalLineTo(13.0f)
                horizontalLineTo(19.0f)
                close()
            }
        }
    }
}
