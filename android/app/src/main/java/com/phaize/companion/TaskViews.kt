package com.phaize.companion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Working first, then what needs someone, then the queue, then what is finished. */
private fun taskOrder(t: WorkTask): Int = when (t.state) {
    "running", "planning" -> 0; "waiting_permission", "waiting_input" -> 1; "paused" -> 2; "reviewing" -> 3; "queued" -> 4; "failed" -> 5; "completed" -> 6; else -> 7
}
fun sortedTasks(s: Snapshot): List<WorkTask> = s.tasks.sortedWith(compareBy<WorkTask> { taskOrder(it) }.thenByDescending { it.updatedAt })

private fun agentOfTask(t: WorkTask, s: Snapshot): LiveAgent? = s.liveAgents.firstOrNull { it.id == t.sessionId } ?: s.liveAgents.firstOrNull { it.name.equals(t.agentId, true) }

/** One task in a list: its state icon, title, who has it, the live step, and an animated progress bar. */
@Composable
fun TaskRow(t: WorkTask, s: Snapshot, index: Int, onOpen: (String) -> Unit) {
    val agent = agentOfTask(t, s)
    val working = t.state in setOf("running", "planning")
    val fraction = taskFraction(t)
    val tint = stateTint(t.state)
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.enter(index).fillMaxWidth().height(IntrinsicSize.Min).clip(shape).background(Pal.panel).border(1.dp, if (working) tint.copy(alpha = .4f) else Pal.border, shape).pressable { onOpen(t.id) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(tint.copy(alpha = if (working) 1f else .55f)))
        Row(Modifier.weight(1f).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = .1f)), contentAlignment = Alignment.Center) { StateIcon(t.state, 18.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t.title.ifBlank { "Untitled task" }, color = Pal.text, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(t.agentId ?: agent?.name ?: "Unassigned", stateWord(t.state)).joinToString(" · "), color = Pal.muted, style = MaterialTheme.typography.labelMedium)
                val step = if (working) agent?.step ?: t.step else t.step ?: t.detail
                if (step != null && t.state != "completed") Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(step, color = if (working) Pal.accent else tint, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    if (working) TypingDots()
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedBar(fraction, tint, working, Modifier.weight(1f), 5.dp)
                    Text(fraction?.let { "${(it * 100).toInt()}%" } ?: "", color = Pal.muted, style = MaterialTheme.typography.labelSmall)
                }
            }
            Icon(Icons.Outlined.ChevronRight, "Open", tint = Pal.muted)
        }
    }
}

/** A count tile that rolls up to its number. */
@Composable
fun StatTile(label: String, value: Int?, tint: Color, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val on = LocalAnim.current
    val shown by animateIntAsState(value ?: 0, motion(on, tween(700)), label = "count")
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Pal.panelHi, Pal.panel))).border(1.dp, tint.copy(alpha = .35f), shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { icon(); Text(label, color = Pal.muted, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        Text(if (value == null) "—" else shown.toString(), color = tint, fontWeight = FontWeight.Black, fontSize = 28.sp)
    }
}

@Composable
private fun ConnectionStrip(s: Snapshot, connected: Boolean, synced: String, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(Pal.panel).border(1.dp, Pal.border, shape).pressable(onOpen).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Pal.accent.copy(alpha = .1f)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.DesktopWindows, null, tint = Pal.accent) }
        Column(Modifier.weight(1f)) {
            Text(if (connected) "Desktop connected" else "Desktop not connected", color = Pal.text, fontWeight = FontWeight.Bold)
            Text(if (connected) "${s.host.name.ifBlank { "Your PC" }} · synced $synced" else "Pair with your PC in Settings", color = Pal.muted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        val protectedNow = connected && (s.host.monitoring.contains("on", true) || s.host.monitoring.contains("active", true) || s.host.containment.contains("on", true))
        Row(Modifier.clip(RoundedCornerShape(50)).background((if (protectedNow) Pal.green else Pal.muted).copy(alpha = .1f)).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Outlined.Shield, null, tint = if (protectedNow) Pal.green else Pal.muted, modifier = Modifier.size(14.dp))
            Text(if (protectedNow) "Protected" else if (connected) "Watching off" else "Offline", color = if (protectedNow) Pal.green else Pal.muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** An approval waiting for an answer, in the amber Action Required card from the design. */
@Composable
fun ActionRequiredCard(approvals: List<Approval>, onDecision: ((Approval, Boolean) -> Unit)?, onOpen: (() -> Unit)? = null) {
    if (approvals.isEmpty()) return
    val shape = RoundedCornerShape(16.dp)
    var open by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().clip(shape).background(Pal.amber.copy(alpha = .08f)).border(1.dp, Pal.amber.copy(alpha = .7f), shape).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.pressable { if (onOpen != null) onOpen() else open = !open }) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Pal.amber), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Shield, null, tint = Pal.bg, modifier = Modifier.size(19.dp)) }
            Column(Modifier.weight(1f)) {
                Text("Action Required", color = Pal.amber, fontWeight = FontWeight.Bold)
                Text(if (approvals.size == 1) "1 permission request" else "${approvals.size} permission requests", color = Pal.muted, style = MaterialTheme.typography.labelSmall)
            }
            Icon(if (onOpen != null) Icons.Outlined.ChevronRight else if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Pal.amber)
        }
        AnimatedVisibility(open && onOpen == null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                approvals.forEach { a ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(a.title, color = Pal.text, fontWeight = FontWeight.SemiBold)
                        if (a.resource.isNotBlank()) Text(a.resource, color = Pal.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOf(a.agentId, a.risk).filter { it.isNotBlank() }.joinToString(" · "), color = Pal.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    if (onDecision != null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DecisionButton("Deny", Icons.Outlined.Close, Pal.red, false, Modifier.weight(1f)) { onDecision(a, false) }
                        DecisionButton("Approve Once", Icons.Outlined.Check, Pal.amber, true, Modifier.weight(1f)) { onDecision(a, true) }
                    }
                }
                if (onDecision == null) Info("Answering from the phone needs Phone controls turned on for this phone on your PC.")
            }
        }
    }
}

@Composable
private fun DecisionButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.clip(shape).background(if (filled) tint else Color.Transparent).border(1.dp, tint.copy(alpha = .8f), shape).pressable(onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (filled) Pal.bg else tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (filled) Pal.bg else Pal.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Overview: the agents (one panel each, with what is left of their plan and what they are on), how the tasks stand, then every task.
 * Tapping a task opens its details.
 */
@Composable
fun OverviewScreen(
    s: Snapshot, connected: Boolean, synced: String, controls: Boolean, approvals: List<Approval>,
    onOpenTask: (String) -> Unit, onPause: (AgentView, String) -> Unit, onChat: (AgentView) -> Unit, onPauseAll: (() -> Unit)?, go: (String) -> Unit
) {
    val agents = agentViews(s)
    val tasks = sortedTasks(s)
    val width = LocalConfiguration.current.screenWidthDp
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Box(Modifier.padding(horizontal = 16.dp)) { ConnectionStrip(s, connected, synced) { go("Pairing") } } }
        if (approvals.isNotEmpty()) item { Box(Modifier.padding(horizontal = 16.dp)) { ActionRequiredCard(approvals, null) { go("Tasks") } } }
        item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle("Agents", agents.size.takeIf { it > 0 }, "All") { go("Agents") } } }
        item {
            if (agents.isEmpty()) Box(Modifier.padding(horizontal = 16.dp)) {
                Glass { Text(if (connected) "No agents in the room yet" else "Not connected", color = Pal.text, fontWeight = FontWeight.Bold); Info(if (connected) "Start a shared session on your PC to see its agents here." else "Pair this phone with your PC to see your agents.") }
            } else if (agents.size == 1) Box(Modifier.padding(horizontal = 16.dp)) {
                AgentPanel(agents[0], controls, onPause = onPause, onChat = onChat, onOpenTask = onOpenTask)
            } else {
                // Several agents: swipe between full panels; the next one peeks in at the edge.
                val state = rememberLazyListState()
                LazyRow(state = state, flingBehavior = rememberSnapFlingBehavior(state), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(agents, key = { it.id.ifBlank { it.name } }) { a -> AgentPanel(a, controls, Modifier.width((width * .84f).dp), onPause = onPause, onChat = onChat, onOpenTask = onOpenTask) }
                }
            }
        }
        item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle("Task Status") } }
        item {
            val known = connected && s.tasksAvailable
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Working", if (known) tasks.count { it.state in activePhoneStates } else null, Pal.accent, Modifier.weight(1f)) { Spinner(14.dp) }
                StatTile("Completed", if (known) tasks.count { it.state == "completed" } else null, Pal.green, Modifier.weight(1f)) { Icon(Icons.Outlined.Check, null, tint = Pal.green, modifier = Modifier.size(15.dp)) }
                StatTile("Failed", if (known) tasks.count { it.state == "failed" } else null, Pal.red, Modifier.weight(1f)) { Icon(Icons.Outlined.Close, null, tint = Pal.red, modifier = Modifier.size(15.dp)) }
            }
        }
        item {
            val waiting = tasks.count { it.state == "reviewing" }
            val queued = tasks.count { it.state == "queued" }
            if (waiting + queued > 0) Text(listOfNotNull(if (queued > 0) "$queued queued" else null, if (waiting > 0) "$waiting waiting for review" else null).joinToString(" · "),
                color = Pal.muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 18.dp))
        }
        item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle("Tasks", tasks.size.takeIf { it > 0 }, "Manage") { go("Tasks") } } }
        if (tasks.isEmpty()) item { Box(Modifier.padding(horizontal = 16.dp)) { Glass { Info(if (!connected) "Tasks appear here once this phone is paired." else if (!s.tasksAvailable) "Your PC is not sharing tasks. Turn on Share tasks under Settings > Mobile on the PC." else "No tasks yet.") } } }
        items(tasks.size, key = { "task-" + tasks[it].id }) { i -> Box(Modifier.padding(horizontal = 16.dp)) { TaskRow(tasks[i], s, i, onOpenTask) } }
        if (onPauseAll != null && agents.any { it.inRoom }) item { Box(Modifier.padding(horizontal = 16.dp)) { StopAllButton(onPauseAll) } }
    }
}

/** One step of the plan on a vertical line: done, working (pulsing), waiting, failed or not started. */
@Composable
private fun PlanTimelineStep(step: PlanStep, first: Boolean, last: Boolean, index: Int, live: String?) {
    val tint = stateTint(step.state)
    val running = step.state == "running"
    val on = LocalAnim.current
    val pulse = if (on && running) rememberInfiniteTransition(label = "node").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "p").value else 0f
    Row(Modifier.enter(index).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.width(28.dp).fillMaxHeight()) {
                val x = size.width / 2
                val node = 14.dp.toPx()
                if (!first) drawLine(Pal.border, Offset(x, 0f), Offset(x, node), 2.dp.toPx())
                if (!last) drawLine(if (step.state == "done") Pal.green.copy(alpha = .6f) else Pal.border, Offset(x, node), Offset(x, size.height), 2.dp.toPx())
                if (running) drawCircle(tint.copy(alpha = (1f - pulse) * .45f), radius = 11.dp.toPx() + pulse * 8.dp.toPx(), center = Offset(x, node))
            }
            Box(Modifier.padding(top = 3.dp).size(22.dp).clip(CircleShape).background(Pal.bg).border(1.5.dp, tint.copy(alpha = if (step.state == "pending") .5f else 1f), CircleShape), contentAlignment = Alignment.Center) {
                StateIcon(step.state, 13.dp)
            }
        }
        Column(Modifier.weight(1f).padding(top = 2.dp, bottom = if (last) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(step.title, color = if (step.state == "pending") Pal.muted else Pal.text, fontWeight = if (running) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (running) Text("WORKING", color = tint, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                if (step.state == "waiting") Text("WAITING", color = tint, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
            }
            if (running && live != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(live, color = Pal.accent, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                TypingDots()
            }
        }
    }
}

/**
 * A task's details: what it is and who has it, what the agent is doing this moment, the Task Plan with the step in hand animated,
 * anything blocking it, its recorded events, and what can be done from the phone.
 */
@Composable
fun TaskDetailScreen(
    t: WorkTask, s: Snapshot, approvals: List<Approval>, onBack: () -> Unit,
    onDecision: ((Approval, Boolean) -> Unit)?, onCancel: ((WorkTask) -> Unit)?, onChat: ((AgentView) -> Unit)?
) {
    BackHandler(onBack = onBack)
    val agent = agentOfTask(t, s)
    val view = agentViews(s).firstOrNull { it.id == agent?.id }
    val plan = planOf(t)
    val done = plan.count { it.state == "done" }
    val current = plan.firstOrNull { it.state == "running" } ?: plan.firstOrNull { it.state == "failed" } ?: plan.firstOrNull { it.state == "waiting" } ?: plan.firstOrNull { it.state == "pending" }
    val working = t.state in setOf("running", "planning")
    val live = (if (working) agent?.step else null) ?: t.step
    val mine = approvals.filter { it.taskId == t.id || (it.taskId == null && agent != null && it.agentId.equals(agent.name, true)) }
    val events = s.events.filter { it.taskId == t.id }.take(25)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Pal.panel).border(1.dp, Pal.border, RoundedCornerShape(12.dp)).pressable(onBack), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ArrowBack, "Back to the list", tint = Pal.text, modifier = Modifier.size(20.dp))
                }
                Text("Task details", color = Pal.muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                StatePill(t.state)
            }
        }
        item {
            LiveCard(working, stateTint(t.state)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t.title.ifBlank { "Untitled task" }, color = Pal.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProviderBadge(providerOf(agent?.provider ?: "", t.agentId ?: ""), t.agentId ?: "?", 26.dp)
                            Text(t.agentId ?: agent?.name ?: "Not assigned yet", color = Pal.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (t.updatedAt.isNotBlank()) Text("Updated ${shortTime(t.updatedAt)}", color = Pal.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    ProgressRing(taskFraction(t), stateTint(t.state), 72.dp, "$done of ${plan.size}")
                }
            }
        }
        // What is happening this moment.
        item {
            when {
                working -> LiveCard(true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spinner(18.dp)
                        Text("WORKING NOW", color = Pal.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        TypingDots()
                    }
                    Text(current?.title ?: t.title, color = Pal.text, fontWeight = FontWeight.SemiBold)
                    if (live != null) Text(live, color = Pal.accent, style = MaterialTheme.typography.bodySmall)
                }
                t.state == "waiting_permission" || mine.isNotEmpty() -> ActionRequiredCard(mine, onDecision)
                t.state == "reviewing" -> Glass { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { StateIcon("waiting"); Text("The work is finished and waiting for review.", color = Pal.text) } }
                t.state == "completed" -> Glass { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { StateIcon("done"); Text("This task is complete.", color = Pal.text) } }
                t.state == "queued" -> Glass { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { StateIcon("pending"); Text("Queued. It starts when an agent is free.", color = Pal.text) } }
                else -> Spacer(Modifier.height(0.dp))
            }
        }
        if (t.detail != null && t.state != "completed") item {
            val bad = t.state == "failed"
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = if (bad) Pal.red else Pal.amber, modifier = Modifier.size(18.dp))
                    Text(if (bad) "What went wrong" else "What it needs", color = if (bad) Pal.red else Pal.amber, fontWeight = FontWeight.Bold)
                }
                Text(t.detail, color = Pal.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Task Plan", color = Pal.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("$done of ${plan.size} completed", color = Pal.muted, style = MaterialTheme.typography.labelMedium)
                }
                AnimatedBar(if (plan.isEmpty()) null else done.toFloat() / plan.size, Pal.green, false, height = 4.dp)
                Spacer(Modifier.height(4.dp))
                plan.forEachIndexed { i, step -> PlanTimelineStep(step, i == 0, i == plan.lastIndex, i, if (step == current) live else null) }
            }
        }
        if (events.isNotEmpty()) item {
            Glass {
                Text("Activity", color = Pal.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                events.forEach { e ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 6.dp).size(7.dp).clip(CircleShape).background(when (e.severity) { "error" -> Pal.red; "warning" -> Pal.amber; else -> Pal.accent }))
                        Column(Modifier.weight(1f)) {
                            Text(e.summary, color = Pal.text, style = MaterialTheme.typography.bodySmall)
                            if (e.at.isNotBlank()) Text(shortTime(e.at), color = Pal.muted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onChat != null && view?.chatIndex != null) Button(onClick = { onChat(view) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Chat with ${view.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onCancel != null && t.state !in setOf("completed", "canceled", "failed")) androidx.compose.material3.OutlinedButton(onClick = { onCancel(t) }, modifier = Modifier.weight(1f)) { Text("Cancel task", color = Pal.red) }
            }
        }
    }
}

/** The Tasks tab, after the design: New Task, Action Required, then Active, Queued, Needs you and Completed sections. */
@Composable
fun TaskBoard(
    s: Snapshot, connected: Boolean, approvals: List<Approval>, onDecision: ((Approval, Boolean) -> Unit)?, onOpenTask: (String) -> Unit,
    onCreate: ((String, String, String?, String) -> Unit)?
) {
    val tasks = sortedTasks(s)
    val active = tasks.filter { it.state in setOf("running", "planning", "paused") }
    val attention = tasks.filter { it.state in setOf("waiting_permission", "waiting_input", "failed") }
    val review = tasks.filter { it.state == "reviewing" }
    val queued = tasks.filter { it.state == "queued" }
    val finished = tasks.filter { it.state in setOf("completed", "canceled") }
    var showDone by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tasks", color = Pal.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                val can = onCreate != null
                val shape = RoundedCornerShape(12.dp)
                Row(Modifier.clip(shape).background(if (can) Pal.accent else Pal.panelHi).then(if (can) Modifier.pressable { showCreate = true } else Modifier).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Add, null, tint = if (can) Pal.bg else Pal.muted, modifier = Modifier.size(18.dp))
                    Text("New Task", color = if (can) Pal.bg else Pal.muted, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (onCreate == null && connected) item { Info("New Task needs Phone controls and shared tasks turned on for this phone on your PC.") }
        if (approvals.isNotEmpty()) item { ActionRequiredCard(approvals, onDecision) }
        if (!connected || !s.tasksAvailable) item { Glass { Text(if (connected) "Tasks are not shared" else "Not connected", color = Pal.text, fontWeight = FontWeight.Bold); Info(if (connected) "Turn on Share tasks under Settings > Mobile on your PC." else "Pair with your PC in Settings to see its tasks.") } }
        else if (tasks.isEmpty()) item { Glass { Info("No tasks yet. Add one with New Task, or start a shared session on your PC.") } }
        fun section(title: String, list: List<WorkTask>) {
            if (list.isEmpty()) return
            item { SectionTitle(title, list.size) }
            items(list, key = { "$title-${it.id}" }) { t -> TaskRow(t, s, list.indexOf(t), onOpenTask) }
        }
        section("Active Tasks", active)
        section("Needs You", attention)
        section("Waiting for Review", review)
        section("Queued Tasks", queued)
        if (finished.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).pressable { showDone = !showDone }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionTitle("Completed Tasks", finished.size) }
                    Icon(if (showDone) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (showDone) "Hide completed tasks" else "Show completed tasks", tint = Pal.muted)
                }
            }
            if (showDone) items(finished, key = { "done-${it.id}" }) { t -> TaskRow(t, s, 0, onOpenTask) }
        }
    }
    if (showCreate && onCreate != null) NewTaskDialog(s, { showCreate = false }) { title, text, who, priority -> onCreate(title, text, who, priority); showCreate = false }
}

@Composable
private fun NewTaskDialog(s: Snapshot, onDismiss: () -> Unit, onSubmit: (String, String, String?, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var assignee by remember { mutableStateOf<String?>(null) }
    var priority by remember { mutableStateOf("normal") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Pal.panelHi, titleContentColor = Pal.text, textContentColor = Pal.muted,
        title = { Text("New Task", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it.take(160) }, label = { Text("What should be done?") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
                OutlinedTextField(instructions, { instructions = it.take(4000) }, label = { Text("Details (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6, colors = fieldColors())
                Text("Assign to", color = Pal.text, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = assignee == null, onClick = { assignee = null }, label = { Text("Coordinator picks") })
                    s.liveAgents.forEach { a -> FilterChip(selected = assignee == a.id, onClick = { assignee = a.id }, label = { Text(a.name) }) }
                }
                Text("Priority", color = Pal.text, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("low", "normal", "high").forEach { p -> FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.replaceFirstChar { it.uppercase() }) }) } }
                Info("Your PC checks scope and permissions before the task starts.")
            }
        },
        confirmButton = { Button(onClick = { onSubmit(title.trim(), instructions, assignee, priority) }, enabled = title.trim().length >= 3) { Text("Add task") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
