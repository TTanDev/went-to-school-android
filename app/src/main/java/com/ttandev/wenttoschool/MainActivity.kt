package com.ttandev.wenttoschool

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.ecard.EcardStore
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.ui.MainApp
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    private lateinit var academicStore: AcademicStore
    private lateinit var showerStore: ShowerStore
    private lateinit var ecardStore: EcardStore
    private val openShowerTrigger = mutableIntStateOf(0)
    private var widgetActionSeq = 0
    private val widgetActionEvent = mutableStateOf<Pair<Int, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        enableHighRefreshRate()
        com.ttandev.wenttoschool.widget.CourseWidgetScheduler.scheduleNext(applicationContext)
        academicStore = AcademicStore(applicationContext)
        showerStore = ShowerStore(applicationContext)
        ecardStore = EcardStore(applicationContext)
        handleIntentExtras(intent)
        setContent {
            MainApp(
                academicStore = academicStore,
                showerStore = showerStore,
                ecardStore = ecardStore,
                openActiveShowerTrigger = openShowerTrigger.intValue,
                widgetActionEvent = widgetActionEvent.value
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent?.getBooleanExtra("open_shower_active", false) == true) {
            openShowerTrigger.intValue++
        }
        val action = intent?.getStringExtra("widget_action")
        if (!action.isNullOrBlank()) {
            widgetActionSeq++
            widgetActionEvent.value = widgetActionSeq to action
        }
    }

    /** 主动向系统申请屏幕支持的最高刷新率（适配 90Hz / 120Hz / 144Hz 机型，避免被 OEM 锁 60Hz） */
    private fun enableHighRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > 60f) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                    preferredRefreshRate = bestMode.refreshRate
                }
            }
        }
    }
}
