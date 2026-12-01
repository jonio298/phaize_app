package com.phaize.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class NavItem(val label: String, val icon: ImageVector, val badge: Int = 0)

@Composable
fun GlassNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    if (items.isEmpty()) return
    var barWidth by remember { mutableIntStateOf(0) }
    var previewIndex by remember { mutableIntStateOf(selected) }
    var titleVisible by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var hideTitleJob by remember { mutableStateOf<Job?>(null) }

    fun reveal(index: Int, keepVisible: Boolean = false) {
        if (items.isEmpty()) return
        val safeIndex = index.coerceIn(items.indices)
        previewIndex = safeIndex
        onSelect(safeIndex)
        titleVisible = true
        hideTitleJob?.cancel()
        if (!keepVisible) hideTitleJob = scope.launch {
            delay(1400)
            if (!dragging) titleVisible = false
        }
    }

    val shownIndex = if (dragging) previewIndex else selected.coerceIn(items.indices)
    Column(Modifier.fillMaxWidth().background(Pal.panel)) {
        if (dragging) {
            Box(
                Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items.getOrNull(shownIndex)?.label.orEmpty(),
                    color = Pal.text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Pal.panelHi)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
        HorizontalDivider(color = Pal.border)
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .height(54.dp)
                .onSizeChanged { barWidth = it.width }
                .pointerInput(items.size, barWidth) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            hideTitleJob?.cancel()
                            if (barWidth > 0) reveal((offset.x / (barWidth.toFloat() / items.size)).toInt(), keepVisible = true)
                        },
                        onDragEnd = {
                            dragging = false
                            reveal(previewIndex)
                        },
                        onDragCancel = {
                            dragging = false
                            reveal(previewIndex)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (barWidth > 0) reveal((change.position.x / (barWidth.toFloat() / items.size)).toInt(), keepVisible = true)
                        }
                    )
                }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEachIndexed { index, item ->
                val chosen = index == selected
                val foreground = if (chosen) Pal.accent else Pal.muted
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (chosen) Pal.accent.copy(alpha = .08f) else Pal.panel)
                        .selectable(selected = chosen, role = Role.Tab, onClick = { reveal(index) })
                        .semantics {
                            if (item.badge > 0) {
                                stateDescription = if (item.badge == 1) "1 pending approval" else "${item.badge} pending approvals"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (chosen) Box(Modifier.align(Alignment.TopCenter).width(26.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Pal.accent))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(item.icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
                        Text(item.label, color = foreground, style = MaterialTheme.typography.labelSmall, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                    if (item.badge > 0) {
                        Text(
                            text = if (item.badge > 9) "9+" else item.badge.toString(),
                            color = Pal.bg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 7.dp)
                                .background(Pal.red, RoundedCornerShape(10.dp))
                                .padding(horizontal = 3.dp)
                                .clearAndSetSemantics {}
                        )
                    }
                }
            }
        }
    }
}
