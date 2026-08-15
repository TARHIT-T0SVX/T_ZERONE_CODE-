package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DOMElementNode
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun VisualDesignCanvas(
    elements: List<DOMElementNode>,
    selectedElementId: String?,
    hasUnsavedChanges: Boolean,
    onSelectElement: (String?) -> Unit,
    onUpdateElement: (DOMElementNode) -> Unit,
    onAddElement: (DOMElementNode) -> Unit,
    onDeleteElement: (String) -> Unit,
    onCommitSaveToCode: () -> Unit,
    onDiscardChanges: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLayersPanelOpen by remember { mutableStateOf(false) }
    var activeInspectorTab by remember { mutableStateOf(0) } // 0: Style, 1: Typography, 2: Transform, 3: Layout & Radius
    var isAspectRatioLocked by remember { mutableStateOf(false) }

    val selectedElement = remember(elements, selectedElementId) {
        elements.firstOrNull { it.id == selectedElementId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TZeronBgDark)
            .testTag("visual_design_canvas")
    ) {
        // Top Toolbar: Layers / Add Shapes / Save & Discard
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Layer Tree Toggle Button
                Surface(
                    modifier = Modifier
                        .clickable { isLayersPanelOpen = !isLayersPanelOpen }
                        .testTag("toggle_layer_tree_btn"),
                    color = if (isLayersPanelOpen) TZeronSurfaceElevated else TZeronSurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        0.5.dp,
                        if (isLayersPanelOpen) TZeronAccentBlue else TZeronBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TZeronIcons.Layers,
                            contentDescription = "Layers",
                            tint = if (isLayersPanelOpen) TZeronAccentBlue else TZeronTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LAYERS (${elements.size})",
                            color = if (isLayersPanelOpen) TZeronAccentBlue else TZeronTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Quick Insert Container Box
                Surface(
                    modifier = Modifier
                        .clickable {
                            val newElem = DOMElementNode(
                                id = "elem_${System.currentTimeMillis()}",
                                tagName = "div",
                                textContent = "Card Box",
                                x = 40f + (elements.size * 12f),
                                y = 40f + (elements.size * 12f),
                                width = 160f,
                                height = 80f,
                                borderRadius = 12f,
                                styles = mapOf("background" to "#1E1D22", "border" to "1px solid #35343F", "color" to "#F9FAFB")
                            )
                            onAddElement(newElem)
                        }
                        .testTag("insert_box_btn"),
                    color = TZeronSurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = TZeronIcons.Shapes, contentDescription = "Insert Box", tint = TZeronTextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ BOX", color = TZeronTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }

                // Quick Insert Text Node
                Surface(
                    modifier = Modifier
                        .clickable {
                            val newElem = DOMElementNode(
                                id = "elem_${System.currentTimeMillis()}",
                                tagName = "h2",
                                textContent = "Heading Title",
                                x = 30f,
                                y = 30f,
                                width = 200f,
                                height = 40f,
                                styles = mapOf("color" to "#F9FAFB", "font-size" to "20px", "font-weight" to "bold")
                            )
                            onAddElement(newElem)
                        }
                        .testTag("insert_text_btn"),
                    color = TZeronSurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, TZeronBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = TZeronIcons.Typography, contentDescription = "Insert Text", tint = TZeronTextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ TEXT", color = TZeronTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Sync Actions: Commit Save to Code / Discard
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasUnsavedChanges) {
                    TextButton(
                        onClick = onDiscardChanges,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("discard_visual_changes_btn")
                    ) {
                        Text("DISCARD", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Button(
                        onClick = onCommitSaveToCode,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TZeronAccentBlue),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("commit_save_to_code_btn")
                    ) {
                        Icon(imageVector = TZeronIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SAVE TO CODE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                } else {
                    Text(
                        text = "SYNCHRONIZED",
                        color = TZeronTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
        }

        // Main Stage Area & Optional Layers Side Panel
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Layer Tree Inspector Panel
            if (isLayersPanelOpen) {
                Surface(
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .testTag("photoshop_layer_panel"),
                    color = TZeronSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, TZeronBorder)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TZeronSurfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "DOM LAYERS",
                                color = TZeronTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${elements.size} items",
                                color = TZeronTextMuted,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            items(elements, key = { it.id }) { elem ->
                                val isElemSelected = elem.id == selectedElementId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isElemSelected) TZeronSurfaceElevated else Color.Transparent)
                                        .clickable { onSelectElement(elem.id) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (elem.tagName.startsWith("h") || elem.tagName == "p" || elem.tagName == "span")
                                                TZeronIcons.Typography else TZeronIcons.Shapes,
                                            contentDescription = null,
                                            tint = if (isElemSelected) TZeronAccentBlue else TZeronTextSecondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "<${elem.tagName}> ${elem.textContent.take(12)}",
                                            color = if (isElemSelected) TZeronTextPrimary else TZeronTextSecondary,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }

                                    Row {
                                        IconButton(
                                            onClick = {
                                                onUpdateElement(elem.copy(isVisible = !elem.isVisible))
                                            },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (elem.isVisible) TZeronIcons.Eye else TZeronIcons.Offline,
                                                contentDescription = "Toggle Visibility",
                                                tint = TZeronTextMuted,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { onDeleteElement(elem.id) },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(imageVector = TZeronIcons.Delete, contentDescription = "Delete", tint = TZeronTextMuted, modifier = Modifier.size(11.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Drag/Drop Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(TZeronBgDark)
            ) {
                // Subtle Grid background lines
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 30.dp.toPx()
                    for (x in 0..(size.width / step).toInt()) {
                        drawLine(
                            color = Color(0x0CFFFFFF),
                            start = Offset(x * step, 0f),
                            end = Offset(x * step, size.height),
                            strokeWidth = 0.5f
                        )
                    }
                    for (y in 0..(size.height / step).toInt()) {
                        drawLine(
                            color = Color(0x0CFFFFFF),
                            start = Offset(0f, y * step),
                            end = Offset(size.width, y * step),
                            strokeWidth = 0.5f
                        )
                    }
                }

                // Render Elements on Canvas
                elements.forEach { elem ->
                    if (!elem.isVisible) return@forEach
                    val isSelected = elem.id == selectedElementId

                    val elemBg = parseHexColor(elem.styles["background"] ?: elem.styles["background-color"] ?: "#1E1D22")
                    val elemRadius = elem.borderRadius.dp

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(elem.x.roundToInt(), elem.y.roundToInt()) }
                            .size(elem.width.dp, elem.height.dp)
                            .rotate(elem.rotation)
                            .alpha(elem.opacity)
                            .pointerInput(elem.id) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onSelectElement(elem.id)
                                    val updated = elem.copy(
                                        x = maxOf(0f, elem.x + dragAmount.x),
                                        y = maxOf(0f, elem.y + dragAmount.y)
                                    )
                                    onUpdateElement(updated)
                                }
                            }
                            .clickable { onSelectElement(elem.id) }
                            .clip(RoundedCornerShape(elemRadius))
                            .background(elemBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) TZeronAccentBlue else TZeronBorder,
                                shape = RoundedCornerShape(elemRadius)
                            )
                            .padding(8.dp)
                            .testTag("canvas_elem_${elem.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = elem.textContent.ifEmpty { "<${elem.tagName}>" },
                            color = parseHexColor(elem.styles["color"] ?: "#F9FAFB"),
                            fontSize = (elem.styles["font-size"]?.replace("px", "")?.toIntOrNull() ?: 14).sp,
                            fontWeight = if (elem.styles["font-weight"] == "bold") FontWeight.Bold else FontWeight.Normal,
                            fontFamily = when (elem.fontFamily) {
                                "monospace" -> FontFamily.Monospace
                                "serif" -> FontFamily.Serif
                                else -> FontFamily.SansSerif
                            }
                        )

                        // If Selected, render resize handle on bottom-right corner
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(14.dp)
                                    .background(TZeronAccentBlue, shape = RoundedCornerShape(2.dp))
                                    .border(1.dp, Color.White, shape = RoundedCornerShape(2.dp))
                                    .pointerInput(elem.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val newW = maxOf(60f, elem.width + dragAmount.x / 2)
                                            val newH = if (isAspectRatioLocked) {
                                                newW * (elem.height / elem.width)
                                            } else {
                                                maxOf(30f, elem.height + dragAmount.y / 2)
                                            }
                                            val updated = elem.copy(width = newW, height = newH)
                                            onUpdateElement(updated)
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Consolidated Bottom Property Inspector Sheet
        if (selectedElement != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .testTag("element_property_inspector"),
                color = TZeronSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, TZeronBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    // Header & Tool tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PROPERTIES: <${selectedElement.tagName}>",
                            color = TZeronTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            InspectorTabButton("STYLE", activeInspectorTab == 0) { activeInspectorTab = 0 }
                            InspectorTabButton("TEXT", activeInspectorTab == 1) { activeInspectorTab = 1 }
                            InspectorTabButton("TRANSFORM", activeInspectorTab == 2) { activeInspectorTab = 2 }
                            InspectorTabButton("LAYOUT", activeInspectorTab == 3) { activeInspectorTab = 3 }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (activeInspectorTab) {
                        0 -> {
                            // Style: Background colors, Opacity, Animation Presets
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("COLOR:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    ColorSwatch("#1E1D22") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                    ColorSwatch("#26252B") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                    ColorSwatch("#007ACC") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                    ColorSwatch("#10B981") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                    ColorSwatch("#F9FAFB") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                    ColorSwatch("#EF4444") { color ->
                                        val newStyles = selectedElement.styles.toMutableMap()
                                        newStyles["background"] = color
                                        onUpdateElement(selectedElement.copy(styles = newStyles))
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("OPACITY:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    Slider(
                                        value = selectedElement.opacity,
                                        onValueChange = { onUpdateElement(selectedElement.copy(opacity = it)) },
                                        valueRange = 0.1f..1.0f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                    Text("${(selectedElement.opacity * 100).toInt()}%", color = TZeronTextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        1 -> {
                            // Typography: Text, Font Family, Bold, Size
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = selectedElement.textContent,
                                        onValueChange = { newText ->
                                            onUpdateElement(selectedElement.copy(textContent = newText))
                                        },
                                        label = { Text("Text Content", fontSize = 9.sp) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = TZeronAccentBlue,
                                            unfocusedBorderColor = TZeronBorder,
                                            focusedTextColor = TZeronTextPrimary,
                                            unfocusedTextColor = TZeronTextPrimary
                                        ),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    )

                                    Button(
                                        onClick = {
                                            val isBold = selectedElement.styles["font-weight"] == "bold"
                                            val newStyles = selectedElement.styles.toMutableMap()
                                            newStyles["font-weight"] = if (isBold) "normal" else "bold"
                                            onUpdateElement(selectedElement.copy(styles = newStyles))
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TZeronSurfaceElevated)
                                    ) {
                                        Text("B", fontWeight = FontWeight.Bold, color = TZeronTextPrimary)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("FONT:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    InspectorTabButton("Sans", selectedElement.fontFamily == "system-ui") {
                                        onUpdateElement(selectedElement.copy(fontFamily = "system-ui"))
                                    }
                                    InspectorTabButton("Mono", selectedElement.fontFamily == "monospace") {
                                        onUpdateElement(selectedElement.copy(fontFamily = "monospace"))
                                    }
                                    InspectorTabButton("Serif", selectedElement.fontFamily == "serif") {
                                        onUpdateElement(selectedElement.copy(fontFamily = "serif"))
                                    }
                                }
                            }
                        }
                        2 -> {
                            // Transform: Rotation, Scale, Aspect Ratio Lock
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("ROTATION:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    Slider(
                                        value = selectedElement.rotation,
                                        onValueChange = { onUpdateElement(selectedElement.copy(rotation = it)) },
                                        valueRange = -180f..180f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                    Text("${selectedElement.rotation.toInt()}°", color = TZeronTextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "W: ${selectedElement.width.toInt()}px  H: ${selectedElement.height.toInt()}px  X: ${selectedElement.x.toInt()}  Y: ${selectedElement.y.toInt()}",
                                        color = TZeronTextSecondary,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )

                                    InspectorTabButton(
                                        label = if (isAspectRatioLocked) "🔒 LOCKED" else "🔓 FREE",
                                        isSelected = isAspectRatioLocked
                                    ) { isAspectRatioLocked = !isAspectRatioLocked }
                                }
                            }
                        }
                        3 -> {
                            // Layout & Radius: Rounded Corners, Alignment
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("RADIUS:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    Slider(
                                        value = selectedElement.borderRadius,
                                        onValueChange = { onUpdateElement(selectedElement.copy(borderRadius = it)) },
                                        valueRange = 0f..32f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                    Text("${selectedElement.borderRadius.toInt()}px", color = TZeronTextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        InspectorTabButton("CENTER H", false) {
                                            onUpdateElement(selectedElement.copy(x = 80f))
                                        }
                                        InspectorTabButton("CENTER V", false) {
                                            onUpdateElement(selectedElement.copy(y = 120f))
                                        }
                                    }

                                    Button(
                                        onClick = { onDeleteElement(selectedElement.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TZeronSurfaceCard),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(imageVector = TZeronIcons.Delete, contentDescription = null, tint = TZeronError, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("DELETE", color = TZeronError, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorTabButton(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        color = if (isSelected) TZeronSurfaceElevated else TZeronSurfaceCard,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isSelected) TZeronAccentBlue else TZeronBorderSubtle
        )
    ) {
        Text(
            text = label,
            color = if (isSelected) TZeronAccentBlue else TZeronTextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ColorSwatch(hex: String, onClick: (String) -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(parseHexColor(hex), shape = RoundedCornerShape(6.dp))
            .border(1.dp, TZeronBorder, shape = RoundedCornerShape(6.dp))
            .clickable { onClick(hex) }
    )
}

private fun parseHexColor(hex: String): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> Color(android.graphics.Color.parseColor("#$clean"))
            8 -> Color(android.graphics.Color.parseColor("#$clean"))
            3 -> {
                val r = clean[0].toString().repeat(2)
                val g = clean[1].toString().repeat(2)
                val b = clean[2].toString().repeat(2)
                Color(android.graphics.Color.parseColor("#$r$g$b"))
            }
            else -> Color(0xFF1E1D22)
        }
    } catch (e: Exception) {
        Color(0xFF1E1D22)
    }
}
