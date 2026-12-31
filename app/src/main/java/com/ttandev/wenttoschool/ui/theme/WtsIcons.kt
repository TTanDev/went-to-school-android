package com.ttandev.wenttoschool.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 补齐 Material 图标子集里缺失的符号，语义与 iOS 的 SF Symbols 一一对应，
 * 避免电费 / 等级卡 / 小组件 / 取件 这些不同功能共用一个图标：
 * - 宿舍电费 -> bolt.fill
 * - 学生等级卡 -> person.text.rectangle
 * - 小组件 -> square.grid.2x2
 * - 检查更新 -> arrow.triangle.2.circlepath
 * - 拼多多取件 -> shippingbox.fill
 * - 洗刷刷 · 多功能 -> rectangle.split.2x1.fill
 */
object WtsIcons {
    /** 闪电：宿舍电费（对应 iOS bolt.fill） */
    val Bolt: ImageVector by lazy {
        buildIcon("Bolt") { addSvg("M13.4 2.2 5.2 13.5h4.9L8.6 21.8 18.8 10.2h-5.1l1.7-8z") }
    }

    /** 2×2 网格：小组件（对应 iOS square.grid.2x2） */
    val Grid2x2: ImageVector by lazy {
        buildIcon("Grid2x2") {
            addSvg("M4.8 3h4.4a1.8 1.8 0 0 1 1.8 1.8v4.4a1.8 1.8 0 0 1-1.8 1.8H4.8a1.8 1.8 0 0 1-1.8-1.8V4.8A1.8 1.8 0 0 1 4.8 3z")
            addSvg("M14.8 3h4.4a1.8 1.8 0 0 1 1.8 1.8v4.4a1.8 1.8 0 0 1-1.8 1.8h-4.4A1.8 1.8 0 0 1 13 9.2V4.8A1.8 1.8 0 0 1 14.8 3z")
            addSvg("M4.8 13h4.4a1.8 1.8 0 0 1 1.8 1.8v4.4a1.8 1.8 0 0 1-1.8 1.8H4.8A1.8 1.8 0 0 1 3 19.2v-4.4A1.8 1.8 0 0 1 4.8 13z")
            addSvg("M14.8 13h4.4a1.8 1.8 0 0 1 1.8 1.8v4.4a1.8 1.8 0 0 1-1.8 1.8h-4.4A1.8 1.8 0 0 1 13 19.2v-4.4A1.8 1.8 0 0 1 14.8 13z")
        }
    }

    /** 人像卡片：学生等级卡（对应 iOS person.text.rectangle） */
    val PersonCard: ImageVector by lazy {
        buildIcon("PersonCard") {
            // 外框 + 内框用 EvenOdd 镂空成描边
            addSvg(
                "M5.5 4h13A3 3 0 0 1 21.5 7v10a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z" +
                    "M5.5 5.8h13a1.4 1.4 0 0 1 1.4 1.4v9.6a1.4 1.4 0 0 1-1.4 1.4h-13a1.4 1.4 0 0 1-1.4-1.4V7.2A1.4 1.4 0 0 1 5.5 5.8z",
                evenOdd = true
            )
            addSvg("M8.1 8.6a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4z")
            addSvg("M5 15.3c0-1.6 1.4-2.8 3.1-2.8s3.1 1.2 3.1 2.8v.5H5v-.5z")
            addSvg("M12.8 8.6h5.2a0.7 0.7 0 0 1 0 1.4h-5.2a0.7 0.7 0 0 1 0-1.4z")
            addSvg("M12.8 11.15h5.2a0.7 0.7 0 0 1 0 1.4h-5.2a0.7 0.7 0 0 1 0-1.4z")
            addSvg("M12.8 13.7h5.2a0.7 0.7 0 0 1 0 1.4h-5.2a0.7 0.7 0 0 1 0-1.4z")
        }
    }

    /** 双箭头循环：检查更新（对应 iOS arrow.triangle.2.circlepath） */
    val Sync: ImageVector by lazy {
        buildIcon("Sync") {
            addSvg("M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46C19.54 15.03 20 13.57 20 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74C4.46 8.97 4 10.43 4 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z")
        }
    }

    /** 纸箱：拼多多取件（对应 iOS shippingbox.fill） */
    val Parcel: ImageVector by lazy {
        buildIcon("Parcel") {
            addSvg("M20 2H4C3 2 2 2.9 2 4v3.01C2 7.73 2.43 8.35 3 8.7V20c0 1.1 1.1 2 2 2h14c.9 0 2-.9 2-2V8.7c.57-.35 1-.97 1-1.69V4C22 2.9 21 2 20 2zM15 14H9v-2h6v2zM20 7H4V4h16v3z")
        }
    }


    /** 楼房：查空教室（对应 iOS building.2.fill） */
    val Building: ImageVector by lazy {
        buildIcon("Building") {
            addSvg("M17 11V3H7v4H3v14h8v-4h2v4h8V11h-4zM7 19H5v-2h2v2zm0-4H5v-2h2v2zm0-4H5V9h2v2zm4 4H9v-2h2v2zm0-4H9V9h2v2zm0-4H9V5h2v2zm4 8h-2v-2h2v2zm0-4h-2V9h2v2zm0-4h-2V5h2v2zm4 12h-2v-2h2v2zm0-4h-2v-2h2v2z")
        }
    }

    /** 历史时钟：历史课表（对应 iOS clock.arrow.circlepath） */
    val History: ImageVector by lazy {
        buildIcon("History") {
            addSvg("M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z")
        }
    }

    /** 左右分栏：洗刷刷 · 多功能（对应 iOS rectangle.split.2x1.fill） */
    val Split2x1: ImageVector by lazy {
        buildIcon("Split2x1") {
            addSvg("M4 4h4.8A2 2 0 0 1 10.8 6v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z")
            addSvg("M15.2 4H20a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4.8a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z")
        }
    }
}

private fun buildIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

private fun ImageVector.Builder.addSvg(path: String, evenOdd: Boolean = false) {
    addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
        fill = SolidColor(Color.Black)
    )
}
