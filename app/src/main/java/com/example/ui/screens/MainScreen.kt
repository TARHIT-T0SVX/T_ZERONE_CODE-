package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PreviewSubMode
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CodeFormatter
import com.example.utils.ZipUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // System Clipboard helper
    val clipboardManager = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }

    // File Import Launchers
    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val bytes = stream.readBytes()
                    val fileName = "imported_${System.currentTimeMillis()}.html"
                    val content = String(bytes, Charsets.UTF_8)
                    viewModel.addNewFile(fileName)
                    viewModel.updateActiveFileContent(content)
                    viewModel.setModalState(open = false)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val zipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val zipBytes = stream.readBytes()
                    viewModel.importZipBytes(zipBytes)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to extract zip", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Status snackbar observer
    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeFile = remember(uiState.files, uiState.activeFileId) {
        uiState.files.firstOrNull { it.id == uiState.activeFileId }
    }

    val bundledHtml = remember(uiState.files) {
        CodeFormatter.combineFiles(uiState.files)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(TZeronBgDark),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    containerColor = TZeronSurfaceElevated,
                    contentColor = TZeronTextPrimary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .border(1.dp, TZeronBorder, shape = RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = data.visuals.message,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = TZeronTextPrimary
                    )
                }
            }
        },
        bottomBar = {
            // Minimalist Bottom Navigation System with Rounded Corners
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("bottom_nav_bar"),
                color = TZeronSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, TZeronBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Edit Mode Tab Button
                    NavBottomTabItem(
                        icon = TZeronIcons.Code,
                        label = "CODE EDITOR",
                        isActive = uiState.activeNavTab == MainNavTab.EDIT,
                        onClick = { viewModel.setNavTab(MainNavTab.EDIT) },
                        testTag = "nav_edit_mode"
                    )

                    // Preview Mode Tab Button
                    NavBottomTabItem(
                        icon = TZeronIcons.Eye,
                        label = "PREVIEW & RUN",
                        isActive = uiState.activeNavTab == MainNavTab.PREVIEW,
                        onClick = { viewModel.setNavTab(MainNavTab.PREVIEW) },
                        testTag = "nav_preview_mode"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(TZeronBgDark)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Section: Clean Branding & Minimalist Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(TZeronSurface)
                        .border(0.5.dp, TZeronBorder)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Minimal Branding & Logo
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { viewModel.toggleExplorer() }
                    ) {
                        Surface(
                            modifier = Modifier.size(30.dp),
                            color = TZeronSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = TZeronIcons.Code,
                                    contentDescription = "T•ZERONE CODE",
                                    tint = TZeronTextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column {
                            Text(
                                text = "T•ZERONE CODE",
                                color = TZeronTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = uiState.projectName,
                                color = TZeronTextMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    // Top Toolbar Action Buttons: New, Open, Format, Explorer (Folder), Download (Top Right Corner)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // New Button
                        HeaderActionButton(
                            icon = TZeronIcons.NewFile,
                            contentDescription = "New Project",
                            testTag = "top_action_new",
                            onClick = { viewModel.setModalState(newProject = true) }
                        )

                        // Open Button
                        HeaderActionButton(
                            icon = TZeronIcons.Open,
                            contentDescription = "Open File or Archive",
                            testTag = "top_action_open",
                            onClick = { viewModel.setModalState(open = true) }
                        )

                        // Format / Transform Button
                        HeaderActionButton(
                            icon = TZeronIcons.Format,
                            contentDescription = "Format & Transform",
                            testTag = "top_action_format",
                            onClick = { viewModel.setModalState(format = true) }
                        )

                        // File Explorer Drawer Toggle (Positioned next to Format)
                        HeaderActionButton(
                            icon = TZeronIcons.FolderOpen,
                            contentDescription = "Toggle Explorer",
                            testTag = "top_action_explorer",
                            isActive = uiState.isExplorerOpen,
                            onClick = { viewModel.toggleExplorer() }
                        )

                        // Download Button (Positioned at far top-right corner)
                        HeaderActionButton(
                            icon = TZeronIcons.Download,
                            contentDescription = "Download & Export",
                            testTag = "top_action_download",
                            onClick = { viewModel.setModalState(download = true) }
                        )
                    }
                }

                // Sub-View Routing: Edit Mode vs Preview Mode
                when (uiState.activeNavTab) {
                    MainNavTab.EDIT -> {
                        // Edit Mode Layout
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Editor Tab Bar
                            EditorTabBar(
                                openFiles = uiState.openTabs,
                                activeFileId = uiState.activeFileId,
                                onSelectTab = { viewModel.selectTab(it) },
                                onCloseTab = { viewModel.closeTab(it) },
                                onAddTab = { viewModel.addNewFile("file_${System.currentTimeMillis()}.html") }
                            )

                            // Main Code Editor Area
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (activeFile != null) {
                                    CodeEditorView(
                                        fileContent = activeFile.content,
                                        fileName = activeFile.name,
                                        extension = activeFile.extension,
                                        isReadOnly = uiState.isReadOnly,
                                        onContentChange = { viewModel.updateActiveFileContent(it) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(TZeronBgDark),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = TZeronIcons.Code,
                                                contentDescription = null,
                                                tint = TZeronTextMuted,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "No file open. Click '+' above to create one.",
                                                color = TZeronTextMuted,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }

                                // Minimalist Thumb-Zone Floating Ergonomic Controls
                                ThumbZoneBar(
                                    isReadOnly = uiState.isReadOnly,
                                    onToggleReadOnly = { viewModel.toggleReadOnly() },
                                    onOneTapPaste = {
                                        val clip = clipboardManager.primaryClip
                                        if (clip != null && clip.itemCount > 0) {
                                            val pastedText = clip.getItemAt(0).text?.toString() ?: ""
                                            val currentContent = activeFile?.content ?: ""
                                            viewModel.updateActiveFileContent(currentContent + "\n" + pastedText)
                                            Toast.makeText(context, "Pasted into editor", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onQuickSave = { viewModel.saveWorkspaceToDatabase() },
                                    onQuickFormat = { viewModel.formatCurrentCode() },
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                )
                            }
                        }
                    }

                    MainNavTab.PREVIEW -> {
                        // Preview Mode Layout with Minimal Switcher (Normal vs Interactive Visual Studio)
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top Switcher Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .background(TZeronSurface)
                                    .border(0.5.dp, TZeronBorder)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(TZeronBgDark, shape = RoundedCornerShape(16.dp))
                                        .border(0.5.dp, TZeronBorderSubtle, shape = RoundedCornerShape(16.dp))
                                        .padding(2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PreviewEngineTabButton(
                                        title = "WEBVIEW PREVIEW",
                                        icon = TZeronIcons.Eye,
                                        isSelected = uiState.previewSubMode == PreviewSubMode.NORMAL,
                                        onClick = { viewModel.setPreviewSubMode(PreviewSubMode.NORMAL) }
                                    )

                                    PreviewEngineTabButton(
                                        title = "VISUAL CANVAS",
                                        icon = TZeronIcons.Design,
                                        isSelected = uiState.previewSubMode == PreviewSubMode.INTERACTIVE_EDITOR,
                                        onClick = { viewModel.setPreviewSubMode(PreviewSubMode.INTERACTIVE_EDITOR) }
                                    )
                                }
                            }

                            // Sub-View Selection
                            when (uiState.previewSubMode) {
                                PreviewSubMode.NORMAL -> {
                                    NormalPreviewView(
                                        bundledHtml = bundledHtml,
                                        logs = uiState.consoleLogs,
                                        isTunnelActive = uiState.isTunnelActive,
                                        onAddLog = { lvl, msg -> viewModel.addConsoleLog(lvl, msg) },
                                        onClearLogs = { viewModel.clearConsoleLogs() },
                                        onOpenTunnelModal = { viewModel.setModalState(tunnel = true) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                PreviewSubMode.INTERACTIVE_EDITOR -> {
                                    VisualDesignCanvas(
                                        elements = uiState.visualElements,
                                        selectedElementId = uiState.selectedElementId,
                                        hasUnsavedChanges = uiState.hasUnsavedVisualChanges,
                                        onSelectElement = { viewModel.selectVisualElement(it) },
                                        onUpdateElement = { viewModel.updateVisualElement(it) },
                                        onAddElement = { viewModel.addVisualElement(it) },
                                        onDeleteElement = { viewModel.deleteVisualElement(it) },
                                        onCommitSaveToCode = { viewModel.commitVisualChangesToCode() },
                                        onDiscardChanges = { viewModel.discardVisualChanges() },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // VS Code-style File Explorer Side Panel Overlay
            AnimatedVisibility(
                visible = uiState.isExplorerOpen,
                enter = slideInHorizontally { -it } + fadeIn(),
                exit = slideOutHorizontally { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                FileExplorerDrawer(
                    projectName = uiState.projectName,
                    files = uiState.files,
                    activeFileId = uiState.activeFileId,
                    onSelectFile = {
                        viewModel.selectTab(it)
                        viewModel.toggleExplorer(false)
                    },
                    onAddFile = { viewModel.addNewFile(it) },
                    onDeleteFile = { viewModel.deleteFile(it) },
                    onCloseDrawer = { viewModel.toggleExplorer(false) }
                )
            }
        }

        // Dialogs & Modals
        if (uiState.showNewProjectModal) {
            NewProjectDialog(
                onDismiss = { viewModel.setModalState(newProject = false) },
                onCreateEmpty = {
                    viewModel.initCleanSlate(it)
                    viewModel.setModalState(newProject = false)
                }
            )
        }

        if (uiState.showOpenModal) {
            OpenProjectModal(
                onDismiss = { viewModel.setModalState(open = false) },
                onImportFile = { fileImportLauncher.launch("*/*") },
                onImportFolder = { fileImportLauncher.launch("*/*") },
                onImportArchive = { zipImportLauncher.launch("application/zip") },
                onLoadSample = { viewModel.loadSamplePreset(it) }
            )
        }

        if (uiState.showFormatModal) {
            FormatTransformModal(
                onDismiss = { viewModel.setModalState(format = false) },
                onFormat = { viewModel.formatCurrentCode() },
                onCombine = { viewModel.combineWorkspaceFiles() },
                onSplit = { viewModel.splitActiveHtml() }
            )
        }

        if (uiState.showDownloadModal) {
            DownloadExportModal(
                activeFileName = activeFile?.name ?: "index.html",
                onDismiss = { viewModel.setModalState(download = false) },
                onDownloadCurrentFile = {
                    val content = activeFile?.content ?: ""
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Exported Code", content))
                    Toast.makeText(context, "Exported ${activeFile?.name} to Clipboard", Toast.LENGTH_SHORT).show()
                },
                onDownloadCombinedHtml = {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Combined HTML Build", bundledHtml))
                    Toast.makeText(context, "Exported Single-File HTML to Clipboard", Toast.LENGTH_SHORT).show()
                },
                onDownloadZipArchive = {
                    val zipBytes = ZipUtils.createZipArchive(uiState.files)
                    Toast.makeText(context, "Packaged ${zipBytes.size} bytes into .ZIP archive", Toast.LENGTH_SHORT).show()
                }
            )
        }

        if (uiState.showTunnelModal) {
            PublicTunnelModal(
                tunnelUrl = uiState.tunnelUrl,
                isActive = uiState.isTunnelActive,
                onToggleTunnel = { viewModel.toggleTunnel() },
                onCopyUrl = {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Tunnel URL", uiState.tunnelUrl))
                    Toast.makeText(context, "Copied Tunnel URL to clipboard", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { viewModel.setModalState(tunnel = false) }
            )
        }
    }
}

@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "header_btn_scale"
    )

    Surface(
        modifier = Modifier
            .size(34.dp)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() }
            .testTag(testTag),
        color = if (isActive) TZeronTextPrimary else TZeronSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorderSubtle)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) TZeronBgDark else TZeronTextPrimary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun NavBottomTabItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_tab_scale"
    )

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() }
            .testTag(testTag),
        color = if (isActive) TZeronSurfaceElevated else Color.Transparent,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isActive) TZeronBorder else Color.Transparent
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) TZeronTextPrimary else TZeronTextMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = if (isActive) TZeronTextPrimary else TZeronTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun PreviewEngineTabButton(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "preview_tab_scale"
    )

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        color = if (isSelected) TZeronSurfaceElevated else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isSelected) TZeronBorder else Color.Transparent
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isSelected) TZeronTextPrimary else TZeronTextMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                color = if (isSelected) TZeronTextPrimary else TZeronTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
