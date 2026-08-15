package com.example.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.model.*
import com.example.utils.CodeFormatter
import com.example.utils.ZipUtils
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
    val projectName: String = "t-zeron-project",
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
    val statusMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProjectRepository = ProjectRepository(
        AppDatabase.getDatabase(application).projectDao()
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        // Initial setup: clean slate with empty index.html (no boilerplate code on launch)
        initCleanSlate()
    }

    fun initCleanSlate(name: String = "untitled-workspace") {
        val initialFile = ProjectFile(
            name = "index.html",
            path = "index.html",
            content = "", // Clean slate empty content with placeholder hints
            isFolder = false
        )
        _uiState.update {
            it.copy(
                projectName = name,
                files = listOf(initialFile),
                openTabs = listOf(initialFile),
                activeFileId = initialFile.id,
                isReadOnly = true,
                visualElements = emptyList(),
                selectedElementId = null,
                hasUnsavedVisualChanges = false,
                statusMessage = "Created clean slate workspace"
            )
        }
    }

    fun selectTab(file: ProjectFile) {
        _uiState.update { current ->
            val updatedTabs = if (current.openTabs.any { it.id == file.id }) {
                current.openTabs
            } else {
                current.openTabs + file
            }
            current.copy(
                openTabs = updatedTabs,
                activeFileId = file.id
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
            current.copy(
                openTabs = remainingTabs,
                activeFileId = nextActiveId
            )
        }
    }

    fun updateActiveFileContent(newContent: String) {
        _uiState.update { current ->
            val activeId = current.activeFileId ?: return@update current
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
            current.copy(files = updatedFiles, openTabs = updatedTabs)
        }
    }

    fun toggleReadOnly() {
        _uiState.update { it.copy(isReadOnly = !it.isReadOnly) }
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
        _uiState.update { current ->
            val updatedFiles = current.files + newFile
            val updatedTabs = current.openTabs + newFile
            current.copy(
                files = updatedFiles,
                openTabs = updatedTabs,
                activeFileId = newFile.id,
                statusMessage = "Created $fileName"
            )
        }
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
                statusMessage = "Combined CSS/JS into unified bundle.html"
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
                statusMessage = "De-embedded HTML into separate .css and .js files"
            )
        }
    }

    // Import / Presets
    fun loadSamplePreset(type: String) {
        val files = when (type) {
            "canvas_game" -> listOf(
                ProjectFile(
                    name = "index.html",
                    path = "index.html",
                    content = """<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <title>T•ZERON Interactive Canvas</title>
  <style>
    body { margin: 0; background: #0D0D0F; color: #fff; font-family: sans-serif; display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100vh; }
    h1 { color: #00E5FF; margin-bottom: 8px; }
    p { color: #9CA3AF; margin-bottom: 24px; }
    .card { background: #1E1D22; border: 1px solid #35343F; border-radius: 12px; padding: 24px; text-align: center; }
    button { background: #38BDF8; color: #0D0D0F; border: none; padding: 10px 20px; font-weight: bold; border-radius: 6px; cursor: pointer; }
  </style>
</head>
<body>
  <div class="card">
    <h1>T•ZERON CODE</h1>
    <p>Hardware-accelerated live preview engine.</p>
    <button onclick="alert('Running 120 FPS Sandbox!')">Interact</button>
  </div>
</body>
</html>"""
                )
            )
            else -> listOf(
                ProjectFile(
                    name = "index.html",
                    path = "index.html",
                    content = """<!DOCTYPE html>
<html>
<head>
  <title>Web App</title>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <main class="container">
    <h1 id="hero-title">Mobile-First IDE</h1>
    <p>Hybrid visual manipulator & code editor.</p>
    <button id="cta-btn">Click Me</button>
  </main>
  <script src="script.js"></script>
</body>
</html>"""
                ),
                ProjectFile(
                    name = "style.css",
                    path = "style.css",
                    content = """body {
  background: #0D0D0F;
  color: #F3F4F6;
  font-family: system-ui, sans-serif;
  padding: 20px;
}
.container {
  max-width: 480px;
  margin: 0 auto;
  background: #1E1D22;
  border: 1px solid #35343F;
  border-radius: 16px;
  padding: 24px;
}
h1 {
  color: #38BDF8;
}
button {
  background: #00E5FF;
  border: none;
  padding: 12px 24px;
  border-radius: 8px;
  font-weight: bold;
}"""
                ),
                ProjectFile(
                    name = "script.js",
                    path = "script.js",
                    content = """console.log("T•ZERON project initialized.");
document.getElementById("cta-btn")?.addEventListener("click", () => {
  console.log("Button clicked at " + new Date().toLocaleTimeString());
});"""
                )
            )
        }

        _uiState.update { curr ->
            curr.copy(
                files = files,
                openTabs = files,
                activeFileId = files.firstOrNull()?.id,
                showOpenModal = false,
                statusMessage = "Loaded starter project"
            )
        }
        syncVisualElementsFromActiveFile()
    }

    fun importZipBytes(zipBytes: ByteArray) {
        val extractedFiles = ZipUtils.extractZipArchive(zipBytes)
        if (extractedFiles.isNotEmpty()) {
            _uiState.update { curr ->
                curr.copy(
                    files = extractedFiles,
                    openTabs = extractedFiles.take(4),
                    activeFileId = extractedFiles.firstOrNull()?.id,
                    showOpenModal = false,
                    statusMessage = "Extracted ${extractedFiles.size} files from archive"
                )
            }
            syncVisualElementsFromActiveFile()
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
        sb.append("<!DOCTYPE html>\n<html>\n<head>\n  <meta charset=\"utf-8\">\n")
        sb.append("  <style>\n")
        sb.append("    body { margin: 0; background: #0D0D0F; font-family: sans-serif; position: relative; width: 100vw; height: 100vh; overflow: hidden; }\n")
        sb.append("  </style>\n</head>\n<body>\n")

        for (elem in current.visualElements) {
            val styleAttrs = elem.styles.entries.joinToString("; ") { "${it.key}: ${it.value}" }
            val inlineStyle = "position: absolute; left: ${elem.x}px; top: ${elem.y}px; width: ${elem.width}px; height: ${elem.height}px; transform: rotate(${elem.rotation}deg); $styleAttrs"
            sb.append("  <${elem.tagName} style=\"$inlineStyle\">${elem.textContent}</${elem.tagName}>\n")
        }

        sb.append("</body>\n</html>")

        val generatedHtml = sb.toString()
        val activeHtml = current.files.firstOrNull { it.extension == "html" || it.extension == "htm" }

        if (activeHtml != null) {
            updateActiveFileContent(generatedHtml)
        } else {
            addNewFile("index.html")
            updateActiveFileContent(generatedHtml)
        }

        _uiState.update {
            it.copy(
                hasUnsavedVisualChanges = false,
                statusMessage = "Synchronized visual changes to HTML"
            )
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

        // If visual elements already exist, keep or parse
        if (current.visualElements.isEmpty() && content.isNotBlank()) {
            val parsedElements = mutableListOf<DOMElementNode>()
            var yOffset = 40f

            // Parse heading tags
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
                        styles = mapOf("color" to "#38BDF8", "font-weight" to "bold")
                    )
                )
                yOffset += 60f
            }

            // Parse paragraph tags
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
                        styles = mapOf("color" to "#9CA3AF")
                    )
                )
                yOffset += 70f
            }

            // Parse button tags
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
                        styles = mapOf("background" to "#00E5FF", "color" to "#0D0D0F", "border-radius" to "8px", "font-weight" to "bold")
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
            val message = if (nextState) "Tunnel activated: ${curr.tunnelUrl}" else "Tunnel disconnected"
            curr.copy(isTunnelActive = nextState, statusMessage = message)
        }
    }

    // Room Persistence
    fun saveWorkspaceToDatabase() {
        viewModelScope.launch {
            val current = _uiState.value
            repository.saveProject(current.projectName, current.files)
            _uiState.update { it.copy(statusMessage = "Saved workspace to local offline storage") }
        }
    }

    // Modal Visibility Controls
    fun setModalState(
        newProject: Boolean = false,
        open: Boolean = false,
        format: Boolean = false,
        download: Boolean = false,
        tunnel: Boolean = false
    ) {
        _uiState.update {
            it.copy(
                showNewProjectModal = newProject,
                showOpenModal = open,
                showFormatModal = format,
                showDownloadModal = download,
                showTunnelModal = tunnel
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
