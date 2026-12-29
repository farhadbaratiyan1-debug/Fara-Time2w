package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.FaraDarkBase
import com.example.ui.theme.FaraLightBase
import com.example.ui.theme.FaraTimeTheme

class MainActivity : ComponentActivity() {

    private lateinit var notificationHelper: NotificationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationHelper = NotificationHelper(this)
        updateSystemBars(isLight = false)

        setContent {
            var isLightGlass by remember { mutableStateOf(false) }

            LaunchedEffect(isLightGlass) {
                updateSystemBars(isLight = isLightGlass)
            }

            FaraTimeTheme(darkTheme = !isLightGlass) {
                FaraTimeWebScreen(
                    isLightGlass = isLightGlass,
                    notificationHelper = notificationHelper,
                    onThemeChanged = { light -> isLightGlass = light },
                    onExitRequested = { finish() }
                )
            }
        }
    }

    private fun updateSystemBars(isLight: Boolean) {
        val style = if (isLight) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FaraTimeWebScreen(
    isLightGlass: Boolean,
    notificationHelper: NotificationHelper,
    onThemeChanged: (Boolean) -> Unit,
    onExitRequested: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully ignored if declined; in-app toasts still work */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationHelper.hasPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler {
        val webView = webViewRef
        if (webView == null) {
            onExitRequested()
            return@BackHandler
        }
        webView.evaluateJavascript("window.faraHandleBack ? window.faraHandleBack() : false") { result ->
            if (result != "true") {
                onExitRequested()
            }
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.destroy()
        }
    }

    val containerBg = if (isLightGlass) FaraLightBase else FaraDarkBase
    val webViewDescription = context.getString(R.string.webview_title)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(containerBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("fara_time_root")
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fara_time_webview")
                .semantics { contentDescription = webViewDescription },
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.parseColor("#060B18"))
                    overScrollMode = View.OVER_SCROLL_NEVER
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowFileAccess = true
                        allowContentAccess = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        builtInZoomControls = false
                        displayZoomControls = false
                        setSupportZoom(false)
                        mediaPlaybackRequiresUserGesture = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }

                    val bridge = FaraNativeBridge(
                        context = ctx,
                        notificationHelper = notificationHelper,
                        onThemeChanged = onThemeChanged
                    )
                    addJavascriptInterface(bridge, "FaraNativeBridge")

                    webChromeClient = object : WebChromeClient() {
                        override fun onJsConfirm(
                            view: WebView?,
                            url: String?,
                            message: String?,
                            result: JsResult?
                        ): Boolean {
                            result?.confirm()
                            return true
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val uri: Uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase().orEmpty()
                            if (scheme == "file" || scheme == "data" || scheme == "about" || scheme == "blob") {
                                return false
                            }
                            if (scheme == "http" || scheme == "https") {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    ctx.startActivity(intent)
                                } catch (_: Exception) {
                                    // Ignore if no browser installed
                                }
                                return true
                            }
                            return true
                        }
                    }

                    loadUrl("file:///android_asset/fara_time.html")
                    webViewRef = this
                }
            },
            update = { webView ->
                webView.setBackgroundColor(
                    AndroidColor.parseColor(if (isLightGlass) "#DBEAFE" else "#060B18")
                )
            }
        )
    }
}
