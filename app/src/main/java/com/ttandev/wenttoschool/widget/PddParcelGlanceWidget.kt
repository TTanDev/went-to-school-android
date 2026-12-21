package com.ttandev.wenttoschool.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ttandev.wenttoschool.R

/**
 * 2×2 拼多多取件桌面小组件：
 * - 左侧区域一键直达拼多多身份码；
 * - 右侧区域一键直达拼多多快递列表；
 * - 直接通过 ACTION_VIEW 吊起 pinduoduo:// scheme，无需经主 App 中转。
 */
class PddParcelGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bgBitmap = WidgetStyleStore.loadBackgroundBitmap(context, WtsWidgetKind.PDD_PARCEL)
        val customTextColor = WidgetStyleStore.textColor(context, WtsWidgetKind.PDD_PARCEL)
        provideContent {
            PddParcelWidgetContent(
                bgBitmap = bgBitmap,
                customTextColor = customTextColor
            )
        }
    }
}

@Composable
private fun PddParcelWidgetContent(
    bgBitmap: Bitmap?,
    customTextColor: Color?
) {
    val primaryText = customTextColor ?: Color(0xFF1A1C1E)
    val idCodeIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    val packagesIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("pinduoduo://com.xunmeng.pinduoduo/mdkd/package")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .let { mod -> if (bgBitmap == null) mod.background(ColorProvider(Color(0xFFFFF8F6))) else mod }
    ) {
        if (bgBitmap != null) {
            Image(
                provider = ImageProvider(bgBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(11.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(7.dp)
                        .cornerRadius(4.dp)
                        .background(ColorProvider(Color(0xFFE02E24)))
                ) {}
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = "拼多多取件",
                    style = TextStyle(
                        color = ColorProvider(primaryText),
                        fontSize = fixedSp(12f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                PddHalfTile(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .clickable(actionStartActivity(idCodeIntent)),
                    iconRes = R.drawable.ic_widget_pdd_qr,
                    title = "身份码",
                    titleColor = primaryText,
                    tileBg = Color(0x14E02E24),
                    badgeBg = Color(0x22E02E24)
                )
                Spacer(GlanceModifier.width(8.dp))
                PddHalfTile(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .clickable(actionStartActivity(packagesIntent)),
                    iconRes = R.drawable.ic_widget_pdd_parcel,
                    title = "快递列表",
                    titleColor = primaryText,
                    tileBg = Color(0x14F97316),
                    badgeBg = Color(0x22F97316)
                )
            }
        }
    }
}

@Composable
private fun PddHalfTile(
    modifier: GlanceModifier,
    iconRes: Int,
    title: String,
    titleColor: Color,
    tileBg: Color,
    badgeBg: Color
) {
    Column(
        modifier = modifier
            .cornerRadius(14.dp)
            .background(ColorProvider(tileBg))
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .cornerRadius(17.dp)
                .background(ColorProvider(badgeBg)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = title,
                modifier = GlanceModifier.size(18.dp)
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = title,
            style = TextStyle(
                color = ColorProvider(titleColor),
                fontSize = fixedSp(11.5f),
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

class PddParcelGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PddParcelGlanceWidget()
}
