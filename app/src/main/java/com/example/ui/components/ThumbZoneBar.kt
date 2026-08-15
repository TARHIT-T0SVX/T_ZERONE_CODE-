package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

@Composable
fun ThumbZoneBar(
    isReadOnly: Boolean,
    onToggleReadOnly: () -> Unit,
    onOneTapPaste: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickFormat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .padding(end = 18.dp, bottom = 56.dp)
            .testTag("thumb_zone_bar"),
        color = TZeronSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, TZeronBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Edit Toggle Button
            AnimatedThumbButton(
                icon = TZeronIcons.Edit,
                contentDescription = "Edit Mode Toggle",
                isActive = !isReadOnly,
                activeColor = TZeronSurfaceElevated,
                inactiveColor = TZeronSurfaceCard,
                activeTint = TZeronTextPrimary,
                inactiveTint = TZeronTextMuted,
                borderColor = if (!isReadOnly) TZeronTextPrimary else TZeronBorderSubtle,
                testTag = "edit_button",
                onClick = onToggleReadOnly
            )

            // One-Tap Paste Button
            AnimatedThumbButton(
                icon = TZeronIcons.Paste,
                contentDescription = "One-Tap Paste from Clipboard",
                isActive = true,
                activeColor = TZeronSurfaceElevated,
                inactiveColor = TZeronSurfaceCard,
                activeTint = TZeronTextPrimary,
                inactiveTint = TZeronTextPrimary,
                borderColor = TZeronBorder,
                testTag = "one_tap_paste_button",
                onClick = onOneTapPaste
            )

            // Quick Save Button
            AnimatedThumbButton(
                icon = TZeronIcons.Save,
                contentDescription = "Save Workspace to Database",
                isActive = false,
                activeColor = TZeronSurfaceElevated,
                inactiveColor = TZeronSurfaceCard,
                activeTint = TZeronTextPrimary,
                inactiveTint = TZeronTextSecondary,
                borderColor = TZeronBorderSubtle,
                testTag = "quick_save_button",
                onClick = onQuickSave
            )
        }
    }
}

@Composable
private fun AnimatedThumbButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    activeTint: Color,
    inactiveTint: Color,
    borderColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumb_button_scale"
    )

    Surface(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null // Disables ugly flat gray highlight overlay
            ) { onClick() }
            .testTag(testTag),
        color = if (isActive) activeColor else inactiveColor,
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) activeTint else inactiveTint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

