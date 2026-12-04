package app.kin.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kin.R
import app.kin.domain.Evolution
import kotlin.math.PI
import kotlin.math.sin

fun sanctuaryDrawableFor(stage: Evolution): Int = when (stage) {
    Evolution.EGG -> R.drawable.art_sanctuary_egg
    Evolution.BABY, Evolution.CURIOUS -> R.drawable.art_sanctuary_baby
    Evolution.YOUNG, Evolution.MATURE, Evolution.EVOLVED -> R.drawable.art_sanctuary_kin
}

enum class CreatureMood { IDLE, SLEEPING, THINKING, CELEBRATING, WAVING }

// Shared Botanical Forest Sanctuary palette matching art_sanctuary_*.webp
private val SpiritIvory = Color(0xFFFCFBF4)
private val SpiritCream = Color(0xFFF3EFE2)
private val SpiritSage = Color(0xFFD5E1D4)
private val SpiritMossShade = Color(0xFF9FB7A1)
private val SpiritBark = Color(0xFF6B5944)
private val SpiritBarkLight = Color(0xFF8C775E)
private val SpiritLeafLight = Color(0xFF7CA474)
private val SpiritLeafDeep = Color(0xFF4D7751)
private val SpiritLeafVein = Color(0xFFBDD4B3)
private val SpiritEspresso = Color(0xFF2B231C)
private val SpiritIrisHoney = Color(0xFF7A6144)
private val SpiritBlush = Color(0xFFE7A994)
private val StarBright = Color(0xFFFFFCE6)
private val StarGold = Color(0xFFF3CA68)
private val StarAmber = Color(0xFFD5A13E)

@Composable
fun CompanionMedallion(
    stage: Evolution,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    mood: CreatureMood = CreatureMood.IDLE,
    borderColor: Color = Color(0xFFA3BE9E).copy(alpha = 0.68f),
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF315A43), Color(0xFF1D3B2A), Color(0xFF13281C))
                )
            )
            .border(1.5.dp, borderColor, CircleShape)
            .padding((size.value * 0.08f).dp),
        contentAlignment = Alignment.Center,
    ) {
        CompanionArt(
            stage = stage,
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize(),
            mood = mood,
        )
    }
}

@Composable
fun CompanionArt(
    stage: Evolution,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    mood: CreatureMood = CreatureMood.IDLE,
) {
    val motion = if (reducedMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "Gentle breathing")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
            label = "Breath",
        )
        value
    }
    Canvas(modifier.semantics { contentDescription = "KIN companion, ${stage.label}, ${mood.name.lowercase()}" }) {
        val unit = minOf(size.width / 240f, size.height / 230f)
        translate((size.width - 240f * unit) / 2f, (size.height - 230f * unit) / 2f) {
            scale(unit, unit, Offset.Zero) {
                // Grounding sanctuary shadow
                drawOval(Color(0xFF143525).copy(alpha = 0.24f), Offset(52f, 196f), Size(136f, 15f))
                val breathing = sin(motion * 2f * PI.toFloat()) * 2.2f
                val pulse = (sin(motion * 2f * PI.toFloat()) + 1f) * 0.5f

                translate(0f, -breathing) {
                    when (stage) {
                        Evolution.EGG -> drawSanctuaryEgg(mood, breathing, pulse)
                        Evolution.BABY -> drawSproutSpirit(
                            mood = mood,
                            motion = motion,
                            reducedMotion = reducedMotion,
                            breathing = breathing,
                            threeLeafCrown = false,
                            collar = false,
                            tail = false,
                        )
                        Evolution.CURIOUS -> drawSproutSpirit(
                            mood = mood,
                            motion = motion,
                            reducedMotion = reducedMotion,
                            breathing = breathing,
                            threeLeafCrown = true,
                            collar = true,
                            tail = true,
                        )
                        Evolution.YOUNG -> drawForestKinStag(
                            mood = mood,
                            motion = motion,
                            reducedMotion = reducedMotion,
                            breathing = breathing,
                            antlerTier = 1,
                            halo = false,
                        )
                        Evolution.MATURE -> drawForestKinStag(
                            mood = mood,
                            motion = motion,
                            reducedMotion = reducedMotion,
                            breathing = breathing,
                            antlerTier = 2,
                            halo = false,
                        )
                        Evolution.EVOLVED -> drawForestKinStag(
                            mood = mood,
                            motion = motion,
                            reducedMotion = reducedMotion,
                            breathing = breathing,
                            antlerTier = 3,
                            halo = true,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSanctuaryEgg(mood: CreatureMood, breathing: Float, pulse: Float) {
    // Mossy sanctuary stones beneath the egg
    drawOval(Color(0xFF426249), Offset(54f, 173f), Size(68f, 24f))
    drawOval(Color(0xFF53755B), Offset(112f, 176f), Size(74f, 21f))
    drawSanctuaryLeaf(Offset(66f, 180f), angleDeg = -48f, scale = 0.65f)
    drawSanctuaryLeaf(Offset(172f, 181f), angleDeg = 52f, scale = 0.58f)

    val wiggle = when (mood) {
        CreatureMood.CELEBRATING, CreatureMood.WAVING -> breathing * 2.1f
        CreatureMood.THINKING -> -3f
        else -> 0f
    }
    rotate(wiggle, Offset(120f, 178f)) {
        val eggPath = Path().apply {
            moveTo(120f, 44f)
            cubicTo(156f, 44f, 174f, 98f, 172f, 140f)
            cubicTo(170f, 174f, 148f, 190f, 120f, 190f)
            cubicTo(92f, 190f, 70f, 174f, 68f, 140f)
            cubicTo(66f, 98f, 84f, 44f, 120f, 44f)
            close()
        }
        drawPath(
            eggPath,
            Brush.radialGradient(
                listOf(SpiritIvory, SpiritCream, SpiritSage, SpiritMossShade),
                center = Offset(104f, 92f),
                radius = 115f,
            ),
        )
        drawPath(eggPath, Color(0xFFAFC3B0).copy(alpha = 0.5f), style = Stroke(1.6f))
        // Subtle moss swirl accent on lower shell
        drawArc(
            Color(0xFFB3C7B4).copy(alpha = 0.55f),
            startAngle = 22f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(78f, 122f),
            size = Size(82f, 54f),
            style = Stroke(2.2f, cap = StrokeCap.Round),
        )
        // Center luminous 4-point golden star
        val starScale = if (mood == CreatureMood.SLEEPING) 0.85f else 1f + pulse * 0.08f
        drawFourPointStar(Offset(120f, 118f), radius = 25f * starScale, glowRadius = 38f * starScale)
    }
    if (mood == CreatureMood.CELEBRATING || mood == CreatureMood.WAVING) {
        drawFourPointStar(Offset(64f, 76f), radius = 9f, glowRadius = 15f)
        drawFourPointStar(Offset(178f, 68f), radius = 11f, glowRadius = 18f)
    } else if (mood == CreatureMood.IDLE) {
        drawFourPointStar(Offset(168f, 68f), radius = 6.5f, glowRadius = 12f)
    }
}

private fun DrawScope.drawSproutSpirit(
    mood: CreatureMood,
    motion: Float,
    reducedMotion: Boolean,
    breathing: Float,
    threeLeafCrown: Boolean,
    collar: Boolean,
    tail: Boolean,
) {
    val bodyBrush = Brush.radialGradient(
        listOf(SpiritIvory, SpiritCream, SpiritSage),
        center = Offset(110f, 108f),
        radius = 108f,
    )
    val tilt = if (mood == CreatureMood.THINKING) -3.5f else 0f
    rotate(tilt, Offset(120f, 180f)) {
        // Optional fluffy sage-cream tail (CURIOUS)
        if (tail) {
            val tailPath = Path().apply {
                moveTo(164f, 166f)
                cubicTo(196f, 166f, 198f, 136f, 184f, 140f)
                cubicTo(181f, 152f, 168f, 148f, 158f, 158f)
                close()
            }
            drawPath(tailPath, SpiritSage)
            drawPath(tailPath, Color(0xFF9CB49E).copy(alpha = 0.5f), style = Stroke(1.3f))
        }

        // Plump pear-shaped body
        drawOval(bodyBrush, Offset(70f, 116f), Size(100f, 82f))
        drawOval(SpiritIvory.copy(alpha = 0.85f), Offset(90f, 138f), Size(60f, 52f))

        // Rounded cozy feet
        drawOval(SpiritSage, Offset(82f, 185f), Size(32f, 16f))
        drawOval(SpiritSage, Offset(126f, 185f), Size(32f, 16f))

        // Left gentle resting paw
        rotate(16f, Offset(76f, 154f)) {
            drawOval(SpiritCream, Offset(66f, 146f), Size(20f, 32f))
        }
        // Right paw (waves joyfully on WAVING / CELEBRATING)
        val waving = mood == CreatureMood.WAVING || mood == CreatureMood.CELEBRATING
        rotate(if (waving) -48f + breathing * 4f else -16f, Offset(164f, 154f)) {
            drawOval(SpiritCream, Offset(154f, 146f), Size(20f, 32f))
        }

        // Small botanical leaf ears for CURIOUS
        if (collar) {
            fun leafEar(left: Boolean) {
                val ear = Path().apply {
                    moveTo(78f, 86f)
                    cubicTo(50f, 70f, 44f, 48f, 54f, 44f)
                    cubicTo(72f, 48f, 86f, 62f, 92f, 80f)
                    close()
                }
                if (left) {
                    drawPath(ear, SpiritSage)
                    drawLine(SpiritLeafDeep.copy(alpha = 0.55f), Offset(82f, 76f), Offset(58f, 52f), 2f, StrokeCap.Round)
                } else {
                    scale(-1f, 1f, Offset(120f, 0f)) {
                        drawPath(ear, SpiritSage)
                        drawLine(SpiritLeafDeep.copy(alpha = 0.55f), Offset(82f, 76f), Offset(58f, 52f), 2f, StrokeCap.Round)
                    }
                }
            }
            leafEar(true)
            leafEar(false)
        }

        // Smooth rounded head + cream face patch
        drawOval(bodyBrush, Offset(58f, 62f), Size(124f, 96f))
        drawOval(SpiritIvory, Offset(70f, 77f), Size(100f, 73f))

        // Sage botanical collar for CURIOUS
        if (collar) {
            drawSanctuaryLeaf(Offset(102f, 152f), angleDeg = -132f, scale = 0.72f)
            drawSanctuaryLeaf(Offset(138f, 152f), angleDeg = 132f, scale = 0.72f)
            drawSanctuaryLeaf(Offset(120f, 155f), angleDeg = 180f, scale = 0.68f)
        }

        // Sprout stem & leaves at crown
        val sproutStem = Path().apply {
            moveTo(118f, 65f)
            quadraticTo(119f, 46f, 121f, 34f)
        }
        drawPath(sproutStem, SpiritLeafDeep, style = Stroke(3.6f, cap = StrokeCap.Round))
        drawSanctuaryLeaf(Offset(120f, 42f), angleDeg = -56f, scale = 1.05f)
        drawSanctuaryLeaf(Offset(120f, 42f), angleDeg = 56f, scale = 0.98f)
        if (threeLeafCrown) {
            drawSanctuaryLeaf(Offset(120f, 36f), angleDeg = 0f, scale = 0.85f)
            drawCircle(StarGold, 4.8f, Offset(120f, 22f))
            drawCircle(StarBright, 2.2f, Offset(119f, 21f))
        }

        // Signature golden 4-point star on forehead
        drawFourPointStar(Offset(120f, 84f), radius = 9.5f, glowRadius = 14f)

        // Eyes, blush, nose & gentle mouth
        drawSanctuaryFace(
            leftEye = Offset(92f, 113f),
            rightEye = Offset(148f, 113f),
            blushY = 128f,
            nose = Offset(120f, 127f),
            mood = mood,
            motion = motion,
            reducedMotion = reducedMotion,
        )
    }

    drawMoodSparkles(mood, sleepingOffset = Offset(166f, 64f))
}

private fun DrawScope.drawForestKinStag(
    mood: CreatureMood,
    motion: Float,
    reducedMotion: Boolean,
    breathing: Float,
    antlerTier: Int, // 1 = YOUNG, 2 = MATURE, 3 = EVOLVED
    halo: Boolean,
) {
    val furBrush = Brush.radialGradient(
        listOf(SpiritIvory, SpiritCream, SpiritSage, SpiritMossShade),
        center = Offset(108f, 92f),
        radius = 125f,
    )
    val tilt = if (mood == CreatureMood.THINKING) -3f else 0f
    rotate(tilt, Offset(120f, 185f)) {
        // Optional EVOLVED crescent starlight halo behind antlers
        if (halo) {
            drawArc(
                Brush.linearGradient(listOf(StarGold.copy(alpha = 0.45f), StarBright.copy(alpha = 0.65f), StarGold.copy(alpha = 0.45f))),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(50f, 10f),
                size = Size(140f, 130f),
                style = Stroke(3.2f, cap = StrokeCap.Round),
            )
            drawFourPointStar(Offset(120f, 14f), radius = 9f, glowRadius = 15f)
        }

        // Tufted sage tail
        val tailPath = Path().apply {
            moveTo(160f, 166f)
            cubicTo(198f, 170f, 206f, 132f, 190f, 138f)
            cubicTo(186f, 152f, 170f, 146f, 154f, 158f)
            close()
        }
        drawPath(tailPath, SpiritSage)

        // Seated graceful woodland body
        drawOval(furBrush, Offset(74f, 122f), Size(92f, 75f))
        drawOval(SpiritIvory.copy(alpha = 0.9f), Offset(97f, 144f), Size(46f, 46f))

        // Dappled spirit spots on MATURE / EVOLVED hip
        if (antlerTier >= 2) {
            drawCircle(SpiritIvory.copy(alpha = 0.85f), 3.6f, Offset(146f, 154f))
            drawCircle(SpiritIvory.copy(alpha = 0.85f), 2.8f, Offset(155f, 163f))
            drawCircle(SpiritIvory.copy(alpha = 0.85f), 2.5f, Offset(142f, 166f))
        }

        // Hooves / tucked feet
        drawOval(SpiritSage, Offset(82f, 185f), Size(30f, 15f))
        drawOval(SpiritSage, Offset(128f, 185f), Size(30f, 15f))

        // Forepaws (right paw lifts on WAVING / CELEBRATING)
        rotate(10f, Offset(80f, 156f)) {
            drawOval(SpiritCream, Offset(70f, 148f), Size(18f, 34f))
        }
        val waving = mood == CreatureMood.WAVING || mood == CreatureMood.CELEBRATING
        rotate(if (waving) -44f + breathing * 3.5f else -10f, Offset(160f, 156f)) {
            drawOval(SpiritCream, Offset(152f, 148f), Size(18f, 34f))
        }

        // Branching botanical antlers (progresses YOUNG -> MATURE -> EVOLVED)
        drawAntlerPair(antlerTier)

        // Sweeping leaf-frond ears
        fun leafStagEar(left: Boolean) {
            val earPath = Path().apply {
                moveTo(82f, 86f)
                cubicTo(42f, 76f, 24f, 52f, 32f, 44f)
                cubicTo(62f, 46f, 84f, 60f, 96f, 78f)
                close()
            }
            val innerPath = Path().apply {
                moveTo(78f, 76f)
                lineTo(42f, 52f)
                lineTo(86f, 74f)
                close()
            }
            if (left) {
                drawPath(earPath, SpiritSage)
                drawPath(innerPath, SpiritLeafLight.copy(alpha = 0.65f))
            } else {
                scale(-1f, 1f, Offset(120f, 0f)) {
                    drawPath(earPath, SpiritSage)
                    drawPath(innerPath, SpiritLeafLight.copy(alpha = 0.65f))
                }
            }
        }
        leafStagEar(true)
        leafStagEar(false)

        // Graceful head & luminous cream face
        drawOval(furBrush, Offset(61f, 65f), Size(118f, 90f))
        drawOval(SpiritIvory, Offset(72f, 81f), Size(96f, 68f))

        // Layered botanical chest/collar leaves
        drawSanctuaryLeaf(Offset(100f, 146f), angleDeg = -132f, scale = 0.78f)
        drawSanctuaryLeaf(Offset(140f, 146f), angleDeg = 132f, scale = 0.78f)
        drawSanctuaryLeaf(Offset(120f, 149f), angleDeg = 180f, scale = 0.75f)
        drawCircle(StarGold, 3.6f, Offset(120f, 148f))

        // Signature golden 4-point forehead star
        drawFourPointStar(Offset(120f, 87f), radius = 10f, glowRadius = 15f)

        // Serene warm espresso eyes & gentle smile
        drawSanctuaryFace(
            leftEye = Offset(94f, 114f),
            rightEye = Offset(146f, 114f),
            blushY = 128f,
            nose = Offset(120f, 127f),
            mood = mood,
            motion = motion,
            reducedMotion = reducedMotion,
        )
    }

    drawMoodSparkles(mood, sleepingOffset = Offset(172f, 54f))
}

private fun DrawScope.drawAntlerPair(tier: Int) {
    fun oneSide(left: Boolean) {
        val block: DrawScope.() -> Unit = {
            val branchColor = if (tier >= 3) Color(0xFF8F7648) else SpiritBark
            val tipHighlight = if (tier >= 3) StarGold else SpiritBarkLight
            // Main stem
            val main = Path().apply {
                moveTo(98f, 70f)
                cubicTo(90f, 50f, 76f, 34f, 68f, 18f)
            }
            drawPath(main, branchColor, style = Stroke(4.5f, cap = StrokeCap.Round))
            // Inner fork
            val fork1 = Path().apply {
                moveTo(84f, 44f)
                cubicTo(92f, 34f, 96f, 26f, 98f, 18f)
            }
            drawPath(fork1, branchColor, style = Stroke(3.4f, cap = StrokeCap.Round))
            // Leaf sprout on lower stem
            drawSanctuaryLeaf(Offset(86f, 46f), angleDeg = -64f, scale = 0.65f)
            if (tier >= 2) {
                val outerFork = Path().apply {
                    moveTo(76f, 32f)
                    cubicTo(62f, 28f, 52f, 24f, 46f, 16f)
                }
                drawPath(outerFork, branchColor, style = Stroke(3.2f, cap = StrokeCap.Round))
                drawSanctuaryLeaf(Offset(76f, 31f), angleDeg = 22f, scale = 0.6f)
                drawCircle(StarBright, 2.8f, Offset(68f, 18f))
            }
            if (tier >= 3) {
                drawCircle(tipHighlight, 3.6f, Offset(68f, 18f))
                drawCircle(tipHighlight, 3f, Offset(98f, 18f))
                drawCircle(tipHighlight, 3f, Offset(46f, 16f))
            }
        }
        if (left) block() else scale(-1f, 1f, Offset(120f, 0f), block)
    }
    oneSide(true)
    oneSide(false)
}

private fun DrawScope.drawSanctuaryLeaf(base: Offset, angleDeg: Float, scale: Float = 1f) {
    translate(base.x, base.y) {
        rotate(angleDeg, Offset.Zero) {
            scale(scale, scale, Offset.Zero) {
                val leaf = Path().apply {
                    moveTo(0f, 0f)
                    cubicTo(-13f, -10f, -12f, -26f, 0f, -32f)
                    cubicTo(12f, -26f, 13f, -10f, 0f, 0f)
                    close()
                }
                drawPath(
                    leaf,
                    Brush.linearGradient(
                        listOf(SpiritLeafDeep, SpiritLeafLight),
                        start = Offset(0f, 0f),
                        end = Offset(0f, -32f),
                    ),
                )
                drawLine(SpiritLeafVein.copy(alpha = 0.78f), Offset(0f, -3f), Offset(0f, -27f), 1.6f, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawSanctuaryFace(
    leftEye: Offset,
    rightEye: Offset,
    blushY: Float,
    nose: Offset,
    mood: CreatureMood,
    motion: Float,
    reducedMotion: Boolean,
) {
    val blinking = !reducedMotion && motion > 0.92f
    val asleep = mood == CreatureMood.SLEEPING || blinking
    val joyful = mood == CreatureMood.CELEBRATING

    for (eye in listOf(leftEye, rightEye)) {
        if (asleep) {
            drawArc(
                SpiritEspresso,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(eye.x - 10f, eye.y - 3f),
                size = Size(20f, 11f),
                style = Stroke(2.8f, cap = StrokeCap.Round),
            )
        } else if (joyful) {
            drawArc(
                SpiritEspresso,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(eye.x - 10f, eye.y - 6f),
                size = Size(20f, 13f),
                style = Stroke(3f, cap = StrokeCap.Round),
            )
        } else {
            drawOval(SpiritEspresso, Offset(eye.x - 10f, eye.y - 12f), Size(20f, 25f))
            drawOval(SpiritIrisHoney.copy(alpha = 0.75f), Offset(eye.x - 7.5f, eye.y - 3f), Size(15f, 13f))
            drawCircle(SpiritEspresso, 5.8f, Offset(eye.x, eye.y - 1f))
            drawCircle(Color.White, 3.8f, Offset(eye.x - 3.5f, eye.y - 6.5f))
            drawCircle(Color.White, 1.7f, Offset(eye.x + 3.8f, eye.y + 3.5f))
        }
    }

    if (mood == CreatureMood.THINKING) {
        drawArc(
            SpiritEspresso.copy(alpha = 0.7f),
            startAngle = 205f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(rightEye.x - 10f, rightEye.y - 18f),
            size = Size(18f, 8f),
            style = Stroke(1.8f, cap = StrokeCap.Round),
        )
    }

    // Soft apricot blush
    drawOval(SpiritBlush.copy(alpha = 0.55f), Offset(leftEye.x - 18f, blushY), Size(19f, 9f))
    drawOval(SpiritBlush.copy(alpha = 0.55f), Offset(rightEye.x - 1f, blushY), Size(19f, 9f))

    // Delicate nose & gentle smile
    drawOval(SpiritEspresso, Offset(nose.x - 2.6f, nose.y - 1.5f), Size(5.2f, 3.6f))
    drawArc(
        SpiritEspresso,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(nose.x - 8f, nose.y + 1f),
        size = Size(16f, 8f),
        style = Stroke(1.7f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, glowRadius: Float) {
    drawCircle(
        Brush.radialGradient(
            listOf(StarGold.copy(alpha = 0.42f), Color.Transparent),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )
    val star = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius * 0.88f, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius * 0.88f, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(
        star,
        Brush.radialGradient(listOf(StarBright, StarGold, StarAmber), center = center, radius = radius),
    )
}

private fun DrawScope.drawMoodSparkles(mood: CreatureMood, sleepingOffset: Offset) {
    when (mood) {
        CreatureMood.CELEBRATING -> {
            drawFourPointStar(Offset(44f, 64f), radius = 10f, glowRadius = 16f)
            drawFourPointStar(Offset(194f, 62f), radius = 11f, glowRadius = 18f)
            drawFourPointStar(Offset(180f, 114f), radius = 7f, glowRadius = 12f)
        }
        CreatureMood.WAVING -> {
            drawFourPointStar(Offset(192f, 92f), radius = 9f, glowRadius = 15f)
            drawFourPointStar(Offset(48f, 82f), radius = 6.5f, glowRadius = 11f)
        }
        CreatureMood.SLEEPING -> {
            drawCircle(StarGold.copy(alpha = 0.65f), 4f, sleepingOffset)
            drawCircle(StarBright.copy(alpha = 0.55f), 2.6f, Offset(sleepingOffset.x + 12f, sleepingOffset.y - 12f))
        }
        CreatureMood.THINKING -> {
            drawCircle(StarGold.copy(alpha = 0.72f), 4.5f, Offset(174f, 64f))
            drawFourPointStar(Offset(190f, 48f), radius = 7.5f, glowRadius = 12f)
        }
        CreatureMood.IDLE -> Unit
    }
}

@Composable
fun WorldLandscape(modifier: Modifier = Modifier, night: Boolean = false, unlocked: Int = 1) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Botanical Sanctuary sky gradient
        drawRect(
            Brush.verticalGradient(
                if (night) listOf(Color(0xFF0E2017), Color(0xFF1A3729), Color(0xFF2B513D))
                else listOf(Color(0xFFE5EFE7), Color(0xFFF3F0E4), Color(0xFFDBE8DC))
            )
        )
        // Warm sun / moon glow
        val orbCenter = Offset(w * 0.78f, h * 0.19f)
        drawCircle(
            Brush.radialGradient(
                listOf((if (night) Color(0xFFF6E6BA) else Color(0xFFFFECC0)).copy(alpha = 0.45f), Color.Transparent),
                center = orbCenter,
                radius = w * 0.16f,
            ),
            radius = w * 0.16f,
            center = orbCenter,
        )
        drawCircle(if (night) Color(0xFFF7E8BD) else Color(0xFFFCE4A4), w * 0.072f, orbCenter)

        if (night) {
            drawFourPointStar(Offset(w * 0.34f, h * 0.16f), radius = w * 0.015f, glowRadius = w * 0.03f)
            drawFourPointStar(Offset(w * 0.56f, h * 0.12f), radius = w * 0.012f, glowRadius = w * 0.025f)
        }

        fun mountain(x: Float, y: Float, width: Float, color: Color) {
            drawPath(
                Path().apply {
                    moveTo(x - width / 2f, h * 0.78f)
                    cubicTo(x - width * 0.3f, y + h * 0.14f, x - width * 0.17f, y, x, y)
                    cubicTo(x + width * 0.17f, y, x + width * 0.3f, y + h * 0.14f, x + width / 2f, h * 0.78f)
                    close()
                },
                color,
            )
        }
        mountain(w * 0.67f, h * 0.22f, w * 0.67f, if (night) Color(0xFF214133) else Color(0xFF93AC9D))
        mountain(w * 0.88f, h * 0.36f, w * 0.6f, if (night) Color(0xFF1A3529) else Color(0xFF799787))

        // Layered misty sanctuary ridges & sunlit forest stream
        drawOval(if (night) Color(0xFF214132) else Color(0xFF83A58E), Offset(-w * 0.4f, h * 0.54f), Size(w * 1.5f, h * 0.65f))
        drawOval(if (night) Color(0xFF1A3528) else Color(0xFF608568), Offset(w * 0.35f, h * 0.59f), Size(w, h * 0.6f))
        drawOval(if (night) Color(0xFF315A50) else Color(0xFFA7CBC2), Offset(w * 0.41f, h * 0.7f), Size(w * 0.7f, h * 0.3f))
        drawOval(if (night) Color(0xFF13291E) else Color(0xFF42674A), Offset(-w * 0.3f, h * 0.77f), Size(w * 1.2f, h * 0.5f))

        // Left framing sanctuary tree
        drawPath(
            Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.2f, 0f)
                cubicTo(w * 0.1f, h * 0.4f, w * 0.28f, h * 0.48f, w * 0.13f, h)
                lineTo(0f, h)
                close()
            },
            if (night) Color(0xFF3E3326) else Color(0xFF5D4E3D),
        )
        for (i in 0..6) {
            drawCircle(
                if (night) Color(0xFF1C3A29) else Color(0xFF466C48),
                w * 0.17f,
                Offset(w * i * 0.09f, h * 0.035f + (i % 2) * h * 0.06f),
            )
        }

        // Milestone 1: Cozy Botanical Cottage
        if (unlocked >= 1) {
            drawRoundRect(
                if (night) Color(0xFFB3A389) else Color(0xFFEBE0C8),
                Offset(w * 0.6f, h * 0.55f),
                Size(w * 0.19f, h * 0.17f),
                CornerRadius(7f),
            )
            drawPath(
                Path().apply {
                    moveTo(w * 0.56f, h * 0.56f)
                    lineTo(w * 0.695f, h * 0.43f)
                    lineTo(w * 0.83f, h * 0.56f)
                    close()
                },
                if (night) Color(0xFF284737) else Color(0xFF4A6B52),
            )
            drawRoundRect(Color(0xFF665141), Offset(w * 0.68f, h * 0.63f), Size(w * 0.05f, h * 0.09f), CornerRadius(6f))
            drawRect(Color(0xFFF6DF9A), Offset(w * 0.62f, h * 0.59f), Size(w * 0.04f, h * 0.04f))
        }

        // Milestone 2: Sanctuary Wildflowers & Golden Light
        if (unlocked >= 2) {
            for (i in 0..13) {
                val x = w * (0.2f + i * 0.04f)
                val y = h * (0.87f + (i % 3) * 0.035f)
                drawLine(Color(0xFF355C45), Offset(x, y), Offset(x, y - h * 0.035f), 2f)
                drawCircle(
                    if (i % 2 == 0) Color(0xFFF9F4E4) else Color(0xFFF3CE7A),
                    w * 0.0095f,
                    Offset(x, y - h * 0.035f),
                )
            }
        }
    }
}
