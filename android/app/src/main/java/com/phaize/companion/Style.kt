package com.phaize.companion

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Shared look for the Style 2 screens: one palette, one set of state words and colours, and the small animated pieces every screen reuses.

/** Phone task states (and plan step states) in one colour language: teal working, green done, amber needs someone, red failed. */
fun stateTint(state: String): Color = when (state) {
    "running", "planning" -> Pal.accent
    "completed", "done" -> Pal.green
    "failed", "canceled" -> Pal.red
    "waiting_permission", "waiting_input", "waiting", "reviewing", "paused" -> Pal.amber
    else -> Pal.muted
}

fun stateWord(state: String): String = when (state) {
    "queued" -> "Queued"
    "planning" -> "Planning"
    "running" -> "Working"
    "paused" -> "Paused"
    "waiting_permission" -> "Needs approval"
    "waiting_input" -> "Needs you"
    "reviewing" -> "In review"
    "completed" -> "Completed"
    "failed" -> "Failed"
    "canceled" -> "Cancelled"
    else -> state.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

val activePhoneStates = setOf("running", "planning", "paused", "waiting_permission", "waiting_input")

/** How far along a task is: the desktop's own number when it has one, otherwise the share of its plan that is done. Null means nothing is known. */
fun taskFraction(t: WorkTask): Float? = when {
    t.state == "completed" -> 1f
    t.progressKnown && t.progress > 0 -> t.progress / 100f
    t.plan.isNotEmpty() -> t.plan.count { it.state == "done" }.toFloat() / t.plan.size
    else -> null
}

/** The plan to show. A desktop that shared none still gets a truthful one: the work, then its review. */
fun planOf(t: WorkTask): List<PlanStep> {
    if (t.plan.isNotEmpty()) return t.plan
    val work = when (t.state) {
        "completed", "reviewing" -> "done"
        "failed", "canceled" -> "failed"
        "running", "planning", "paused" -> "running"
        "waiting_permission", "waiting_input" -> "waiting"
        else -> "pending"
    }
    val review = when (t.state) { "completed" -> "done"; "reviewing" -> "waiting"; else -> "pending" }
    return listOf(PlanStep("work", t.title.ifBlank { "The work" }, work), PlanStep("review", "Review of the work", review))
}

fun providerOf(provider: String, name: String): String = when {
    provider.isNotBlank() -> provider.uppercase()
    name.contains("claude", true) -> "CLAUDE"
    name.contains("codex", true) -> "CODEX"
    else -> ""
}

fun providerTint(provider: String): Color = when (provider) { "CLAUDE" -> Color(0xFFE8916A); "CODEX" -> Color(0xFF8FB8FF); else -> Pal.accent }

/** A small spinning arc. Still when animations are off. */
@Composable
fun Spinner(size: Dp = 16.dp, color: Color = Pal.accent, stroke: Dp = 2.dp) {
    val on = LocalAnim.current
    val angle = if (on) rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle").value else 0f
    Canvas(Modifier.size(size).semantics { contentDescription = "Working" }) {
        val s = stroke.toPx()
        drawCircle(color.copy(alpha = .18f), radius = this.size.minDimension / 2 - s / 2, style = Stroke(s))
        rotate(angle) { drawArc(color, -90f, 100f, false, topLeft = Offset(s / 2, s / 2), size = Size(this.size.width - s, this.size.height - s), style = Stroke(s, cap = StrokeCap.Round)) }
    }
}

/** Three dots that rise and fall while an agent is mid-step. */
@Composable
fun TypingDots(color: Color = Pal.accent) {
    val on = LocalAnim.current
    val t = if (on) rememberInfiniteTransition(label = "dots").animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "t").value else 0f
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val phase = ((t - i).mod(3f))
            val lift = if (phase < 1f) kotlin.math.sin(phase * Math.PI).toFloat() else 0f
            Box(Modifier.padding(bottom = (lift * 3).dp).size(4.dp).clip(CircleShape).background(color.copy(alpha = .45f + .55f * lift)))
        }
    }
}

/** The icon for a task or step state: a spinner while working, otherwise a fixed symbol. */
@Composable
fun StateIcon(state: String, size: Dp = 18.dp) {
    val tint = stateTint(state)
    when (state) {
        "running", "planning" -> Spinner(size, tint)
        "completed", "done" -> Icon(Icons.Outlined.Check, "Completed", tint = tint, modifier = Modifier.size(size))
        "failed", "canceled" -> Icon(Icons.Outlined.Close, "Failed", tint = tint, modifier = Modifier.size(size))
        "paused" -> Icon(Icons.Outlined.PauseCircle, "Paused", tint = tint, modifier = Modifier.size(size))
        "waiting_permission", "waiting_input" -> Icon(Icons.Outlined.WarningAmber, "Needs you", tint = tint, modifier = Modifier.size(size))
        "waiting", "reviewing" -> Icon(Icons.Outlined.HourglassTop, "Waiting", tint = tint, modifier = Modifier.size(size))
        else -> Canvas(Modifier.size(size)) { drawCircle(tint.copy(alpha = .7f), radius = this.size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(1.5.dp.toPx())) }
    }
}

/** A rounded state label with its icon. */
@Composable
fun StatePill(state: String, word: String = stateWord(state)) {
    val tint = stateTint(state)
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(tint.copy(alpha = .12f)).border(1.dp, tint.copy(alpha = .35f), shape).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StateIcon(state, 12.dp)
        Text(word, color = tint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** A section heading with an optional count bubble and action. */
@Composable
fun SectionTitle(title: String, count: Int? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Pal.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (count != null) Text(count.toString(), color = Pal.text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Pal.panelHi).padding(horizontal = 8.dp, vertical = 2.dp))
        Spacer(Modifier.weight(1f))
        if (action != null) Text(action, color = Pal.accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable(onAction).padding(horizontal = 6.dp, vertical = 4.dp))
    }
}

/** A provider mark in a rounded square: Claude's asterisk in orange, Codex's C in blue, otherwise the first letter. */
@Composable
fun ProviderBadge(provider: String, name: String, size: Dp = 40.dp) {
    val tint = providerTint(provider)
    val shape = RoundedCornerShape(size * .28f)
    Box(Modifier.size(size).clip(shape).background(Brush.verticalGradient(listOf(Pal.panelHi, Pal.bg2))).border(1.dp, tint.copy(alpha = .45f), shape), contentAlignment = Alignment.Center) {
        Text(
            when (provider) { "CLAUDE" -> "✳"; "CODEX" -> "C"; else -> name.trim().take(1).uppercase().ifBlank { "A" } },
            color = tint, fontWeight = FontWeight.Bold, fontSize = (size.value * .46f).sp
        )
    }
}

/** A rounded bar. With no known value and live work it sweeps instead of inventing a number. */
@Composable
fun AnimatedBar(fraction: Float?, color: Color, working: Boolean, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val on = LocalAnim.current
    val shown by animateFloatAsState((fraction ?: 0f).coerceIn(0f, 1f), motion(on, tween(900, easing = FastOutSlowInEasing)), label = "bar")
    val sweep = if (on && working && fraction == null) rememberInfiniteTransition(label = "sweep").animateFloat(-.35f, 1.1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "x").value else null
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(color.copy(alpha = .14f), cornerRadius = r)
        if (sweep != null) {
            val w = size.width * .3f
            val x = size.width * sweep
            drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent), startX = x, endX = x + w), topLeft = Offset(x.coerceAtLeast(0f), 0f), size = Size((w + x.coerceAtMost(0f)).coerceIn(0f, size.width - x.coerceAtLeast(0f)), size.height), cornerRadius = r)
        } else if (shown > 0f) {
            drawRoundRect(Brush.horizontalGradient(listOf(color.copy(alpha = .75f), color)), size = Size(size.width * shown, size.height), cornerRadius = r)
        }
    }
}

/** A progress ring with the percentage in the middle. */
@Composable
fun ProgressRing(fraction: Float?, color: Color, size: Dp = 64.dp, label: String? = null) {
    val on = LocalAnim.current
    val shown by animateFloatAsState((fraction ?: 0f).coerceIn(0f, 1f), motion(on, tween(1000, easing = FastOutSlowInEasing)), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = 6.dp.toPx()
            drawCircle(color.copy(alpha = .14f), radius = this.size.minDimension / 2 - s / 2, style = Stroke(s))
            drawArc(color, -90f, 360f * shown, false, topLeft = Offset(s / 2, s / 2), size = Size(this.size.width - s, this.size.height - s), style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (fraction == null) "—" else "${(shown * 100).toInt()}%", color = Pal.text, fontWeight = FontWeight.Bold, fontSize = (size.value * .22f).sp)
            if (label != null) Text(label, color = Pal.muted, fontSize = (size.value * .12f).sp)
        }
    }
}

/**
 * The desktop's plan-allowance meter: the state, the percentage left and the word REMAINING on the left, and a dot matrix on the right whose
 * lit dots are what is left. While the agent works, the edge of the lit area flickers like the desktop's "digital erosion".
 */
@Composable
fun UsageMeter(percent: Int?, working: Boolean, paused: Boolean, modifier: Modifier = Modifier) {
    val on = LocalAnim.current
    val flicker = if (on && working) rememberInfiniteTransition(label = "erode").animateFloat(.25f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a").value else 1f
    val shape = RoundedCornerShape(16.dp)
    val statusColor = if (working) Pal.green else if (paused) Pal.accent else Pal.muted
    Row(
        modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Pal.bg2, Pal.bg))).border(1.dp, Pal.border, shape).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.width(98.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(statusColor))
                Text(if (working) "WORKING" else if (paused) "PAUSED" else "IDLE", color = Pal.text, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            }
            Text(if (percent == null) "—" else "$percent%", color = Pal.text, fontWeight = FontWeight.Black, fontSize = 26.sp)
            Text(if (percent == null) "PLAN LEFT N/A" else "REMAINING", color = Pal.accent, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        val cols = 14
        val rows = 6
        val lit = if (percent == null) 0 else ((percent / 100f) * cols * rows).toInt()
        Canvas(Modifier.weight(1f).height(66.dp).semantics { contentDescription = if (percent == null) "Plan allowance unknown" else "$percent percent of the plan allowance left" }) {
            val gap = 3.dp.toPx()
            val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * (rows - 1)) / rows)
            val left = (size.width - (cell * cols + gap * (cols - 1))) / 2
            for (c in 0 until cols) for (r in 0 until rows) {
                val index = c * rows + r
                val litCell = index < lit
                val edge = lit > 0 && index >= lit - rows && litCell
                val color = when {
                    !litCell -> Pal.accent.copy(alpha = .08f)
                    edge -> Pal.accent.copy(alpha = .55f * flicker + .2f)
                    else -> Pal.accent.copy(alpha = .78f)
                }
                drawRoundRect(color, topLeft = Offset(left + c * (cell + gap), r * (cell + gap)), size = Size(cell, cell), cornerRadius = CornerRadius(cell * .22f))
            }
        }
    }
}

/** A dark-glass card that glows softly at its border while something in it is live. */
@Composable
fun LiveCard(live: Boolean, tint: Color = Pal.accent, modifier: Modifier = Modifier, corner: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val on = LocalAnim.current
    val glow = if (on && live) rememberInfiniteTransition(label = "glow").animateFloat(.25f, .7f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "g").value else .25f
    val shape = RoundedCornerShape(corner)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Pal.panelHi, Pal.panel))).border(1.dp, if (live) tint.copy(alpha = glow) else Pal.border, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content
    )
}
