package io.github.itzaeksia.proteus.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Proteus's own line icons, drawn on a 24 by 24 grid. */
enum class Glyph(private val lines: String) {
    SETTINGS("M4 7H13 M19 7H20 M4 17H5 M11 17H20 M16 4.5A2.5 2.5 0 1 0 16 9.5A2.5 2.5 0 1 0 16 4.5Z M8 14.5A2.5 2.5 0 1 0 8 19.5A2.5 2.5 0 1 0 8 14.5Z"),
    BACK("M19 12H5 M11 6L5 12L11 18"),
    CHECK("M5 12.5L10 17.5L19 7"),
    CHEVRON("M9 5.5L15.5 12L9 18.5"),
    PLAY("M7.5 5L18.5 12L7.5 19Z"),
    VIDEO("M3.5 6.5H15.5V17.5H3.5Z M15.5 11L20.5 8V16L15.5 13"),
    SHARE("M12 15V4 M8 8L12 4L16 8 M5 12V20H19V12"),
    SAVE("M12 4V15 M8 11L12 15L16 11 M5 15V20H19V15"),
    SMALLER("M20 4L14 10 M14 5.5V10H18.5 M4 20L10 14 M10 18.5V14H5.5"),
    WARN("M12 4L21 19.5H3Z M12 10V14 M12 16.8V16.9"),
    ;

    val image: ImageVector by lazy {
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(lines).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
}
