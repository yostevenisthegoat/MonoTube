package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.SponsorSegment
import com.example.data.model.StreamSource
import com.example.data.remote.Formatters
import com.example.ui.viewmodel.PlaybackProgress
import kotlinx.coroutines.flow.StateFlow

/**
 * Isolated single-cycle scrubber bar.
 * Collects [progressFlow] locally and stores drag state locally so dragging never
 * recomposes WatchPlayerOverlay, LazyColumn, or parent controls.
 */
@Composable
fun IsolatedScrubBar(
    progressFlow: StateFlow<PlaybackProgress>,
    sponsorSegments: List<SponsorSegment>,
    selectedSource: StreamSource?,
    isFullscreen: Boolean,
    onSeekTo: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val durMs = progress.durationMs.coerceAtLeast(1L)
    val liveFrac = (progress.positionMs.coerceIn(0L, durMs)).toFloat() / durMs.toFloat()

    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(liveFrac) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val displayFrac = if (isDragging) dragFrac else liveFrac
    val displayPosMs = (displayFrac * durMs).toLong().coerceIn(0L, durMs)

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 5.dp else 3.dp,
        animationSpec = tween(140),
        label = "scrub_track_height"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 5.5.dp,
        animationSpec = tween(140),
        label = "scrub_thumb_radius"
    )
    val accentColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durMs) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        onSeekTo((frac * durMs).toLong())
                    }
                }
                .pointerInput(durMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFrac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFrac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val targetMs = (dragFrac * durMs).toLong()
                            isDragging = false
                            onSeekTo(targetMs)
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            ) {
                val trackH = trackHeight.toPx()
                val cy = size.height / 2f
                val trackTop = cy - trackH / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)

                // Inactive background track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )

                // Active progress track
                val activeW = (displayFrac * size.width).coerceIn(0f, size.width)
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(0f, trackTop),
                    size = Size(activeW, trackH),
                    cornerRadius = corner
                )

                // SponsorBlock segment markers
                if (sponsorSegments.isNotEmpty() && durMs > 1000L) {
                    val durSec = durMs / 1000f
                    sponsorSegments.forEach { seg ->
                        val startFrac = (seg.startSec / durSec).coerceIn(0f, 1f)
                        val endFrac = (seg.endSec / durSec).coerceIn(startFrac, 1f)
                        val left = startFrac * size.width
                        val width = ((endFrac - startFrac) * size.width).coerceAtLeast(4f)
                        drawRoundRect(
                            color = segmentColor(seg.category),
                            topLeft = Offset(left, trackTop),
                            size = Size(width, trackH),
                            cornerRadius = corner
                        )
                    }
                }

                // Glowing thumb
                val thumbX = activeW.coerceIn(thumbRadius.toPx(), size.width - thumbRadius.toPx())
                if (isDragging) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = thumbRadius.toPx() * 1.75f,
                        center = Offset(thumbX, cy)
                    )
                }
                drawCircle(
                    color = accentColor,
                    radius = thumbRadius.toPx(),
                    center = Offset(thumbX, cy)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${Formatters.formatMillis(displayPosMs)} / ${Formatters.formatMillis(durMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White
            )
            Spacer(Modifier.weight(1f))
            if (selectedSource != null) {
                Text(
                    text = selectedSource.qualityLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.width(8.dp))
            }
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = stringResource(R.string.action_fullscreen),
                    tint = Color.White
                )
            }
        }
    }
}

private class EmbedErrorBridge(
    private val onEmbedBlocked: () -> Unit
) {
    @JavascriptInterface
    fun onError(code: Int) {
        onEmbedBlocked()
    }
}

/**
 * Persistent SPF-capable YouTube IFrame / Mobile WebView fallback.
 * Uses loadDataWithBaseURL("https://www.youtube.com/", ...) with valid Origin & Referer
 * to eliminate YouTube Error 103 / Error 153 configuration rejections, supports partial
 * video-to-video switching via loadVideoById() without reloading the page, and falls
 * back to m.youtube.com watch view if an uploader disables embedding (101/150).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrivacyEmbedWebView(
    videoId: String,
    proxyEmbedUrls: List<String> = emptyList(),
    onMinimize: () -> Unit
) {
    val context = LocalContext.current
    val currentVideoId by rememberUpdatedState(videoId)
    val currentProxyUrls by rememberUpdatedState(proxyEmbedUrls)
    var proxyIndex by remember { mutableIntStateOf(-1) }
    var lastLoadedVideoId by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var iframeFailedOnce by remember { mutableStateOf(false) }
    var allMirrorsBlocked by remember { mutableStateOf(false) }

    fun loadTargetForState(wv: WebView, vid: String, idx: Int, proxies: List<String>) {
        allMirrorsBlocked = false
        if (idx >= 0 && idx < proxies.size) {
            wv.loadUrl(proxies[idx])
        } else {
            wv.loadDataWithBaseURL(
                "https://www.youtube.com/",
                buildIframePlayerHtml(vid),
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    fun handleMirrorOrEmbedError(wv: WebView) {
        val nextProxyIdx = if (proxyIndex >= 0) proxyIndex + 1 else currentProxyUrls.size
        when {
            nextProxyIdx < currentProxyUrls.size -> {
                proxyIndex = nextProxyIdx
                wv.loadUrl(currentProxyUrls[nextProxyIdx])
            }
            proxyIndex >= 0 && !iframeFailedOnce -> {
                // Exhausted Invidious mirrors -> cleanly switch to YouTube-nocookie IFrame
                proxyIndex = -1
                loadTargetForState(wv, currentVideoId, -1, currentProxyUrls)
            }
            proxyIndex == -1 && !iframeFailedOnce -> {
                iframeFailedOnce = true
                if (currentProxyUrls.isNotEmpty()) {
                    proxyIndex = 0
                    loadTargetForState(wv, currentVideoId, 0, currentProxyUrls)
                } else {
                    allMirrorsBlocked = true
                }
            }
            else -> {
                allMirrorsBlocked = true
            }
        }
    }

    // Reset mode cleanly on video change or when freshly verified proxy URLs arrive
    androidx.compose.runtime.LaunchedEffect(videoId, proxyEmbedUrls) {
        iframeFailedOnce = false
        allMirrorsBlocked = false
        val targetIdx = if (proxyEmbedUrls.isNotEmpty()) 0 else -1
        proxyIndex = targetIdx
        webViewRef?.let { wv ->
            if (lastLoadedVideoId != videoId || targetIdx >= 0) {
                lastLoadedVideoId = videoId
                loadTargetForState(wv, videoId, targetIdx, proxyEmbedUrls)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (reqUrl.contains("accounts.google.com", ignoreCase = true) ||
                                reqUrl.contains("ServiceLogin", ignoreCase = true)
                            ) {
                                return true
                            }
                            return false
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                view?.post { handleMirrorOrEmbedError(view) }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                view?.post { handleMirrorOrEmbedError(view) }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view ?: return
                            // Catch 403 Forbidden / Cloudflare / bot-block pages loaded as HTML
                            view.evaluateJavascript(
                                """
                                (function(){
                                  var t = (document.title || '') + ' ' + ((document.body && document.body.innerText) ? document.body.innerText.slice(0, 1200) : '');
                                  var low = t.toLowerCase();
                                  if (low.indexOf('403 forbidden') !== -1 ||
                                      low.indexOf('access denied') !== -1 ||
                                      low.indexOf('just a moment') !== -1 ||
                                      low.indexOf('sign in to confirm') !== -1 ||
                                      low.trim() === 'forbidden') {
                                    return 'BLOCKED';
                                  }
                                  return 'OK';
                                })();
                                """.trimIndent()
                            ) { res ->
                                if (res?.contains("BLOCKED") == true) {
                                    view.post { handleMirrorOrEmbedError(view) }
                                }
                            }
                        }
                    }
                    addJavascriptInterface(
                        EmbedErrorBridge {
                            post { handleMirrorOrEmbedError(this@apply) }
                        },
                        "MonotubeBridge"
                    )
                    lastLoadedVideoId = currentVideoId
                    val startIdx = if (currentProxyUrls.isNotEmpty()) 0 else -1
                    proxyIndex = startIdx
                    loadTargetForState(this, currentVideoId, startIdx, currentProxyUrls)
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
                if (lastLoadedVideoId != videoId) {
                    lastLoadedVideoId = videoId
                    if (proxyIndex >= 0 && proxyIndex < proxyEmbedUrls.size) {
                        webView.loadUrl(proxyEmbedUrls[proxyIndex])
                    } else {
                        val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
                        webView.evaluateJavascript("window.monotubeLoadVideo('$safeId');") { result ->
                            if (result == null || result == "null" || result == "false") {
                                loadTargetForState(webView, safeId, -1, proxyEmbedUrls)
                            }
                        }
                    }
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            },
            modifier = Modifier.fillMaxSize()
        )

        if (allMirrorsBlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF101012))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Stream temporarily restricted on this network",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap retry to test another extractor or open externally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val wv = webViewRef ?: return@Button
                            iframeFailedOnce = false
                            allMirrorsBlocked = false
                            val nextIdx = if (currentProxyUrls.isNotEmpty()) 0 else -1
                            proxyIndex = nextIdx
                            loadTargetForState(wv, currentVideoId, nextIdx, currentProxyUrls)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", color = MaterialTheme.colorScheme.onPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.youtube.com/watch?v=$currentVideoId")
                                )
                                context.startActivity(intent)
                            }
                        },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Browser", color = Color.White)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = Color.White
                )
            }

            if (proxyEmbedUrls.isNotEmpty()) {
                Surface(
                    onClick = {
                        val wv = webViewRef ?: return@Surface
                        val nextIdx = if (proxyIndex + 1 >= proxyEmbedUrls.size) -1 else proxyIndex + 1
                        proxyIndex = nextIdx
                        iframeFailedOnce = false
                        loadTargetForState(wv, currentVideoId, nextIdx, currentProxyUrls)
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (proxyIndex >= 0) "Switch Mirror (${proxyIndex + 1})" else "No-Sign-In Mirror",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun buildIframePlayerHtml(videoId: String): String {
    val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <style>
            html, body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
            #player { width:100%; height:100%; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer = null;
            var pendingId = '$safeId';
            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                width: '100%',
                height: '100%',
                videoId: pendingId,
                host: 'https://www.youtube-nocookie.com',
                playerVars: {
                  autoplay: 1,
                  playsinline: 1,
                  rel: 0,
                  modestbranding: 1,
                  fs: 1,
                  origin: 'https://www.youtube.com'
                },
                events: {
                  onReady: function(e) { e.target.playVideo(); },
                  onError: function(e) {
                    if (window.MonotubeBridge && window.MonotubeBridge.onError) {
                      window.MonotubeBridge.onError(e.data || 103);
                    }
                  }
                }
              });
            }
            window.monotubeLoadVideo = function(nextId) {
              pendingId = nextId;
              if (ytPlayer && typeof ytPlayer.loadVideoById === 'function') {
                ytPlayer.loadVideoById(nextId);
                return true;
              }
              return false;
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}
