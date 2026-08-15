package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ConsoleLogItem
import com.example.data.model.LogLevel
import com.example.data.model.ViewportMode
import com.example.ui.theme.*

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NormalPreviewView(
    bundledHtml: String,
    logs: List<ConsoleLogItem>,
    isTunnelActive: Boolean,
    onAddLog: (LogLevel, String) -> Unit,
    onClearLogs: () -> Unit,
    onOpenTunnelModal: () -> Unit,
    onOpenExternalBrowser: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var viewportMode by remember { mutableStateOf(ViewportMode.FULLSCREEN) }
    var isConsoleOpen by remember { mutableStateOf(false) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    val errorCount = remember(logs) { logs.count { it.level == LogLevel.ERROR } }

    val injectedHtml = remember(bundledHtml) {
        val consoleHookScript = """
            <style>
            /* Default dark canvas to prevent initial white screen flash */
            html, body {
                background-color: #0D0D0F;
                color: #ECECED;
            }
            </style>
            <script>
            (function() {
                var oldLog = console.log;
                var oldWarn = console.warn;
                var oldErr = console.error;
                console.log = function() {
                    var args = Array.prototype.slice.call(arguments).join(' ');
                    if (window.AndroidConsole) { window.AndroidConsole.log(args); }
                    oldLog.apply(console, arguments);
                };
                console.warn = function() {
                    var args = Array.prototype.slice.call(arguments).join(' ');
                    if (window.AndroidConsole) { window.AndroidConsole.warn(args); }
                    oldWarn.apply(console, arguments);
                };
                console.error = function() {
                    var args = Array.prototype.slice.call(arguments).join(' ');
                    if (window.AndroidConsole) { window.AndroidConsole.error(args); }
                    oldErr.apply(console, arguments);
                };
                window.onerror = function(msg, url, line, col, error) {
                    if (window.AndroidConsole) {
                        window.AndroidConsole.error("Runtime Error: " + msg + " at line " + line);
                    }
                };
            })();
            </script>
        """.trimIndent()

        if (bundledHtml.contains("<head>", ignoreCase = true)) {
            bundledHtml.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n$consoleHookScript")
        } else {
            consoleHookScript + "\n" + bundledHtml
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TZeronBgDark)
            .testTag("normal_preview_screen")
    ) {
        // Preview Header Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(TZeronSurface)
                .border(0.5.dp, TZeronBorder)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Viewport Switcher
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ViewportButton(
                    icon = TZeronIcons.Fullscreen,
                    isSelected = viewportMode == ViewportMode.FULLSCREEN,
                    label = "Fluid"
                ) { viewportMode = ViewportMode.FULLSCREEN }

                ViewportButton(
                    icon = TZeronIcons.Mobile,
                    isSelected = viewportMode == ViewportMode.MOBILE,
                    label = "Phone"
                ) { viewportMode = ViewportMode.MOBILE }

                ViewportButton(
                    icon = TZeronIcons.Tablet,
                    isSelected = viewportMode == ViewportMode.TABLET,
                    label = "Tablet"
                ) { viewportMode = ViewportMode.TABLET }

                ViewportButton(
                    icon = TZeronIcons.Desktop,
                    isSelected = viewportMode == ViewportMode.DESKTOP,
                    label = "Desktop"
                ) { viewportMode = ViewportMode.DESKTOP }
            }

            // Actions: Browser, Public Tunnel, Reload, Console Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Open in External Browser Button
                PreviewActionButton(
                    icon = TZeronIcons.Public,
                    contentDescription = "Open in External Browser",
                    label = "BROWSER",
                    onClick = onOpenExternalBrowser,
                    testTag = "preview_external_browser_btn"
                )

                // Tunnel indicator button
                Surface(
                    modifier = Modifier
                        .clickable { onOpenTunnelModal() }
                        .testTag("preview_tunnel_btn"),
                    color = if (isTunnelActive) TZeronSurfaceElevated else TZeronSurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        0.5.dp,
                        if (isTunnelActive) TZeronAccentBlue else TZeronBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isTunnelActive) TZeronIcons.Public else TZeronIcons.Offline,
                            contentDescription = "Public Tunnel",
                            tint = if (isTunnelActive) TZeronAccentBlue else TZeronTextMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isTunnelActive) "LIVE" else "LOCAL",
                            color = if (isTunnelActive) TZeronAccentBlue else TZeronTextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Reload button
                Surface(
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { webViewInstance?.reload() }
                        .testTag("preview_reload_btn"),
                    color = TZeronSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = TZeronIcons.Refresh,
                            contentDescription = "Reload Preview",
                            tint = TZeronTextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Console Drawer Toggle Button
                Surface(
                    modifier = Modifier
                        .clickable { isConsoleOpen = !isConsoleOpen }
                        .testTag("toggle_console_drawer_btn"),
                    color = if (errorCount > 0) Color(0x33EF4444) else if (isConsoleOpen) TZeronSurfaceElevated else TZeronSurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        0.5.dp,
                        if (errorCount > 0) TZeronError else if (isConsoleOpen) TZeronTextPrimary else TZeronBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TZeronIcons.Terminal,
                            contentDescription = "Console",
                            tint = if (errorCount > 0) TZeronError else if (isConsoleOpen) TZeronTextPrimary else TZeronTextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        if (errorCount > 0) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$errorCount",
                                color = TZeronError,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Viewport Frame Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(TZeronBgDark),
            contentAlignment = Alignment.Center
        ) {
            val frameModifier = when (viewportMode) {
                ViewportMode.FULLSCREEN -> Modifier.fillMaxSize()
                ViewportMode.MOBILE -> Modifier
                    .width(360.dp)
                    .fillMaxHeight(0.94f)
                    .border(1.dp, TZeronBorder, shape = RoundedCornerShape(20.dp))
                ViewportMode.TABLET -> Modifier
                    .width(520.dp)
                    .fillMaxHeight(0.96f)
                    .border(1.dp, TZeronBorder, shape = RoundedCornerShape(20.dp))
                ViewportMode.DESKTOP -> Modifier
                    .fillMaxWidth(0.96f)
                    .fillMaxHeight(0.94f)
                    .border(1.dp, TZeronBorder, shape = RoundedCornerShape(16.dp))
            }

            Box(
                modifier = frameModifier
                    .background(TZeronBgDark)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.parseColor("#0D0D0F"))
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowContentAccess = true
                            settings.allowFileAccess = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true

                            addJavascriptInterface(object {
                                @JavascriptInterface
                                fun log(msg: String) {
                                    post { onAddLog(LogLevel.LOG, msg) }
                                }
                                @JavascriptInterface
                                fun warn(msg: String) {
                                    post { onAddLog(LogLevel.WARN, msg) }
                                }
                                @JavascriptInterface
                                fun error(msg: String) {
                                    post { onAddLog(LogLevel.ERROR, msg) }
                                }
                            }, "AndroidConsole")

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    view?.setBackgroundColor(android.graphics.Color.parseColor("#0D0D0F"))
                                    super.onPageStarted(view, url, favicon)
                                }
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.setBackgroundColor(android.graphics.Color.parseColor("#0D0D0F"))
                                    super.onPageFinished(view, url)
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    consoleMessage?.let {
                                        val level = when (it.messageLevel()) {
                                            ConsoleMessage.MessageLevel.ERROR -> LogLevel.ERROR
                                            ConsoleMessage.MessageLevel.WARNING -> LogLevel.WARN
                                            else -> LogLevel.LOG
                                        }
                                        onAddLog(level, it.message())
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }
                            }

                            tag = injectedHtml
                            loadDataWithBaseURL("https://tzeron.local/", injectedHtml, "text/html", "UTF-8", null)
                            webViewInstance = this
                        }
                    },
                    update = { view ->
                        if (view.tag != injectedHtml) {
                            view.tag = injectedHtml
                            view.loadDataWithBaseURL("https://tzeron.local/", injectedHtml, "text/html", "UTF-8", null)
                        }
                    }
                )
            }
        }

        // Animated Bottom Dev Console Drawer
        AnimatedVisibility(visible = isConsoleOpen) {
            DevConsoleView(
                logs = logs,
                onClearLogs = onClearLogs,
                onClose = { isConsoleOpen = false }
            )
        }
    }
}

@Composable
private fun PreviewActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "preview_action_btn_scale"
    )

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() }
            .testTag(testTag),
        color = TZeronSurfaceCard,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = TZeronTextPrimary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = TZeronTextPrimary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun ViewportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clickable { onClick() }
            .testTag("viewport_${label.lowercase()}"),
        color = if (isSelected) TZeronSurfaceElevated else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isSelected) TZeronTextPrimary else Color.Transparent
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) TZeronTextPrimary else TZeronTextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = if (isSelected) TZeronTextPrimary else TZeronTextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
