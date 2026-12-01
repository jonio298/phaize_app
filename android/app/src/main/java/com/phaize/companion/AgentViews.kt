package com.phaize.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One agent as the phone shows it: who it is, whether it works, what it is on, and what is left of its plan. */
data class AgentView(
    val id: String, val name: String, val provider: String, val status: String, val working: Boolean, val paused: Boolean,
    val step: String?, val remaining: Int?, val task: WorkTask?, val cpu: Int?, val memoryMb: Int?, val chatIndex: Int?, val inRoom: Boolean
)

/**
 * The room's agents (with their live step and plan allowance) and, when there is no room, the monitored sessions. A room member's id never
 * borrows another session's CPU or memory by name.
 */
fun agentViews(s: Snapshot): List<AgentView> {
    if (s.liveAgents.isNotEmpty()) return s.liveAgents.mapIndexed { i, a ->
        val task = s.tasks.firstOrNull { it.sessionId == a.id && it.state in activePhoneStates }
            ?: s.tasks.firstOrNull { it.agentId.equals(a.name, true) && it.state in activePhoneStates }
            ?: s.tasks.firstOrNull { it.sessionId == a.id && it.state == "reviewing" }
        AgentView(a.id, a.name, providerOf(a.provider, a.name), a.status, a.working, a.status.equals("paused", true) || task?.state == "paused",
            a.step, a.remainingPercent, task, null, null, i, true)
    }
    return s.agents.map { a ->
        AgentView(a.id, a.name, providerOf("", a.name), a.status, a.status.lowercase() in setOf("working", "active", "running"), a.status.equals("paused", true),
            a.task, null, s.tasks.firstOrNull { it.agentId == a.id && it.state in activePhoneStates }, if (a.metricsAvailable) a.cpu else null,
            if (a.metricsAvailable) a.memoryMb else null, null, false)
    }
}

@Composable
private fun SmallAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, tint: Color = Pal.accent, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val color = if (enabled) tint else Pal.muted.copy(alpha = .5f)
    Row(
        modifier.clip(shape).border(1.dp, color.copy(alpha = .45f), shape).background(color.copy(alpha = .07f))
            .then(if (enabled) Modifier.pressable(onClick) else Modifier).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * The agent panel, after the desktop's room card: status dot, provider badge, name and state; the plan-allowance meter; what it is
 * working on right now; and Pause / Chat. Tapping the current task opens it.
 */
@Composable
fun AgentPanel(
    a: AgentView, controls: Boolean, modifier: Modifier = Modifier, showMetrics: Boolean = false,
    onPause: (AgentView, String) -> Unit, onChat: (AgentView) -> Unit, onOpenTask: (String) -> Unit
) {
    val headline = when {
        a.working && a.status.equals("needs you", true) -> "Needs you"
        a.working -> "Working"
        a.paused -> "Paused"
        a.inRoom -> "Ready in room"
        else -> a.status.replaceFirstChar { it.uppercase() }.ifBlank { "Idle" }
    }
    val headTint = when { a.status.equals("needs you", true) -> Pal.amber; a.working -> Pal.green; a.paused -> Pal.amber; else -> Pal.accent }
    LiveCard(a.working, Pal.green, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(if (a.working) Pal.green else if (a.paused) Pal.amber else Pal.muted))
            ProviderBadge(a.provider, a.name, 42.dp)
            Column(Modifier.weight(1f)) {
                Text(a.name.uppercase(), color = Pal.text, fontWeight = FontWeight.Black, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(headline, color = headTint, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (a.working) Spinner(20.dp, Pal.green)
        }
        UsageMeter(a.remaining, a.working, a.paused)
        // What it is on right now: the task, then the exact live step with dots while it moves.
        val shape = RoundedCornerShape(12.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Pal.bg.copy(alpha = .55f)).border(1.dp, Pal.border.copy(alpha = .6f), shape)
                .then(if (a.task != null) Modifier.pressable { onOpenTask(a.task.id) } else Modifier).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Current task", color = Pal.muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                if (a.task != null) Icon(Icons.Outlined.ChevronRight, "Open task", tint = Pal.muted, modifier = Modifier.size(18.dp))
            }
            Text(a.task?.title ?: if (a.working) "Shared room work" else "No task in hand", color = if (a.task != null || a.working) Pal.text else Pal.muted,
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val step = a.step ?: a.task?.step
            if (step != null && (a.working || a.task != null)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (a.working) Spinner(12.dp)
                Text(step, color = Pal.accent, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                if (a.working) TypingDots()
            }
            a.task?.let { t ->
                val f = taskFraction(t)
                AnimatedBar(f, stateTint(t.state), t.state in activePhoneStates, Modifier.padding(top = 4.dp), 5.dp)
            }
        }
        if (showMetrics && (a.cpu != null || a.memoryMb != null)) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricLine("CPU", a.cpu?.let { "$it%" } ?: "—", (a.cpu ?: 0) / 100f)
            MetricLine("RAM", a.memoryMb?.let { "$it MB" } ?: "—", ((a.memoryMb ?: 0) / 4096f).coerceIn(0f, 1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val pausedNow = a.paused
            SmallAction(if (pausedNow) "Resume" else "Pause", if (pausedNow) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, controls && a.inRoom, modifier = Modifier.weight(1f)) {
                onPause(a, if (pausedNow) "resume" else "pause")
            }
            SmallAction("Chat", Icons.Outlined.ChatBubbleOutline, a.chatIndex != null, modifier = Modifier.weight(1f)) { onChat(a) }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String, fraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, color = Pal.muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
        AnimatedBar(fraction, Pal.accent, false, Modifier.weight(1f), 6.dp)
        Text(value, color = Pal.text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(56.dp))
    }
}

/** The Agents tab: one full panel per agent, with CPU and memory where the desktop measures them. */
@Composable
fun AgentsBoard(s: Snapshot, connected: Boolean, controls: Boolean, onPause: (AgentView, String) -> Unit, onChat: (AgentView) -> Unit, onOpenTask: (String) -> Unit, onPauseAll: (() -> Unit)?) {
    val agents = agentViews(s)
    androidx.compose.foundation.lazy.LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionTitle("Agents", agents.size.takeIf { it > 0 }) }
        if (agents.isEmpty()) item {
            Glass { Text(if (connected) "No agents yet" else "Not connected", color = Pal.text, fontWeight = FontWeight.Bold); Info(if (connected) "Start a shared session on your PC and its agents appear here." else "Pair this phone with your PC in Settings.") }
        }
        items(agents.size, key = { agents[it].id.ifBlank { "agent$it" } }) { i ->
            AgentPanel(agents[i], controls, Modifier.enter(i), showMetrics = true, onPause = onPause, onChat = onChat, onOpenTask = onOpenTask)
        }
        if (onPauseAll != null && agents.any { it.inRoom }) item { StopAllButton(onPauseAll) }
        if (agents.isNotEmpty() && !controls) item { Info("Pause and Resume need Phone controls turned on for this phone on your PC.") }
    }
}

@Composable
fun StopAllButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Pal.red.copy(alpha = .1f)).border(1.dp, Pal.red.copy(alpha = .55f), shape).pressable(onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Pal.red), contentAlignment = Alignment.Center) { Box(Modifier.size(9.dp).background(Color.White, RoundedCornerShape(2.dp))) }
        Text("Pause All Agents", color = Pal.red, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, null, tint = Pal.red)
    }
}
