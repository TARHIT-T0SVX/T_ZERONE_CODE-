package com.example.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.model.*
import com.example.utils.CodeFormatter
import com.example.utils.ZipUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainNavTab {
    EDIT,
    PREVIEW
}

data class MainUiState(
    val projectName: String = "tzeron-project",
    val files: List<ProjectFile> = emptyList(),
    val openTabs: List<ProjectFile> = emptyList(),
    val activeFileId: String? = null,
    val isReadOnly: Boolean = true, // Read-only by default to prevent unwanted keyboard pops
    val activeNavTab: MainNavTab = MainNavTab.EDIT,
    val previewSubMode: PreviewSubMode = PreviewSubMode.NORMAL,
    val isExplorerOpen: Boolean = false,
    val consoleLogs: List<ConsoleLogItem> = emptyList(),
    val isTunnelActive: Boolean = false,
    val tunnelUrl: String = "https://t-zeron.live/tunnel/tz-7x92kp",
    val syntaxTheme: SyntaxTheme = SyntaxTheme.VS_CODE_DARK,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    // Interactive Visual IDE Staging
    val visualElements: List<DOMElementNode> = emptyList(),
    val selectedElementId: String? = null,
    val hasUnsavedVisualChanges: Boolean = false,
    // Modals visibility
    val showNewProjectModal: Boolean = false,
    val showOpenModal: Boolean = false,
    val showFormatModal: Boolean = false,
    val showDownloadModal: Boolean = false,
    val showTunnelModal: Boolean = false,
    val showSyntaxThemeModal: Boolean = false,
    val statusMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProjectRepository = ProjectRepository(
        AppDatabase.getDatabase(application).projectDao()
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    // Undo / Redo history stacks per fileId
    private val undoStacks = mutableMapOf<String, ArrayDeque<String>>()
    private val redoStacks = mutableMapOf<String, ArrayDeque<String>>()
    private var autoSaveJob: Job? = null

    init {
        // Initial setup: multi-file architecture with index.html, styles.css, and script.js
        initMultiFileWorkspace()
    }

    fun initMultiFileWorkspace(name: String = "tzeron-workspace") {
        val htmlFile = ProjectFile(
            name = "index.html",
            path = "index.html",
            content = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>T•ZERON App</title>
  <link rel="stylesheet" href="styles.css">
</head>
<body>
  <div class="app-container">
    <div class="badge">120 FPS ENGINE</div>
    <h1>T•ZERON CODE</h1>
    <p>Mobile-first development environment with zero-latency live preview.</p>
    <button id="actionBtn" class="primary-btn">Tap to Run</button>
  </div>
  <script src="script.js"></script>
</body>
</html>""",
            isFolder = false
        )

        val cssFile = ProjectFile(
            name = "styles.css",
            path = "styles.css",
            content = """* {
  box-sizing: border-box;
  margin: 0;
  padding: 0;
}
body {
  background-color: #0D0D0F;
  color: #ECECED;
  font-family: system-ui, -apple-system, sans-serif;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 20px;
}
.app-container {
  background: #141317;
  border: 1px solid #26252B;
  border-radius: 16px;
  padding: 28px;
  max-width: 440px;
  width: 100%;
  text-align: center;
  box-shadow: 0 10px 30px rgba(0,0,0,0.5);
}
.badge {
  display: inline-block;
  background: #1E1D22;
  color: #007ACC;
  font-size: 10px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 20px;
  border: 1px solid #007ACC;
  margin-bottom: 14px;
}
h1 {
  font-size: 24px;
  font-weight: 800;
  color: #FFFFFF;
  margin-bottom: 8px;
}
p {
  font-size: 13px;
  color: #8E8D99;
  line-height: 1.5;
  margin-bottom: 20px;
}
.primary-btn {
  background: #007ACC;
  color: #FFFFFF;
  border: none;
  padding: 12px 24px;
  font-size: 13px;
  font-weight: 700;
  border-radius: 10px;
  cursor: pointer;
  width: 100%;
  transition: transform 0.1s ease;
}
.primary-btn:active {
  transform: scale(0.96);
}""",
            isFolder = false
        )

        val jsFile = ProjectFile(
            name = "script.js",
            path = "script.js",
            content = """console.log("T•ZERON Engine initialized successfully.");

const btn = document.getElementById("actionBtn");
if (btn) {
  btn.addEventListener("click", () => {
    console.log("Primary action triggered at " + new Date().toLocaleTimeString());
    btn.textContent = "Running 120 FPS";
  });
}""",
            isFolder = false
        )

        val defaultFiles = listOf(htmlFile, cssFile, jsFile)

        undoStacks.clear()
        redoStacks.clear()
        defaultFiles.forEach { file ->
            undoStacks[file.id] = ArrayDeque(listOf(file.content))
            redoStacks[file.id] = ArrayDeque()
        }

        _uiState.update {
            it.copy(
                projectName = name,
                files = defaultFiles,
                openTabs = defaultFiles,
                activeFileId = htmlFile.id,
                isReadOnly = true,
                canUndo = false,
                canRedo = false,
                visualElements = emptyList(),
                selectedElementId = null,
                hasUnsavedVisualChanges = false,
                statusMessage = "Initialized multi-file workspace"
            )
        }
        syncVisualElementsFromActiveFile()
    }

    fun selectTab(file: ProjectFile) {
        _uiState.update { current ->
            val updatedTabs = if (current.openTabs.any { it.id == file.id }) {
                current.openTabs
            } else {
                current.openTabs + file
            }
            val activeId = file.id
            val uStack = undoStacks[activeId]
            val rStack = redoStacks[activeId]
            current.copy(
                openTabs = updatedTabs,
                activeFileId = activeId,
                canUndo = (uStack?.size ?: 0) > 1,
                canRedo = (rStack?.size ?: 0) > 0
            )
        }
        syncVisualElementsFromActiveFile()
    }

    fun closeTab(file: ProjectFile) {
        _uiState.update { current ->
            val remainingTabs = current.openTabs.filter { it.id != file.id }
            val nextActiveId = if (current.activeFileId == file.id) {
                remainingTabs.lastOrNull()?.id
            } else {
                current.activeFileId
            }
            val uStack = undoStacks[nextActiveId]
            val rStack = redoStacks[nextActiveId]
            current.copy(
                openTabs = remainingTabs,
                activeFileId = nextActiveId,
                canUndo = (uStack?.size ?: 0) > 1,
                canRedo = (rStack?.size ?: 0) > 0
            )
        }
    }

    fun updateActiveFileContent(newContent: String, isUndoRedoAction: Boolean = false) {
        val current = _uiState.value
        val activeId = current.activeFileId ?: return

        if (!isUndoRedoAction) {
            val uStack = undoStacks.getOrPut(activeId) { ArrayDeque() }
            if (uStack.isEmpty() || uStack.last() != newContent) {
                uStack.addLast(newContent)
                if (uStack.size > 50) uStack.removeFirst()
                redoStacks[activeId]?.clear()
            }
        }

        val updatedFiles = current.files.map { file ->
            if (file.id == activeId) {
                file.copy(content = newContent, isModified = true)
            } else file
        }
        val updatedTabs = current.openTabs.map { tab ->
            if (tab.id == activeId) {
                tab.copy(content = newContent, isModified = true)
            } else tab
        }

        val uStack = undoStacks[activeId]
        val rStack = redoStacks[activeId]

        _uiState.update {
            it.copy(
                files = updatedFiles,
                openTabs = updatedTabs,
                canUndo = (uStack?.size ?: 0) > 1,
                canRedo = (rStack?.size ?: 0) > 0
            )
        }

        // Debounced instant auto-save to Room database
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500)
            repository.saveProject(_uiState.value.projectName, _uiState.value.files)
        }
    }

    fun undo() {
        val current = _uiState.value
        val activeId = current.activeFileId ?: return
        val uStack = undoStacks[activeId] ?: return
        val rStack = redoStacks.getOrPut(activeId) { ArrayDeque() }

        if (uStack.size > 1) {
            val currentContent = uStack.removeLast()
            rStack.addLast(currentContent)
            val previousContent = uStack.last()
            updateActiveFileContent(previousContent, isUndoRedoAction = true)
        }
    }

    fun redo() {
        val current = _uiState.value
        val activeId = current.activeFileId ?: return
        val uStack = undoStacks.getOrPut(activeId) { ArrayDeque() }
        val rStack = redoStacks[activeId] ?: return

        if (rStack.isNotEmpty()) {
            val redoContent = rStack.removeLast()
            uStack.addLast(redoContent)
            updateActiveFileContent(redoContent, isUndoRedoAction = true)
        }
    }

    fun toggleReadOnly() {
        _uiState.update { it.copy(isReadOnly = !it.isReadOnly) }
    }

    fun setSyntaxTheme(theme: SyntaxTheme) {
        _uiState.update { it.copy(syntaxTheme = theme) }
    }

    fun setNavTab(tab: MainNavTab) {
        _uiState.update { it.copy(activeNavTab = tab) }
        if (tab == MainNavTab.PREVIEW) {
            syncVisualElementsFromActiveFile()
        }
    }

    fun setPreviewSubMode(mode: PreviewSubMode) {
        _uiState.update { it.copy(previewSubMode = mode) }
    }

    fun toggleExplorer(open: Boolean? = null) {
        _uiState.update { it.copy(isExplorerOpen = open ?: !it.isExplorerOpen) }
    }

    fun addNewFile(fileName: String) {
        val newFile = ProjectFile(
            name = fileName,
            path = fileName,
            content = "",
            isFolder = false
        )
        undoStacks[newFile.id] = ArrayDeque(listOf(""))
        redoStacks[newFile.id] = ArrayDeque()

        _uiState.update { current ->
            val updatedFiles = current.files + newFile
            val updatedTabs = current.openTabs + newFile
            current.copy(
                files = updatedFiles,
                openTabs = updatedTabs,
                activeFileId = newFile.id,
                canUndo = false,
                canRedo = false,
                statusMessage = "Created $fileName"
            )
        }
    }

    fun importFiles(newFiles: List<ProjectFile>) {
        if (newFiles.isEmpty()) return
        newFiles.forEach { file ->
            undoStacks[file.id] = ArrayDeque(listOf(file.content))
            redoStacks[file.id] = ArrayDeque()
        }
        _uiState.update { current ->
            val updated = current.files + newFiles.filter { nf -> current.files.none { it.path == nf.path } }
            val tabs = current.openTabs + newFiles.take(3).filter { nf -> current.openTabs.none { it.path == nf.path } }
            val firstId = newFiles.firstOrNull()?.id ?: current.activeFileId
            current.copy(
                files = updated,
                openTabs = tabs,
                activeFileId = firstId,
                showOpenModal = false,
                statusMessage = "Imported ${newFiles.size} files"
            )
        }
        syncVisualElementsFromActiveFile()
    }

    fun deleteFile(file: ProjectFile) {
        _uiState.update { current ->
            val updatedFiles = current.files.filter { it.id != file.id }
            val updatedTabs = current.openTabs.filter { it.id != file.id }
            val nextActiveId = if (current.activeFileId == file.id) updatedTabs.firstOrNull()?.id else current.activeFileId
            current.copy(
                files = updatedFiles,
                openTabs = updatedTabs,
                activeFileId = nextActiveId,
                statusMessage = "Deleted ${file.name}"
            )
        }
    }

    // Resolves and bundles multi-file project (index.html, styles.css, script.js, svg assets) into standalone preview HTML
    fun getBundledHtml(): String {
        val current = _uiState.value
        val htmlFile = current.files.firstOrNull { it.extension == "html" || it.extension == "htm" }
            ?: current.files.firstOrNull()
            ?: return "<!DOCTYPE html><html><body style='background:#0D0D0F;color:#fff;'>Empty Workspace</body></html>"

        var html = htmlFile.content

        // Inline external CSS links that match project files
        current.files.filter { it.extension == "css" }.forEach { cssFile ->
            val linkRegex = Regex("""<link[^>]*href=["'](?:\./)?${Regex.escape(cssFile.name)}["'][^>]*>""", RegexOption.IGNORE_CASE)
            val styleTag = "<style>\n/* Inlined from ${cssFile.name} */\n${cssFile.content}\n</style>"
            if (linkRegex.containsMatchIn(html)) {
                html = html.replace(linkRegex, styleTag)
            } else if (!html.contains(cssFile.content) && cssFile.name == "styles.css") {
                // If standard styles.css is present but no link tag, append style before </head> or at beginning
                html = if (html.contains("</head>", ignoreCase = true)) {
                    html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$styleTag\n</head>")
                } else {
                    "$styleTag\n$html"
                }
            }
        }

        // Inline external JS scripts that match project files
        current.files.filter { it.extension == "js" || it.extension == "ts" }.forEach { jsFile ->
            val scriptRegex = Regex("""<script[^>]*src=["'](?:\./)?${Regex.escape(jsFile.name)}["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
            val scriptTag = "<script>\n// Inlined from ${jsFile.name}\n${jsFile.content}\n</script>"
            if (scriptRegex.containsMatchIn(html)) {
                html = html.replace(scriptRegex, scriptTag)
            } else if (!html.contains(jsFile.content) && jsFile.name == "script.js") {
                html = if (html.contains("</body>", ignoreCase = true)) {
                    html.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$scriptTag\n</body>")
                } else {
                    "$html\n$scriptTag"
                }
            }
        }

        return html
    }

    // Code Transformations
    fun formatCurrentCode() {
        val current = _uiState.value
        val activeFile = current.files.firstOrNull { it.id == current.activeFileId } ?: return
        val formatted = CodeFormatter.formatCode(activeFile.content, activeFile.extension)
        updateActiveFileContent(formatted)
        _uiState.update { it.copy(statusMessage = "Formatted ${activeFile.name}") }
    }

    fun combineWorkspaceFiles() {
        val current = _uiState.value
        val combinedHtml = CodeFormatter.combineFiles(current.files)
        val combinedFile = ProjectFile(
            name = "bundle.html",
            path = "bundle.html",
            content = combinedHtml,
            isFolder = false
        )
        _uiState.update { curr ->
            val filtered = curr.files.filter { it.name != "bundle.html" } + combinedFile
            val tabs = curr.openTabs.filter { it.name != "bundle.html" } + combinedFile
            curr.copy(
                files = filtered,
                openTabs = tabs,
                activeFileId = combinedFile.id,
                statusMessage = "Combined workspace into unified bundle.html"
            )
        }
    }

    fun splitActiveHtml() {
        val current = _uiState.value
        val activeFile = current.files.firstOrNull { it.id == current.activeFileId } ?: return
        if (activeFile.extension != "html" && activeFile.extension != "htm") return

        val splitFiles = CodeFormatter.splitHtml(activeFile.content)
        _uiState.update { curr ->
            curr.copy(
                files = splitFiles,
                openTabs = splitFiles,
                activeFileId = splitFiles.firstOrNull()?.id,
                statusMessage = "De-embedded HTML into styles.css and script.js"
            )
        }
    }

    fun importZipBytes(zipBytes: ByteArray) {
        val extractedFiles = ZipUtils.extractArchive(zipBytes)
        if (extractedFiles.isNotEmpty()) {
            importFiles(extractedFiles)
            _uiState.update { it.copy(statusMessage = "Unpacked ${extractedFiles.size} files from archive") }
        }
    }

    // Interactive Visual Design Staging
    fun selectVisualElement(id: String?) {
        _uiState.update { it.copy(selectedElementId = id) }
    }

    fun updateVisualElement(updated: DOMElementNode) {
        _uiState.update { current ->
            val list = current.visualElements.map { if (it.id == updated.id) updated else it }
            current.copy(visualElements = list, hasUnsavedVisualChanges = true)
        }
    }

    fun addVisualElement(newElem: DOMElementNode) {
        _uiState.update { current ->
            val list = current.visualElements + newElem
            current.copy(
                visualElements = list,
                selectedElementId = newElem.id,
                hasUnsavedVisualChanges = true
            )
        }
    }

    fun deleteVisualElement(id: String) {
        _uiState.update { current ->
            val list = current.visualElements.filter { it.id != id }
            current.copy(
                visualElements = list,
                selectedElementId = if (current.selectedElementId == id) null else current.selectedElementId,
                hasUnsavedVisualChanges = true
            )
        }
    }

    fun commitVisualChangesToCode() {
        val current = _uiState.value
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"UTF-8\">\n")
        sb.append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n")
        sb.append("  <title>T•ZERON App</title>\n")
        sb.append("  <style>\n")
        sb.append("    body { margin: 0; background: #0D0D0F; color: #ECECED; font-family: system-ui, sans-serif; position: relative; width: 100vw; height: 100vh; overflow: hidden; }\n")
        sb.append("  </style>\n</head>\n<body>\n")

        for (elem in current.visualElements) {
            val styleAttrs = elem.styles.entries.joinToString("; ") { "${it.key}: ${it.value}" }
            val inlineStyle = "position: absolute; left: ${elem.x}px; top: ${elem.y}px; width: ${elem.width}px; height: ${elem.height}px; border-radius: ${elem.borderRadius}px; opacity: ${elem.opacity}; transform: rotate(${elem.rotation}deg); $styleAttrs"
            sb.append("  <${elem.tagName} style=\"$inlineStyle\">${elem.textContent}</${elem.tagName}>\n")
        }

        sb.append("</body>\n</html>")

        val generatedHtml = sb.toString()
        val activeHtml = current.files.firstOrNull { it.extension == "html" || it.extension == "htm" }

        if (activeHtml != null) {
            val activeId = activeHtml.id
            val updatedFiles = current.files.map { if (it.id == activeId) it.copy(content = generatedHtml, isModified = true) else it }
            val updatedTabs = current.openTabs.map { if (it.id == activeId) it.copy(content = generatedHtml, isModified = true) else it }
            _uiState.update { it.copy(files = updatedFiles, openTabs = updatedTabs, hasUnsavedVisualChanges = false, statusMessage = "Saved visual changes to index.html") }
        } else {
            addNewFile("index.html")
            updateActiveFileContent(generatedHtml)
        }
    }

    fun discardVisualChanges() {
        syncVisualElementsFromActiveFile()
        _uiState.update {
            it.copy(
                hasUnsavedVisualChanges = false,
                statusMessage = "Discarded visual changes"
            )
        }
    }

    private fun syncVisualElementsFromActiveFile() {
        val current = _uiState.value
        val htmlFile = current.files.firstOrNull { it.extension == "html" || it.extension == "htm" }
        val content = htmlFile?.content ?: ""

        if (current.visualElements.isEmpty() && content.isNotBlank()) {
            val parsedElements = mutableListOf<DOMElementNode>()
            var yOffset = 40f

            Regex("""<h[1-6][^>]*>(.*?)</h[1-6]>""", RegexOption.IGNORE_CASE).findAll(content).forEach { m ->
                parsedElements.add(
                    DOMElementNode(
                        id = "h_${System.currentTimeMillis()}_${parsedElements.size}",
                        tagName = "h1",
                        textContent = m.groupValues[1].replace(Regex("<.*?>"), ""),
                        x = 40f,
                        y = yOffset,
                        width = 280f,
                        height = 50f,
                        borderRadius = 8f,
                        styles = mapOf("color" to "#FFFFFF", "font-weight" to "bold")
                    )
                )
                yOffset += 60f
            }

            Regex("""<p[^>]*>(.*?)</p>""", RegexOption.IGNORE_CASE).findAll(content).forEach { m ->
                parsedElements.add(
                    DOMElementNode(
                        id = "p_${System.currentTimeMillis()}_${parsedElements.size}",
                        tagName = "p",
                        textContent = m.groupValues[1].replace(Regex("<.*?>"), ""),
                        x = 40f,
                        y = yOffset,
                        width = 280f,
                        height = 60f,
                        borderRadius = 4f,
                        styles = mapOf("color" to "#8E8D99")
                    )
                )
                yOffset += 70f
            }

            Regex("""<button[^>]*>(.*?)</button>""", RegexOption.IGNORE_CASE).findAll(content).forEach { m ->
                parsedElements.add(
                    DOMElementNode(
                        id = "btn_${System.currentTimeMillis()}_${parsedElements.size}",
                        tagName = "button",
                        textContent = m.groupValues[1].replace(Regex("<.*?>"), ""),
                        x = 40f,
                        y = yOffset,
                        width = 160f,
                        height = 44f,
                        borderRadius = 10f,
                        styles = mapOf("background" to "#007ACC", "color" to "#FFFFFF", "font-weight" to "bold")
                    )
                )
                yOffset += 60f
            }

            if (parsedElements.isNotEmpty()) {
                _uiState.update { it.copy(visualElements = parsedElements, hasUnsavedVisualChanges = false) }
            }
        }
    }

    // Console Logging
    fun addConsoleLog(level: LogLevel, message: String) {
        val item = ConsoleLogItem(level = level, message = message)
        _uiState.update { it.copy(consoleLogs = it.consoleLogs + item) }
    }

    fun clearConsoleLogs() {
        _uiState.update { it.copy(consoleLogs = emptyList()) }
    }

    // Tunneling
    fun toggleTunnel() {
        _uiState.update { curr ->
            val nextState = !curr.isTunnelActive
            val message = if (nextState) "Live tunnel activated: ${curr.tunnelUrl}" else "Tunnel disconnected"
            curr.copy(isTunnelActive = nextState, statusMessage = message)
        }
    }

    // Modal Visibility Controls
    fun setModalState(
        newProject: Boolean = false,
        open: Boolean = false,
        format: Boolean = false,
        download: Boolean = false,
        tunnel: Boolean = false,
        syntaxTheme: Boolean = false
    ) {
        _uiState.update {
            it.copy(
                showNewProjectModal = newProject,
                showOpenModal = open,
                showFormatModal = format,
                showDownloadModal = download,
                showTunnelModal = tunnel,
                showSyntaxThemeModal = syntaxTheme
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
