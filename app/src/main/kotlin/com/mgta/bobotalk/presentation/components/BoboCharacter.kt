package com.mgta.bobotalk.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.mgta.bobotalk.domain.model.CharacterState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class TapZone { HEAD, EYES, BODY, BELLY }

/**
 * BOBO: an original mint-green fantasy pet with leaf ears and an orange scarf,
 * drawn entirely with Compose Canvas vector shapes (no image assets).
 *
 * Every body part is drawn independently so eyes, brows, ears, arms, head and
 * mouth can move on their own. [mouthOpen] comes from real audio amplitude
 * via the LipSyncEngine, not a fixed animation.
 */
@Composable
fun BoboCharacter(
    state: CharacterState,
    mouthOpen: Float,
    modifier: Modifier = Modifier,
    animationIntensity: Float = 1f,
    interactionsOn: Boolean = true,
    onTapZone: (TapZone) -> Unit = {},
    onLongPress: () -> Unit = {},
    onSwipe: (Int) -> Unit = {}
) {
    val transition = rememberInfiniteTransition(label = "bobo")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    var blink by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2200, 4600))
            blink = 1f
            delay(140)
            blink = 0f
        }
    }

    val textMeasurer = rememberTextMeasurer()

    val gestureModifier = if (interactionsOn) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val yFraction = offset.y / size.height
                        val xFraction = offset.x / size.width
                        val zone = when {
                            yFraction in 0.28f..0.45f && xFraction in 0.25f..0.75f -> TapZone.EYES
                            yFraction < 0.52f -> TapZone.HEAD
                            yFraction in 0.62f..0.84f && xFraction in 0.32f..0.68f -> TapZone.BELLY
                            else -> TapZone.BODY
                        }
                        onTapZone(zone)
                    },
                    onLongPress = { onLongPress() }
                )
            }
            .pointerInput(Unit) {
                var totalX = 0f
                detectDragGestures(
                    onDragStart = { totalX = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalX += dragAmount.x
                    },
                    onDragEnd = {
                        if (abs(totalX) > 60f) onSwipe(if (totalX > 0) 1 else -1)
                    }
                )
            }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = "BOBO, your talking pet" }
            .then(gestureModifier)
    ) {
        drawBobo(
            state = state,
            mouthOpen = mouthOpen.coerceIn(0f, 1f),
            phase = phase,
            blink = blink,
            intensity = animationIntensity.coerceIn(0f, 1.5f),
            textMeasurer = textMeasurer
        )
    }
}

private object Palette {
    val MintLight = Color(0xFFB9F4D2)
    val Mint = Color(0xFF7FE3B1)
    val MintDeep = Color(0xFF45C784)
    val Leaf = Color(0xFF2FA36B)
    val LeafInner = Color(0xFF8FE6B8)
    val Cream = Color(0xFFFFF6E5)
    val Scarf = Color(0xFFFF8A3D)
    val ScarfDark = Color(0xFFF06E1F)
    val Cheek = Color(0xFFFFB3C1)
    val Dark = Color(0xFF17352A)
    val Iris = Color(0xFF2E7D5B)
    val Mouth = Color(0xFF7A2E35)
    val Tongue = Color(0xFFFF8FA3)
    val Nose = Color(0xFFE56B7A)
}

// Design space is 400 x 500; everything scales to the canvas.
private fun DrawScope.drawBobo(
    state: CharacterState,
    mouthOpen: Float,
    phase: Float,
    blink: Float,
    intensity: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val scale = minOf(size.width / 400f, size.height / 500f)
    val originX = (size.width - 400f * scale) / 2f
    val originY = (size.height - 500f * scale) / 2f

    val p: (Float, Float) -> Offset = { x, y -> Offset(originX + x * scale, originY + y * scale) }
    val s: (Float) -> Float = { v -> v * scale }

    val breathe = sin(phase * 1.5f) * 3f * intensity
    val jump = if (state == CharacterState.HAPPY) -abs(sin(phase * 2f)) * 20f * intensity else 0f
    val headTilt = when (state) {
        CharacterState.LISTENING -> 4f + sin(phase) * 1.5f
        CharacterState.THINKING -> -6f
        CharacterState.SAD -> 3f
        CharacterState.TALKING -> sin(phase * 3f) * 2f
        else -> sin(phase) * 1.5f
    } * intensity
    val bodyBob = breathe + jump + when (state) {
        CharacterState.SAD -> 8f
        CharacterState.SLEEPING -> sin(phase * 0.7f) * 4f
        CharacterState.TALKING -> -mouthOpen * 4f
        else -> 0f
    }

    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.14f),
        topLeft = p(105f, 458f),
        size = Size(s(190f), s(30f))
    )

    withTransform({
        translate(0f, s(bodyBob))
        rotate(headTilt, p(200f, 300f))
    }) {
        // ---- Legs & feet ----
        drawLine(Palette.MintDeep, p(160f, 420f), p(152f, 455f), s(30f), StrokeCap.Round)
        drawLine(Palette.MintDeep, p(240f, 420f), p(248f, 455f), s(30f), StrokeCap.Round)
        drawOval(Palette.Leaf, p(112f, 448f), Size(s(78f), s(30f)))
        drawOval(Palette.Leaf, p(210f, 448f), Size(s(78f), s(30f)))

        // ---- Arms (angle depends on state) ----
        val armWave = sin(phase * 3f) * 14f * intensity
        val (leftHand, rightHand) = when (state) {
            CharacterState.HAPPY -> p(78f, 285f + armWave) to p(322f, 285f - armWave)
            CharacterState.SURPRISED -> p(82f, 300f) to p(318f, 300f)
            CharacterState.TALKING -> p(92f, 360f + armWave) to p(308f, 360f - armWave)
            CharacterState.LISTENING -> p(96f, 375f) to p(304f, 375f)
            CharacterState.SAD, CharacterState.SLEEPING -> p(104f, 405f) to p(296f, 405f)
            else -> p(96f, 385f + breathe) to p(304f, 385f - breathe)
        }
        drawLine(Palette.MintDeep, p(132f, 350f), leftHand, s(34f), StrokeCap.Round)
        drawLine(Palette.MintDeep, p(268f, 350f), rightHand, s(34f), StrokeCap.Round)
        drawCircle(Palette.Mint, s(21f), leftHand)
        drawCircle(Palette.Mint, s(21f), rightHand)

        // ---- Body & belly ----
        drawOval(
            brush = Brush.linearGradient(
                listOf(Palette.Mint, Palette.MintDeep),
                start = p(200f, 300f), end = p(200f, 460f)
            ),
            topLeft = p(112f, 298f),
            size = Size(s(176f), s(162f))
        )
        drawOval(Palette.Cream, p(146f, 340f), Size(s(108f), s(104f)))

        // ---- Leaf ears ----
        val earWiggle = when (state) {
            CharacterState.LISTENING -> sin(phase * 4f) * 7f
            CharacterState.HAPPY -> sin(phase * 4f) * 9f
            CharacterState.SAD, CharacterState.SLEEPING -> 10f
            else -> sin(phase * 1.5f) * 3f
        } * intensity
        drawLeafEar(p, s, mirror = false, rotation = -earWiggle)
        drawLeafEar(p, s, mirror = true, rotation = earWiggle)

        // ---- Head ----
        drawOval(
            brush = Brush.radialGradient(
                listOf(Palette.MintLight, Palette.Mint, Palette.MintDeep),
                center = p(200f, 165f),
                radius = s(190f)
            ),
            topLeft = p(68f, 72f),
            size = Size(s(264f), s(238f))
        )
        // Cheeks
        drawCircle(Palette.Cheek.copy(alpha = 0.75f), s(23f), p(112f, 238f))
        drawCircle(Palette.Cheek.copy(alpha = 0.75f), s(23f), p(288f, 238f))
        // Muzzle
        drawOval(Palette.Cream.copy(alpha = 0.9f), p(132f, 208f), Size(s(136f), s(88f)))

        // ---- Eyes ----
        val lookX = when (state) {
            CharacterState.THINKING -> sin(phase * 2f) * 5f
            CharacterState.LISTENING -> 0f
            else -> sin(phase * 0.8f) * 3f
        }
        val lookY = when (state) {
            CharacterState.THINKING -> -7f
            CharacterState.SAD -> 5f
            CharacterState.SLEEPING -> 0f
            else -> 0f
        }
        val eyeOpen = when (state) {
            CharacterState.SLEEPING -> 0f
            CharacterState.HAPPY -> 0.35f
            CharacterState.SURPRISED -> 1.2f
            CharacterState.LISTENING -> 1.1f
            else -> 1f
        } * (1f - blink)
        drawEye(p, s, centerX = 148f, centerY = 182f, open = eyeOpen, lookX = lookX, lookY = lookY)
        drawEye(p, s, centerX = 252f, centerY = 182f, open = eyeOpen, lookX = lookX, lookY = lookY)

        // ---- Eyebrows ----
        val browY = when (state) {
            CharacterState.SURPRISED -> 128f
            CharacterState.ANGRY -> 140f
            else -> 136f
        }
        val (leftBrow, rightBrow) = when (state) {
            CharacterState.ANGRY ->
                (p(120f, browY) to p(172f, browY + 16f)) to (p(280f, browY) to p(228f, browY + 16f))
            CharacterState.SAD ->
                (p(120f, browY + 14f) to p(172f, browY)) to (p(280f, browY + 14f) to p(228f, browY))
            else ->
                (p(122f, browY + 4f) to p(172f, browY - 4f)) to (p(278f, browY + 4f) to p(228f, browY - 4f))
        }
        drawLine(Palette.Leaf, leftBrow.first, leftBrow.second, s(9f), StrokeCap.Round)
        drawLine(Palette.Leaf, rightBrow.first, rightBrow.second, s(9f), StrokeCap.Round)

        // ---- Nose ----
        drawOval(Palette.Nose, p(188f, 218f), Size(s(24f), s(16f)))
        drawCircle(Color.White.copy(alpha = 0.7f), s(4f), p(196f, 223f))

        // ---- Mouth ----
        drawMouth(p, s, state, mouthOpen)

        // ---- Scarf ----
        drawOval(Palette.Scarf, p(104f, 288f), Size(s(192f), s(52f)))
        drawOval(Palette.ScarfDark, p(104f, 312f), Size(s(192f), s(28f)))
        val scarfTail = Path().apply {
            val a = p(258f, 322f); val b = p(300f, 322f)
            val c = p(306f, 402f); val d = p(266f, 402f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
        }
        drawPath(scarfTail, Palette.Scarf)
        drawLine(Palette.ScarfDark, p(264f, 360f), p(302f, 360f), s(7f), StrokeCap.Round)
        drawLine(Palette.ScarfDark, p(266f, 384f), p(304f, 384f), s(7f), StrokeCap.Round)
    }

    // ---- State decorations ----
    when (state) {
        CharacterState.THINKING -> {
            for (i in 0..2) {
                val t = (phase / (2 * Math.PI).toFloat() + i * 0.18f) % 1f
                drawCircle(
                    Color(0xFF90CAF9).copy(alpha = 1f - t),
                    s(7f + i * 4f),
                    p(292f + i * 26f, 84f - t * 34f)
                )
            }
        }
        CharacterState.LISTENING -> {
            val pulse = 0.5f + 0.5f * sin(phase * 3f)
            drawArc(
                color = Palette.Leaf.copy(alpha = 0.35f + 0.4f * pulse),
                startAngle = -50f, sweepAngle = 100f, useCenter = false,
                topLeft = p(28f, 92f), size = Size(s(74f), s(120f)),
                style = Stroke(width = s(6f), cap = StrokeCap.Round)
            )
            drawArc(
                color = Palette.Leaf.copy(alpha = 0.35f + 0.4f * pulse),
                startAngle = 130f, sweepAngle = 100f, useCenter = false,
                topLeft = p(298f, 92f), size = Size(s(74f), s(120f)),
                style = Stroke(width = s(6f), cap = StrokeCap.Round)
            )
        }
        CharacterState.HAPPY -> {
            for (i in 0..5) {
                val angle = phase + i * 1.05f
                val x = 200f + kotlin.math.cos(angle) * 158f
                val y = 210f + sin(angle) * 130f
                drawCircle(Color(0xFFFFC94D).copy(alpha = 0.9f), s(6f), p(x, y))
            }
        }
        CharacterState.SLEEPING -> {
            val drift = (phase / (2 * Math.PI).toFloat()) * 26f
            drawText(
                textMeasurer = textMeasurer,
                text = "Z z z",
                topLeft = p(282f, 92f - drift),
                style = TextStyle(
                    color = Color(0xFF5E7CE2),
                    fontSize = (26f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        CharacterState.ERROR -> {
            drawText(
                textMeasurer = textMeasurer,
                text = "!",
                topLeft = p(306f, 70f),
                style = TextStyle(
                    color = Color(0xFFE5484D),
                    fontSize = (44f * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        else -> {}
    }
}

private fun DrawScope.drawLeafEar(
    p: (Float, Float) -> Offset,
    s: (Float) -> Float,
    mirror: Boolean,
    rotation: Float
) {
    val baseX = if (mirror) 282f else 118f
    val tipX = if (mirror) 332f else 68f
    val innerX = if (mirror) 252f else 148f
    withTransform({ rotate(rotation, p(baseX, 96f)) }) {
        val leaf = Path().apply {
            val a = p(baseX, 100f)
            val tip = p(tipX, 14f)
            val b = p(innerX, 78f)
            moveTo(a.x, a.y)
            cubicTo(p(if (mirror) 330f else 70f, 62f).x, p(0f, 62f).y, tip.x, tip.y, tip.x, tip.y)
            cubicTo(p(if (mirror) 306f else 94f, 58f).x, p(0f, 58f).y, b.x, b.y, b.x, b.y)
            close()
        }
        drawPath(leaf, Palette.Leaf)
        val inner = Path().apply {
            val a = p(baseX, 92f)
            val tip = p(if (mirror) 318f else 82f, 30f)
            val b = p(innerX, 78f)
            moveTo(a.x, a.y)
            cubicTo(p(if (mirror) 318f else 82f, 62f).x, p(0f, 62f).y, tip.x, tip.y, tip.x, tip.y)
            cubicTo(p(if (mirror) 300f else 100f, 58f).x, p(0f, 58f).y, b.x, b.y, b.x, b.y)
            close()
        }
        drawPath(inner, Palette.LeafInner)
        // Leaf vein
        drawLine(
            Palette.MintDeep,
            p(baseX, 94f),
            p(tipX, 22f),
            s(4f),
            StrokeCap.Round
        )
    }
}

private fun DrawScope.drawEye(
    p: (Float, Float) -> Offset,
    s: (Float) -> Float,
    centerX: Float,
    centerY: Float,
    open: Float,
    lookX: Float,
    lookY: Float
) {
    if (open < 0.18f) {
        // Closed / blinking eye: happy arc
        drawArc(
            color = Palette.Dark,
            startAngle = 15f, sweepAngle = 150f, useCenter = false,
            topLeft = p(centerX - 24f, centerY - 16f),
            size = Size(s(48f), s(34f)),
            style = Stroke(width = s(6f), cap = StrokeCap.Round)
        )
        return
    }
    val eyeHeight = 62f * open.coerceAtMost(1.25f)
    drawOval(
        Color.White,
        p(centerX - 26f, centerY - eyeHeight / 2f),
        Size(s(52f), s(eyeHeight))
    )
    drawCircle(Palette.Iris, s(16f), p(centerX + lookX, centerY + lookY))
    drawCircle(Palette.Dark, s(8.5f), p(centerX + lookX, centerY + lookY))
    drawCircle(Color.White, s(4.5f), p(centerX + lookX + 5f, centerY + lookY - 6f))
}

private fun DrawScope.drawMouth(
    p: (Float, Float) -> Offset,
    s: (Float) -> Float,
    state: CharacterState,
    mouthOpen: Float
) {
    val open = when (state) {
        CharacterState.SURPRISED -> maxOf(mouthOpen, 0.75f)
        CharacterState.TALKING, CharacterState.HAPPY -> mouthOpen
        else -> mouthOpen * 0.6f
    }
    if (open > 0.06f) {
        val width = 36f + 34f * open
        val height = 12f + 54f * open
        drawOval(
            Palette.Mouth,
            p(200f - width / 2f, 252f - height / 4f),
            Size(s(width), s(height))
        )
        // Tongue
        drawOval(
            Palette.Tongue,
            p(200f - width / 3.4f, 252f + height / 2.6f),
            Size(s(width / 1.7f), s(height / 2.6f))
        )
        // Upper teeth
        drawArc(
            color = Color.White,
            startAngle = 0f, sweepAngle = 180f, useCenter = true,
            topLeft = p(200f - width / 2.6f, 250f - height / 4f),
            size = Size(s(width / 1.3f), s(height / 2.2f))
        )
        return
    }
    when (state) {
        CharacterState.SAD, CharacterState.ANGRY -> drawArc(
            color = Palette.Dark,
            startAngle = 200f, sweepAngle = 140f, useCenter = false,
            topLeft = p(172f, 256f), size = Size(s(56f), s(40f)),
            style = Stroke(width = s(6f), cap = StrokeCap.Round)
        )
        CharacterState.SLEEPING -> drawLine(
            Palette.Dark, p(186f, 264f), p(214f, 264f), s(5f), StrokeCap.Round
        )
        else -> drawArc(
            color = Palette.Dark,
            startAngle = 20f, sweepAngle = 140f, useCenter = false,
            topLeft = p(168f, 238f), size = Size(s(64f), s(48f)),
            style = Stroke(width = s(6f), cap = StrokeCap.Round)
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 320, heightDp = 400)
@Composable
private fun BoboIdlePreview() {
    BoboCharacter(state = CharacterState.IDLE, mouthOpen = 0f)
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 320, heightDp = 400)
@Composable
private fun BoboTalkingPreview() {
    BoboCharacter(state = CharacterState.TALKING, mouthOpen = 0.8f)
}
