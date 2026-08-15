package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    var activeToolTab by remember { mutableStateOf(0) } // 0: Style, 1: Text, 2: Dimensions

    val selectedElement = remember(elements, selectedElementId) {
        elements.firstOrNull { it.id == selectedElementId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TZeronBgDark)
            .testTag("visual_design_canvas")
    ) {
        // Top Toolbar: Commit / Discard / Layers Toggle / Insert Shapes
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
                        if (isLayersPanelOpen) TZeronTextPrimary else TZeronBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = TZeronIcons.Layers,
                            contentDescription = "Layers",
                            tint = if (isLayersPanelOpen) TZeronTextPrimary else TZeronTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LAYERS",
                            color = if (isLayersPanelOpen) TZeronTextPrimary else TZeronTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Quick Insert Box Button
                Surface(
                    modifier = Modifier
                        .clickable {
                            val newElem = DOMElementNode(
                                id = "elem_${System.currentTimeMillis()}",
                                tagName = "div",
                                textContent = "Container Box",
                                x = 40f + (elements.size * 15f),
                                y = 40f + (elements.size * 15f),
                                width = 160f,
                                height = 80f,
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

                // Quick Insert Text Button
                Surface(
                    modifier = Modifier
                        .clickable {
                            val newElem = DOMElementNode(
                                id = "elem_${System.currentTimeMillis()}",
                                tagName = "h2",
                                textContent = "Heading Title",
                                x = 40f,
                                y = 20f,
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

            // Sync Actions: Commit & Discard
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasUnsavedChanges) {
                    TextButton(
                        onClick = onDiscardChanges,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("discard_visual_changes_btn")
                    ) {
                        Text("DISCARD", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    Button(
                        onClick = onCommitSaveToCode,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TZeronSurfaceElevated),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("commit_save_to_code_btn")
                    ) {
                        Icon(imageVector = TZeronIcons.Check, contentDescription = null, tint = TZeronTextPrimary, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SAVE TO CODE", color = TZeronTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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

        // Main Stage Area with optional Layer panel overlay
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Layer Tree Inspector Side Panel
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
                                            imageVector = if (elem.tagName == "h1" || elem.tagName == "h2" || elem.tagName == "p" || elem.tagName == "span")
                                                TZeronIcons.Typography else TZeronIcons.Shapes,
                                            contentDescription = null,
                                            tint = if (isElemSelected) TZeronTextPrimary else TZeronTextSecondary,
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

            // Interactive Canvas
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
                    val isSelected = elem.id == selectedElementId

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(elem.x.roundToInt(), elem.y.roundToInt()) }
                            .size(elem.width.dp, elem.height.dp)
                            .rotate(elem.rotation)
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
                            .background(
                                color = parseHexColor(elem.styles["background"] ?: elem.styles["background-color"] ?: "#1E1D22"),
                                shape = MaterialTheme.shapes.small
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) TZeronTextPrimary else TZeronBorder,
                                shape = MaterialTheme.shapes.small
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
                            fontFamily = FontFamily.SansSerif
                        )

                        // If Selected, render resize handles
                        if (isSelected) {
                            // Resize Handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(14.dp)
                                    .background(TZeronTextPrimary, shape = MaterialTheme.shapes.extraSmall)
                                    .border(1.dp, TZeronBgDark, shape = MaterialTheme.shapes.extraSmall)
                                    .pointerInput(elem.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val updated = elem.copy(
                                                width = maxOf(60f, elem.width + dragAmount.x / 2),
                                                height = maxOf(30f, elem.height + dragAmount.y / 2)
                                            )
                                            onUpdateElement(updated)
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Bottom Property Inspector Sheet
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
                            InspectorTabButton("STYLE", activeToolTab == 0) { activeToolTab = 0 }
                            InspectorTabButton("TEXT", activeToolTab == 1) { activeToolTab = 1 }
                            InspectorTabButton("DIMENSIONS", activeToolTab == 2) { activeToolTab = 2 }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (activeToolTab) {
                        0 -> {
                            // Minimalist Palette Swatches
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("BG COLOR:", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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
                                ColorSwatch("#0D0D0F") { color ->
                                    val newStyles = selectedElement.styles.toMutableMap()
                                    newStyles["background"] = color
                                    onUpdateElement(selectedElement.copy(styles = newStyles))
                                }
                                ColorSwatch("#F9FAFB") { color ->
                                    val newStyles = selectedElement.styles.toMutableMap()
                                    newStyles["background"] = color
                                    onUpdateElement(selectedElement.copy(styles = newStyles))
                                }
                                ColorSwatch("#4B5563") { color ->
                                    val newStyles = selectedElement.styles.toMutableMap()
                                    newStyles["background"] = color
                                    onUpdateElement(selectedElement.copy(styles = newStyles))
                                }
                            }
                        }
                        1 -> {
                            // Text & Typography Controls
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
                                    label = { Text("Text Content", fontSize = 10.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TZeronTextPrimary,
                                        unfocusedBorderColor = TZeronBorder,
                                        focusedTextColor = TZeronTextPrimary,
                                        unfocusedTextColor = TZeronTextPrimary
                                    ),
                                    modifier = Modifier.weight(1f).height(50.dp)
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
                        }
                        2 -> {
                            // Dimensions & Positioning
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "W: ${selectedElement.width.toInt()}px  H: ${selectedElement.height.toInt()}px  X: ${selectedElement.x.toInt()}  Y: ${selectedElement.y.toInt()}",
                                    color = TZeronTextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )

                                Button(
                                    onClick = { onDeleteElement(selectedElement.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = TZeronSurfaceCard),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(imageVector = TZeronIcons.Delete, contentDescription = null, tint = TZeronTextMuted, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("DELETE", color = TZeronTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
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
        shape = MaterialTheme.shapes.extraSmall,
        border = androidx.compose.foundation.BorderStroke(
            0.5.dp,
            if (isSelected) TZeronTextPrimary else TZeronBorderSubtle
        )
    ) {
        Text(
            text = label,
            color = if (isSelected) TZeronTextPrimary else TZeronTextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ColorSwatch(hex: String, onClick: (String) -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(parseHexColor(hex), shape = MaterialTheme.shapes.extraSmall)
            .border(1.dp, TZeronBorder, shape = MaterialTheme.shapes.extraSmall)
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
