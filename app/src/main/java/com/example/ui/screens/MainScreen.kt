package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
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
import com.example.data.model.ProjectFile
import com.example.ui.components.*
import com.example.ui.theme.*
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

    // File Import Launcher
    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                var fileName = "imported_file.txt"
                context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex) ?: fileName
                    }
                }

                context.contentResolver.openInputStream(it)?.use { stream ->
                    val bytes = stream.readBytes()
                    val content = String(bytes, Charsets.UTF_8)
                    viewModel.addNewFile(fileName)
                    viewModel.updateActiveFileContent(content)
                    viewModel.setModalState(open = false)
                    Toast.makeText(context, "Loaded $fileName", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Archive / Multiple Files Import Launcher
    val archiveImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val zipBytes = stream.readBytes()
                    viewModel.importZipBytes(zipBytes)
                    viewModel.setModalState(open = false)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to extract archive", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Folder (Multiple Files) Import Launcher
    val multipleFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val importedList = mutableListOf<ProjectFile>()
            uris.forEach { u ->
                try {
                    var fileName = "file_${System.currentTimeMillis()}"
                    context.contentResolver.query(u, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1 && cursor.moveToFirst()) {
                            fileName = cursor.getString(nameIndex) ?: fileName
                        }
                    }
                    context.contentResolver.openInputStream(u)?.use { stream ->
                        val bytes = stream.readBytes()
                        val text = String(bytes, Charsets.UTF_8)
                        importedList.add(
                            ProjectFile(name = fileName, path = fileName, content = text, isFolder = false)
                        )
                    }
                } catch (_: Exception) {}
            }
            if (importedList.isNotEmpty()) {
                viewModel.importFiles(importedList)
                viewModel.setModalState(open = false)
                Toast.makeText(context, "Imported ${importedList.size} files", Toast.LENGTH_SHORT).show()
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
        viewModel.getBundledHtml()
    }

    // External Browser Launcher Helper
    val openExternalBrowser = {
        try {
            val html = viewModel.getBundledHtml()
            val file = java.io.File(context.cacheDir, "tzeron_live_preview.html")
            file.writeText(html)
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Live preview active in browser", Toast.LENGTH_SHORT).show()
        }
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
                    NavBottomTabItem(
                        icon = TZeronIcons.Code,
                        label = "CODE EDITOR",
                        isActive = uiState.activeNavTab == MainNavTab.EDIT,
                        onClick = { viewModel.setNavTab(MainNavTab.EDIT) },
                        testTag = "nav_edit_mode"
                    )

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
                // Top Header Section: Left Branding & Right-aligned Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(TZeronSurface)
                        .border(0.5.dp, TZeronBorder)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Section: Branding Logo & Workspace Name
                    Row(
                        modifier = Modifier.clickable { viewModel.toggleExplorer() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            color = TZeronSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = TZeronIcons.Code,
                                    contentDescription = "T•ZERONE CODE",
                                    tint = TZeronAccentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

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

                    // Right-aligned Action Bar: New, Open/Import, Format & Transform, Explorer (Folder), Download (Far Top-Right)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeaderActionButton(
                            icon = TZeronIcons.NewFile,
                            contentDescription = "New Workspace",
                            testTag = "top_action_new",
                            onClick = { viewModel.setModalState(newProject = true) }
                        )

                        HeaderActionButton(
                            icon = TZeronIcons.Open,
                            contentDescription = "Import Workspace",
                            testTag = "top_action_open",
                            onClick = { viewModel.setModalState(open = true) }
                        )

                        HeaderActionButton(
                            icon = TZeronIcons.Format,
                            contentDescription = "Format & Transform",
                            testTag = "top_action_format",
                            onClick = { viewModel.setModalState(format = true) }
                        )

                        HeaderActionButton(
                            icon = TZeronIcons.FolderOpen,
                            contentDescription = "Toggle Explorer",
                            testTag = "top_action_explorer",
                            isActive = uiState.isExplorerOpen,
                            onClick = { viewModel.toggleExplorer() }
                        )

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
                        Column(modifier = Modifier.fillMaxSize()) {
                            EditorTabBar(
                                openFiles = uiState.openTabs,
                                activeFileId = uiState.activeFileId,
                                onSelectTab = { viewModel.selectTab(it) },
                                onCloseTab = { viewModel.closeTab(it) },
                                onAddTab = { viewModel.addNewFile("new_file_${System.currentTimeMillis()}.html") }
                            )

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
                                                text = "No file open. Tap '+' to create a file.",
                                                color = TZeronTextMuted,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }

                                // Ergonomic Elevated Thumb-Zone Bar (Undo/Redo on Left, Cut/Copy/Paste/Edit on Right)
                                ThumbZoneBar(
                                    canUndo = uiState.canUndo,
                                    canRedo = uiState.canRedo,
                                    onUndo = { viewModel.undo() },
                                    onRedo = { viewModel.redo() },
                                    isReadOnly = uiState.isReadOnly,
                                    onToggleReadOnly = { viewModel.toggleReadOnly() },
                                    onCutCode = {
                                        if (activeFile != null && !uiState.isReadOnly) {
                                            clipboardManager.setPrimaryClip(ClipData.newPlainText(activeFile.name, activeFile.content))
                                            viewModel.updateActiveFileContent("")
                                            Toast.makeText(context, "Cut ${activeFile.name} to clipboard", Toast.LENGTH_SHORT).show()
                                        } else if (uiState.isReadOnly) {
                                            Toast.makeText(context, "Cannot cut in read-only mode", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onCopyCode = {
                                        val content = activeFile?.content ?: ""
                                        clipboardManager.setPrimaryClip(ClipData.newPlainText("T•ZERON Code", content))
                                        Toast.makeText(context, "Copied ${activeFile?.name ?: "code"} to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    onOneTapPaste = {
                                        if (!uiState.isReadOnly) {
                                            val clip = clipboardManager.primaryClip
                                            if (clip != null && clip.itemCount > 0) {
                                                val pastedText = clip.getItemAt(0).text?.toString() ?: ""
                                                val currentContent = activeFile?.content ?: ""
                                                val updated = if (currentContent.isEmpty()) pastedText else "$currentContent\n$pastedText"
                                                viewModel.updateActiveFileContent(updated)
                                                Toast.makeText(context, "Pasted code from clipboard", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            Toast.makeText(context, "Cannot paste in read-only mode", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }

                    MainNavTab.PREVIEW -> {
                        Column(modifier = Modifier.fillMaxSize()) {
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

                            when (uiState.previewSubMode) {
                                PreviewSubMode.NORMAL -> {
                                    NormalPreviewView(
                                        bundledHtml = bundledHtml,
                                        logs = uiState.consoleLogs,
                                        isTunnelActive = uiState.isTunnelActive,
                                        onAddLog = { lvl, msg -> viewModel.addConsoleLog(lvl, msg) },
                                        onClearLogs = { viewModel.clearConsoleLogs() },
                                        onOpenTunnelModal = { viewModel.setModalState(tunnel = true) },
                                        onOpenExternalBrowser = openExternalBrowser,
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
                    viewModel.initMultiFileWorkspace(it)
                    viewModel.setModalState(newProject = false)
                }
            )
        }

        if (uiState.showOpenModal) {
            OpenProjectModal(
                onDismiss = { viewModel.setModalState(open = false) },
                onImportFile = { fileImportLauncher.launch("*/*") },
                onImportFolder = { multipleFilesLauncher.launch("*/*") },
                onImportArchive = { archiveImportLauncher.launch("*/*") }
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
                files = uiState.files,
                onDismiss = { viewModel.setModalState(download = false) },
                onDownloadSpecificFile = { file ->
                    clipboardManager.setPrimaryClip(ClipData.newPlainText(file.name, file.content))
                    Toast.makeText(context, "Exported ${file.name} to clipboard", Toast.LENGTH_SHORT).show()
                },
                onDownloadCombinedHtml = {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Standalone HTML Bundle", bundledHtml))
                    Toast.makeText(context, "Exported standalone HTML bundle to clipboard", Toast.LENGTH_SHORT).show()
                },
                onDownloadZipArchive = {
                    val zipBytes = ZipUtils.createZipArchive(uiState.files)
                    Toast.makeText(context, "Generated .ZIP package (${zipBytes.size} bytes)", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, "Copied Live Tunnel URL", Toast.LENGTH_SHORT).show()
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
    isEnabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && isEnabled) 0.85f else 1.0f,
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
                indication = null,
                enabled = isEnabled
            ) { onClick() }
            .testTag(testTag),
        color = if (isActive) TZeronAccentBlue else if (isEnabled) TZeronSurfaceElevated else TZeronSurfaceCard,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isActive) TZeronAccentBlue else TZeronBorderSubtle
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) Color.White else if (isEnabled) TZeronTextPrimary else TZeronTextMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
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
                tint = if (isActive) TZeronAccentBlue else TZeronTextMuted,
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
                tint = if (isSelected) TZeronAccentBlue else TZeronTextMuted,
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
