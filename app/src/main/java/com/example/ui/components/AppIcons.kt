package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {

    private inline fun materialIcon(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply(block).build()

    private fun ImageVector.Builder.fillPath(pathData: String) {
        val nodes = androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString(pathData)
            .toNodes()
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero
        ) {
            nodes.forEach { node ->
                when (node) {
                    is androidx.compose.ui.graphics.vector.PathNode.Close -> close()
                    is androidx.compose.ui.graphics.vector.PathNode.MoveTo -> moveTo(node.x, node.y)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeMoveTo -> moveToRelative(node.dx, node.dy)
                    is androidx.compose.ui.graphics.vector.PathNode.LineTo -> lineTo(node.x, node.y)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeLineTo -> lineToRelative(node.dx, node.dy)
                    is androidx.compose.ui.graphics.vector.PathNode.HorizontalTo -> horizontalLineTo(node.x)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeHorizontalTo -> horizontalLineToRelative(node.dx)
                    is androidx.compose.ui.graphics.vector.PathNode.VerticalTo -> verticalLineTo(node.y)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeVerticalTo -> verticalLineToRelative(node.dy)
                    is androidx.compose.ui.graphics.vector.PathNode.CurveTo -> curveTo(node.x1, node.y1, node.x2, node.y2, node.x3, node.y3)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeCurveTo -> curveToRelative(node.dx1, node.dy1, node.dx2, node.dy2, node.dx3, node.dy3)
                    is androidx.compose.ui.graphics.vector.PathNode.ReflectiveCurveTo -> reflectiveCurveTo(node.x1, node.y1, node.x2, node.y2)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeReflectiveCurveTo -> reflectiveCurveToRelative(node.dx1, node.dy1, node.dx2, node.dy2)
                    is androidx.compose.ui.graphics.vector.PathNode.QuadTo -> quadTo(node.x1, node.y1, node.x2, node.y2)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeQuadTo -> quadToRelative(node.dx1, node.dy1, node.dx2, node.dy2)
                    is androidx.compose.ui.graphics.vector.PathNode.ReflectiveQuadTo -> reflectiveQuadTo(node.x, node.y)
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeReflectiveQuadTo -> reflectiveQuadToRelative(node.dx, node.dy)
                    is androidx.compose.ui.graphics.vector.PathNode.ArcTo -> arcTo(
                        node.horizontalEllipseRadius,
                        node.verticalEllipseRadius,
                        node.theta,
                        node.isMoreThanHalf,
                        node.isPositiveArc,
                        node.arcStartX,
                        node.arcStartY
                    )
                    is androidx.compose.ui.graphics.vector.PathNode.RelativeArcTo -> arcToRelative(
                        node.horizontalEllipseRadius,
                        node.verticalEllipseRadius,
                        node.theta,
                        node.isMoreThanHalf,
                        node.isPositiveArc,
                        node.arcStartDx,
                        node.arcStartDy
                    )
                }
            }
        }
    }

    val AutoAwesome: ImageVector by lazy {
        materialIcon("AppIcons.AutoAwesome") {
            fillPath("M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25L19,9zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25L19,15zM11.5,9.5L9,4L6.5,9.5L1,12l5.5,2.5L9,20l2.5,-5.5L17,12L11.5,9.5zM9.99,12.99L9,15.17l-0.99,-2.18L5.83,12l2.18,-0.99L9,8.83l0.99,2.18L12.17,12L9.99,12.99z")
        }
    }

    val Shield: ImageVector by lazy {
        materialIcon("AppIcons.Shield") {
            fillPath("M12,2L4,5v6.09c0,5.05 3.41,9.76 8,10.91c4.59,-1.15 8,-5.86 8,-10.91V5L12,2zM18,11.09c0,4 -2.55,7.7 -6,8.83c-3.45,-1.13 -6,-4.82 -6,-8.83V6.31l6,-2.12l6,2.12V11.09z")
        }
    }

    val VerifiedUser: ImageVector by lazy {
        materialIcon("AppIcons.VerifiedUser") {
            fillPath("M12,1L3,5v6c0,5.55 3.84,10.74 9,12c5.16,-1.26 9,-6.45 9,-12V5L12,1zM19,11c0,4.52 -2.98,8.69 -7,9.93c-4.02,-1.24 -7,-5.41 -7,-9.93V6.3l7,-3.11l7,3.11V11zM7.41,11.59L6,13l4,4l8,-8l-1.41,-1.42L10,14.17L7.41,11.59z")
        }
    }

    val MenuBook: ImageVector by lazy {
        materialIcon("AppIcons.MenuBook", autoMirror = true) {
            fillPath("M21,5c-1.11,-0.35 -2.33,-0.5 -3.5,-0.5c-1.95,0 -4.05,0.4 -5.5,1.5c-1.45,-1.1 -3.55,-1.5 -5.5,-1.5S2.45,4.9 1,6v14.65c0,0.25 0.25,0.5 0.5,0.5c0.1,0 0.15,-0.05 0.25,-0.05C3.1,20.45 5.05,20 6.5,20c1.95,0 4.05,0.4 5.5,1.5c1.35,-0.85 3.8,-1.5 5.5,-1.5c1.65,0 3.35,0.3 4.75,1.05c0.1,0.05 0.15,0.05 0.25,0.05c0.25,0 0.5,-0.25 0.5,-0.5V6C22.4,5.55 21.75,5.25 21,5zM21,18.5c-1.1,-0.35 -2.3,-0.5 -3.5,-0.5c-1.7,0 -4.15,0.65 -5.5,1.5V8c1.35,-0.85 3.8,-1.5 5.5,-1.5c1.2,0 2.4,0.15 3.5,0.5V18.5z")
        }
    }

    val Psychology: ImageVector by lazy {
        materialIcon("AppIcons.Psychology") {
            fillPath("M13,8.57c-0.79,0 -1.43,0.64 -1.43,1.43s0.64,1.43 1.43,1.43s1.43,-0.64 1.43,-1.43S13.79,8.57 13,8.57zM19.94,9.06c-0.43,-3.27 -3.23,-5.86 -6.53,-6.05C13.27,3 13.14,3 13,3C9.47,3 6.57,5.61 6.08,9l-1.93,3.48c-0.41,0.66 0.07,1.52 0.85,1.52h1v2c0,1.1 0.9,2 2,2h1v3h7v-4.68C18.62,15.07 20.35,12.24 19.94,9.06zM14.89,14.63L14,15.05V19h-3v-3H8v-4H6.7l1.33,-2.33C8.21,7.06 10.35,5 13,5c2.76,0 5,2.24 5,5C18,12.09 16.71,13.88 14.89,14.63z")
        }
    }

    val Tune: ImageVector by lazy {
        materialIcon("AppIcons.Tune") {
            fillPath("M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6H13zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2H21zM15,9h2V7h4V5h-4V3h-2V9z")
        }
    }

    val Groups: ImageVector by lazy {
        materialIcon("AppIcons.Groups") {
            fillPath("M12,12.75c1.63,0 3.07,0.39 4.24,0.9c1.08,0.48 1.76,1.56 1.76,2.73L18,18H6l0,-1.61c0,-1.18 0.68,-2.26 1.76,-2.73C8.93,13.14 10.37,12.75 12,12.75zM4,13c1.1,0 2,-0.9 2,-2c0,-1.1 -0.9,-2 -2,-2s-2,0.9 -2,2C2,12.1 2.9,13 4,13zM5.13,14.1C4.76,14.04 4.39,14 4,14c-0.99,0 -1.93,0.21 -2.78,0.58C0.48,14.9 0,15.62 0,16.43V18h4.5v-1.61C4.5,15.56 4.73,14.78 5.13,14.1zM20,13c1.1,0 2,-0.9 2,-2c0,-1.1 -0.9,-2 -2,-2s-2,0.9 -2,2C18,12.1 18.9,13 20,13zM24,16.43c0,-0.81 -0.48,-1.53 -1.22,-1.85C21.93,14.21 20.99,14 20,14c-0.39,0 -0.76,0.04 -1.13,0.1c0.4,0.68 0.63,1.46 0.63,2.29V18H24V16.43zM12,6c1.66,0 3,1.34 3,3c0,1.66 -1.34,3 -3,3s-3,-1.34 -3,-3C9,7.34 10.34,6 12,6z")
        }
    }

    val PersonAdd: ImageVector by lazy {
        materialIcon("AppIcons.PersonAdd") {
            fillPath("M15,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4s-4,1.79 -4,4S12.79,12 15,12zM15,6c1.1,0 2,0.9 2,2s-0.9,2 -2,2s-2,-0.9 -2,-2S13.9,6 15,6zM15,14c-2.67,0 -8,1.34 -8,4v2h16v-2C23,15.34 17.67,14 15,14zM9,18c0.22,-0.72 3.31,-2 6,-2c2.7,0 5.8,1.29 6,2H9zM6,15v-3h3v-2H6V7H4v3H1v2h3v3H6z")
        }
    }

    val RecordVoiceOver: ImageVector by lazy {
        materialIcon("AppIcons.RecordVoiceOver") {
            fillPath("M9,13c2.21,0 4,-1.79 4,-4c0,-2.21 -1.79,-4 -4,-4S5,6.79 5,9C5,11.21 6.79,13 9,13zM9,7c1.1,0 2,0.9 2,2c0,1.1 -0.9,2 -2,2S7,10.1 7,9C7,7.9 7.9,7 9,7zM9,15c-2.67,0 -8,1.34 -8,4v2h16v-2C17,16.34 11.67,15 9,15zM3,19c0.2,-0.72 3.3,-2 6,-2c2.69,0 5.77,1.28 6,2H3zM16.76,5.36l-1.68,1.69c0.84,1.18 0.84,2.71 0,3.89l1.68,1.69C18.78,10.61 18.78,7.54 16.76,5.36zM20.07,2l-1.63,1.63c2.77,3.02 2.77,7.56 0,10.74L20.07,16C23.97,12.11 23.98,6.05 20.07,2z")
        }
    }

    val ContentCopy: ImageVector by lazy {
        materialIcon("AppIcons.ContentCopy") {
            fillPath("M16,1H4C2.9,1 2,1.9 2,3v14h2V3h12V1zM19,5H8C6.9,5 6,5.9 6,7v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7C21,5.9 20.1,5 19,5zM19,21H8V7h11V21z")
        }
    }

    val CloudSync: ImageVector by lazy {
        materialIcon("AppIcons.CloudSync") {
            fillPath("M21.5,14.98c-0.02,0 -0.03,0 -0.05,0.01C21.2,13.3 19.76,12 18,12c-1.4,0 -2.6,0.83 -3.16,2.02C13.26,14.1 12,15.4 12,17c0,1.66 1.34,3 3,3l6.5,-0.02c1.38,0 2.5,-1.12 2.5,-2.5C24,16.1 22.88,14.98 21.5,14.98zM10,4.26v2.09C7.67,7.18 6,9.39 6,12c0,1.77 0.78,3.34 2,4.44V14h2v6H4v-2h2.73C5.06,16.54 4,14.4 4,12C4,8.27 6.55,5.15 10,4.26zM20,6h-2.73c1.67,1.46 2.73,3.6 2.73,6h-2c0,-2.61 -1.67,-4.82 -4,-5.65V4.26C17.45,5.15 20,8.27 20,12V6z")
        }
    }

    val TheaterComedy: ImageVector by lazy {
        materialIcon("AppIcons.TheaterComedy") {
            fillPath("M19,3h-8v6h2V5h6v5.5c0,2.21 -1.79,4 -4,4c-0.14,0 -0.27,-0.02 -0.41,-0.03l1.34,1.98C18.59,15.86 21,13.48 21,10.5V5C21,3.9 20.1,3 19,3zM14.5,7.5c0.55,0 1,0.45 1,1s-0.45,1 -1,1s-1,-0.45 -1,-1S13.95,7.5 14.5,7.5zM18.5,7.5c0.55,0 1,0.45 1,1s-0.45,1 -1,1s-1,-0.45 -1,-1S17.95,7.5 18.5,7.5zM3,9v5.5C3,18.09 5.91,21 9.5,21S16,18.09 16,14.5V9H3zM14,14.5c0,2.48 -2.02,4.5 -4.5,4.5S5,16.98 5,14.5V11h9V14.5zM7.5,12.5c-0.55,0 -1,0.45 -1,1s0.45,1 1,1s1,-0.45 1,-1S8.05,12.5 7.5,12.5zM11.5,12.5c-0.55,0 -1,0.45 -1,1s0.45,1 1,1s1,-0.45 1,-1S12.05,12.5 11.5,12.5zM9.5,17.5c1.25,0 2.27,-0.78 2.65,-1.88h-5.3C7.23,16.72 8.25,17.5 9.5,17.5z")
        }
    }

    val Stop: ImageVector by lazy {
        materialIcon("AppIcons.Stop") {
            fillPath("M8,6h8c1.1,0 2,0.9 2,2v8c0,1.1 -0.9,2 -2,2H8c-1.1,0 -2,-0.9 -2,-2V8C6,6.9 6.9,6 8,6z")
        }
    }

    val RestartAlt: ImageVector by lazy {
        materialIcon("AppIcons.RestartAlt") {
            fillPath("M12,5V2.21c0,-0.45 -0.54,-0.67 -0.85,-0.35L7.35,5.65c-0.2,0.2 -0.2,0.51 0,0.71l3.79,3.79C11.46,10.46 12,10.24 12,9.79V7c3.73,0 6.68,3.42 5.86,7.29c-0.47,2.27 -2.31,4.1 -4.57,4.57C9.71,19.6 6.46,17.07 6.06,13.68C5.98,13.06 5.45,12.6 4.82,12.6c-0.75,0 -1.32,0.66 -1.23,1.4c0.57,4.73 4.84,8.32 9.81,7.87c4.05,-0.37 7.36,-3.61 7.82,-7.66C21.82,9.14 17.64,5 12,5z")
        }
    }

    val SmartToy: ImageVector by lazy {
        materialIcon("AppIcons.SmartToy") {
            fillPath("M20,9V7c0,-1.1 -0.9,-2 -2,-2h-3c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5H6C4.9,5 4,5.9 4,7v2c-1.66,0 -3,1.34 -3,3s1.34,3 3,3v4c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2v-4c1.66,0 3,-1.34 3,-3S21.66,9 20,9zM18,19H6V7h12V19zM9,13c-0.83,0 -1.5,-0.67 -1.5,-1.5S8.17,10 9,10s1.5,0.67 1.5,1.5S9.83,13 9,13zM15,13c-0.83,0 -1.5,-0.67 -1.5,-1.5S14.17,10 15,10s1.5,0.67 1.5,1.5S15.83,13 15,13zM8,15h8v2H8V15z")
        }
    }
}
