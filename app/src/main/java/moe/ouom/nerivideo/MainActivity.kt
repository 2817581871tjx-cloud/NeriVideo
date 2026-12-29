package moe.ouom.nerivideo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.IntentRouter
import moe.ouom.nerivideo.ui.NeriVideoApp
import moe.ouom.nerivideo.ui.theme.NeriVideoTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 提前初始化音效控制器：读取音效设置、注册音频设备回调、发布 DSP 状态
        EffectsController.get(applicationContext)
        handleIntent(intent)
        setContent {
            NeriVideoTheme {
                NeriVideoApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            IntentRouter.submit(intent.data)
        }
    }
}