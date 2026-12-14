package com.haniglass.app.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haniglass.app.HaniGlassApp
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassBackdrop
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface

/**
 * 交互式 Cloudflare 安全验证页（严格遵循用户手动完成验证后同步 cf_clearance Cookie）。
 */
class CloudflareActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        @Volatile
        var onVerificationDone: ((String?) -> Unit)? = null
    }

    private val progressState = mutableIntStateOf(0)
    private var completed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as HaniGlassApp
        val targetUrl = intent.getStringExtra(EXTRA_URL) ?: app.network.currentBaseUrl()

        setContent {
            val glassConfig by app.prefs.glassConfig.collectAsState()
            HaniGlassTheme(config = glassConfig) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LiquidGlassBackdrop()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(20.dp),
                            elevated = true,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.Back,
                                        contentDescription = "关闭",
                                        onClick = { finishWithCookie(null) },
                                        size = 36.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Cloudflare 安全验证",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "请在下方完成人机验证，通过后自动返回",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            }
                        }

                        if (progressState.intValue in 1..99) {
                            LinearProgressIndicator(
                                progress = { progressState.intValue / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                            )
                        }

                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            factory = { createVerificationWebView(targetUrl) },
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createVerificationWebView(url: String): WebView {
        return WebView(this).apply {
            val webView = this
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = HanimeMirrors.USER_AGENT
            }
            val cookieManager = CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean = false
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressState.intValue = newProgress
                    if (newProgress >= 90 && !completed) {
                        view?.postDelayed({
                            val cookies = cookieManager.getCookie(url).orEmpty()
                            if (cookies.contains("cf_clearance") && !completed) {
                                cookieManager.flush()
                                finishWithCookie(cookies)
                            }
                        }, 900)
                    }
                }
            }
            loadUrl(url)
        }
    }

    private fun finishWithCookie(cookie: String?) {
        if (completed) return
        completed = true
        val callback = onVerificationDone
        onVerificationDone = null
        callback?.invoke(cookie)
        finish()
    }

    override fun onDestroy() {
        if (!completed) {
            val callback = onVerificationDone
            onVerificationDone = null
            callback?.invoke(null)
        }
        super.onDestroy()
    }
}
