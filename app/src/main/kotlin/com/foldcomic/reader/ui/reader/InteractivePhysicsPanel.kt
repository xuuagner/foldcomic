package com.foldcomic.reader.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.foldcomic.reader.ui.theme.BrassGold
import com.foldcomic.reader.ui.theme.EditorialCrimson
import com.foldcomic.reader.ui.theme.GalleryCharcoal
import com.foldcomic.reader.ui.theme.HairlineBorder
import com.foldcomic.reader.ui.theme.InkObsidian
import com.foldcomic.reader.ui.theme.PaperCream
import com.foldcomic.reader.ui.theme.PaperMuted
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
fun InteractivePhysicsPanel(
    scene: String,
    title: String,
    isActive: Boolean,
    onTapMargin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var resetCounter by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(InkObsidian)
            .pointerInput(onTapMargin) {
                detectTapGestures(onTap = { onTapMargin() })
            }
            .padding(horizontal = 30.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF090B10),
            border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.65f)),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GalleryCharcoal)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INTERACTIVE PHYSICS",
                            style = MaterialTheme.typography.labelMedium,
                            color = EditorialCrimson,
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = PaperCream,
                        )
                    }
                    TextButton(onClick = { resetCounter++ }) {
                        Text("Reset", color = BrassGold)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (scene) {
                        "pendulum_wave" -> PendulumWaveCanvas(isActive = isActive, resetKey = resetCounter)
                        "particle_vortex" -> ParticleVortexCanvas(isActive = isActive, resetKey = resetCounter)
                        else -> GravityOrbitCanvas(isActive = isActive, resetKey = resetCounter)
                    }
                }

                Text(
                    text = "Drag inside frame to interact • Swipe outer border to turn page",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GalleryCharcoal.copy(alpha = 0.9f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private data class OrbitBody(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val isAccentBlue: Boolean,
    val trail: ArrayDeque<Offset> = ArrayDeque(24),
)

@Composable
private fun GravityOrbitCanvas(
    isActive: Boolean,
    resetKey: Int,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val bodies = remember { mutableStateListOf<OrbitBody>() }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    fun seedBodies(size: IntSize) {
        bodies.clear()
        if (size.width <= 0 || size.height <= 0) return
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = minOf(size.width, size.height) * 0.22f
        listOf(
            Triple(baseR, 210f, true),
            Triple(baseR * 1.45f, -172f, false),
            Triple(baseR * 1.88f, 148f, true),
        ).forEachIndexed { idx, (dist, speed, blue) ->
            val angle = idx * 2.1f
            bodies += OrbitBody(
                x = cx + cos(angle) * dist,
                y = cy + sin(angle) * dist,
                vx = -sin(angle) * speed,
                vy = cos(angle) * speed,
                radius = if (blue) 9f else 7f,
                isAccentBlue = blue,
            )
        }
    }

    LaunchedEffect(canvasSize, resetKey) {
        seedBodies(canvasSize)
    }

    LaunchedEffect(isActive, canvasSize) {
        if (!isActive || canvasSize.width == 0) return@LaunchedEffect
        var lastTime = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastTime != 0L) {
                    val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                    val cx = canvasSize.width / 2f
                    val cy = canvasSize.height / 2f
                    val gm = 7_500_000f
                    bodies.forEach { b ->
                        val dx = cx - b.x
                        val dy = cy - b.y
                        val distSq = (dx * dx + dy * dy).coerceAtLeast(900f)
                        val dist = sqrt(distSq)
                        val accel = gm / distSq
                        b.vx += (dx / dist) * accel * dt
                        b.vy += (dy / dist) * accel * dt
                        b.x += b.vx * dt
                        b.y += b.vy * dt
                        b.trail.addLast(Offset(b.x, b.y))
                        if (b.trail.size > 28) b.trail.removeFirst()
                    }
                    tick++
                }
                lastTime = now
            }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragStart = down.position
                    dragCurrent = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            val start = dragStart ?: down.position
                            val end = dragCurrent ?: start
                            val pull = start - end
                            val speed = hypot(pull.x, pull.y)
                            val vx: Float
                            val vy: Float
                            if (speed < 12f) {
                                // Quick tap spawns stable circular orbit
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = start.x - cx
                                val dy = start.y - cy
                                val d = hypot(dx, dy).coerceAtLeast(40f)
                                val orbitV = sqrt(7_500_000f / d)
                                vx = -(dy / d) * orbitV
                                vy = (dx / d) * orbitV
                            } else {
                                vx = pull.x * 2.4f
                                vy = pull.y * 2.4f
                            }
                            if (bodies.size >= 18) bodies.removeAt(0)
                            bodies += OrbitBody(
                                x = start.x,
                                y = start.y,
                                vx = vx,
                                vy = vy,
                                radius = Random.nextFloat() * 4f + 6f,
                                isAccentBlue = bodies.size % 2 == 0,
                            )
                            dragStart = null
                            dragCurrent = null
                            break
                        }
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                        }
                        dragCurrent = change.position
                    }
                }
            },
    ) {
        val unused = tick // re-draw each physics frame
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Subtle orbital reference rings
        listOf(0.18f, 0.32f, 0.46f).forEach { frac ->
            drawCircle(
                color = HairlineBorder.copy(alpha = 0.6f),
                radius = size.minDimension * frac,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f),
            )
        }

        // Gravitational core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(PaperCream, BrassGold, Color.Transparent),
                center = Offset(cx, cy),
                radius = 52f,
            ),
            radius = 52f,
            center = Offset(cx, cy),
        )
        drawCircle(color = PaperCream, radius = 12f, center = Offset(cx, cy))

        bodies.forEach { b ->
            val baseColor = if (b.isAccentBlue) EditorialCrimson else PaperCream
            if (b.trail.size > 1) {
                val trailList = b.trail.toList()
                for (i in 1 until trailList.size) {
                    val alpha = i.toFloat() / trailList.size * 0.65f
                    drawLine(
                        color = baseColor.copy(alpha = alpha),
                        start = trailList[i - 1],
                        end = trailList[i],
                        strokeWidth = b.radius * 0.55f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            drawCircle(color = baseColor, radius = b.radius, center = Offset(b.x, b.y))
        }

        val s = dragStart
        val e = dragCurrent
        if (s != null && e != null) {
            drawLine(
                color = BrassGold,
                start = s,
                end = e,
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            drawCircle(color = PaperCream, radius = 8f, center = s)
        }
    }
}

@Composable
private fun PendulumWaveCanvas(
    isActive: Boolean,
    resetKey: Int,
) {
    val nodeCount = 16
    val yOffsets = remember(resetKey) { MutableList(nodeCount) { 0f } }
    val velocities = remember(resetKey) { MutableList(nodeCount) { 0f } }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(resetKey) {
        for (i in 0 until nodeCount) {
            yOffsets[i] = sin(i / 2.2f) * 85f
            velocities[i] = 0f
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        var lastTime = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastTime != 0L) {
                    val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.03f)
                    val kSpring = 22f
                    val kNeighbor = 36f
                    val damping = 0.992f
                    val nextAccel = FloatArray(nodeCount)
                    for (i in 0 until nodeCount) {
                        val left = if (i > 0) yOffsets[i - 1] else 0f
                        val right = if (i < nodeCount - 1) yOffsets[i + 1] else 0f
                        val neighborForce = (left - yOffsets[i]) + (right - yOffsets[i])
                        nextAccel[i] = -kSpring * yOffsets[i] + kNeighbor * neighborForce
                    }
                    for (i in 0 until nodeCount) {
                        velocities[i] = (velocities[i] + nextAccel[i] * dt) * damping
                        yOffsets[i] += velocities[i] * dt * 2.5f
                    }
                    tick++
                }
                lastTime = now
            }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    fun pluck(pos: Offset) {
                        val idx = ((pos.x / size.width) * (nodeCount - 1)).toInt().coerceIn(0, nodeCount - 1)
                        val target = (pos.y - size.height / 2f).coerceIn(-size.height * 0.4f, size.height * 0.4f)
                        yOffsets[idx] = target
                        velocities[idx] = 0f
                    }
                    pluck(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        pluck(change.position)
                    }
                }
            },
    ) {
        val unused = tick
        val midY = size.height / 2f
        val padX = size.width * 0.08f
        val stepX = (size.width - padX * 2f) / (nodeCount - 1)

        // Equilibrium centerline
        drawLine(
            color = HairlineBorder,
            start = Offset(padX, midY),
            end = Offset(size.width - padX, midY),
            strokeWidth = 2f,
        )

        val wavePath = Path()
        for (i in 0 until nodeCount) {
            val x = padX + i * stepX
            val y = midY + yOffsets[i]
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            drawLine(
                color = BrassGold.copy(alpha = 0.45f),
                start = Offset(x, midY),
                end = Offset(x, y),
                strokeWidth = 2.5f,
            )
        }
        drawPath(
            path = wavePath,
            color = EditorialCrimson,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        for (i in 0 until nodeCount) {
            val x = padX + i * stepX
            val y = midY + yOffsets[i]
            drawCircle(
                color = if (i % 2 == 0) PaperCream else BrassGold,
                radius = 9f,
                center = Offset(x, y),
            )
        }
    }
}

private data class FieldParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val isBlue: Boolean,
)

@Composable
private fun ParticleVortexCanvas(
    isActive: Boolean,
    resetKey: Int,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val particles = remember { mutableStateListOf<FieldParticle>() }
    var attractor by remember { mutableStateOf<Offset?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(canvasSize, resetKey) {
        particles.clear()
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        repeat(160) { i ->
            particles += FieldParticle(
                x = Random.nextFloat() * canvasSize.width,
                y = Random.nextFloat() * canvasSize.height,
                vx = (Random.nextFloat() - 0.5f) * 60f,
                vy = (Random.nextFloat() - 0.5f) * 60f,
                isBlue = i % 3 != 0,
            )
        }
    }

    LaunchedEffect(isActive, canvasSize) {
        if (!isActive || canvasSize.width == 0) return@LaunchedEffect
        var lastTime = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastTime != 0L) {
                    val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                    val target = attractor ?: Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                    val pullStrength = if (attractor != null) 340f else 55f
                    val swirlStrength = if (attractor != null) 280f else 90f
                    particles.forEach { p ->
                        val dx = target.x - p.x
                        val dy = target.y - p.y
                        val dist = hypot(dx, dy).coerceAtLeast(24f)
                        val nx = dx / dist
                        val ny = dy / dist
                        // Tangential swirl + radial pull
                        p.vx = p.vx * 0.965f + (nx * pullStrength - ny * swirlStrength) * dt
                        p.vy = p.vy * 0.965f + (ny * pullStrength + nx * swirlStrength) * dt
                        p.x = (p.x + p.vx * dt + canvasSize.width) % canvasSize.width
                        p.y = (p.y + p.vy * dt + canvasSize.height) % canvasSize.height
                    }
                    tick++
                }
                lastTime = now
            }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    attractor = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            attractor = null
                            break
                        }
                        change.consume()
                        attractor = change.position
                    }
                }
            },
    ) {
        val unused = tick
        val a = attractor
        if (a != null) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrassGold.copy(alpha = 0.45f), Color.Transparent),
                    center = a,
                    radius = 120f,
                ),
                radius = 120f,
                center = a,
            )
        }
        particles.forEach { p ->
            val angle = atan2(p.vy, p.vx)
            val len = hypot(p.vx, p.vy).coerceIn(4f, 22f) * 0.45f
            val endX = p.x - cos(angle) * len
            val endY = p.y - sin(angle) * len
            drawLine(
                color = if (p.isBlue) EditorialCrimson else PaperCream,
                start = Offset(p.x, p.y),
                end = Offset(endX, endY),
                strokeWidth = if (p.isBlue) 3.2f else 2.6f,
                cap = StrokeCap.Round,
            )
        }
    }
}
