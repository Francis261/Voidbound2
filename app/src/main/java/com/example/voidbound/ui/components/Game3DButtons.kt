package com.example.voidbound.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Chamfered 3D extruded metallic game button (AAA sci-fi console style).
 * Physically depresses downward into its recessed socket when pressed, with
 * 3D bottom extrusion, top specular sheen, corner rivets, and LED indicator strip.
 */
@Composable
fun Game3DButton(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    subText: String? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    testTag: String = "",
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val depthDp by animateDpAsState(
        targetValue = if (pressed || !enabled) 1.dp else 6.dp,
        animationSpec = spring(stiffness = 900f),
        label = "btn3dDepth",
    )
    val pressOffsetDp by animateDpAsState(
        targetValue = if (pressed) 5.dp else 0.dp,
        animationSpec = spring(stiffness = 900f),
        label = "btn3dOffset",
    )

    val effectiveAccent = if (enabled) accent else DuskGrey

    Box(
        modifier = modifier
            .height(height.coerceAtLeast(48.dp) + 6.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cut = 11.dp.toPx()
            val extrude = depthDp.toPx()
            val topY = pressOffsetDp.toPx()
            val faceH = size.height - 6.dp.toPx()
            val w = size.width

            fun chamferPath(yOffset: Float, h: Float, inset: Float = 0f): Path = Path().apply {
                val x0 = inset; val x1 = w - inset
                val y0 = yOffset + inset; val y1 = yOffset + h - inset
                val c = (cut - inset * 0.5f).coerceAtLeast(2f)
                moveTo(x0 + c, y0)
                lineTo(x1 - c, y0)
                lineTo(x1, y0 + c)
                lineTo(x1, y1 - c)
                lineTo(x1 - c, y1)
                lineTo(x0 + c, y1)
                lineTo(x0, y1 - c)
                lineTo(x0, y0 + c)
                close()
            }

            // Cast ambient drop shadow beneath the extruded base
            drawPath(
                path = chamferPath(topY + extrude + 2.dp.toPx(), faceH, inset = 0f),
                color = Color.Black.copy(alpha = 0.65f),
            )

            // Thick 3D extruded metallic lower bevel wall
            val baseColor = if (primary && enabled) {
                Color(effectiveAccent.red * 0.36f, effectiveAccent.green * 0.34f, effectiveAccent.blue * 0.30f, 1f)
            } else {
                Color(0xFF0A0E16)
            }
            drawPath(
                path = chamferPath(topY + extrude, faceH),
                color = baseColor,
            )
            drawPath(
                path = chamferPath(topY + extrude, faceH),
                color = effectiveAccent.copy(alpha = 0.32f),
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Top metallic face with vertical lighting gradient
            val topGrad = if (primary && enabled) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(effectiveAccent.red * 0.98f, effectiveAccent.green * 0.95f, effectiveAccent.blue * 0.85f, 1f),
                        Color(effectiveAccent.red * 0.72f, effectiveAccent.green * 0.68f, effectiveAccent.blue * 0.58f, 1f),
                    ),
                    startY = topY,
                    endY = topY + faceH,
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF283448), Color(0xFF141B28), Color(0xFF0D131D)),
                    startY = topY,
                    endY = topY + faceH,
                )
            }
            drawPath(path = chamferPath(topY, faceH), brush = topGrad)

            // Upper specular edge sheen
            drawLine(
                color = Color.White.copy(alpha = if (primary) 0.55f else 0.28f),
                start = Offset(cut + 2f, topY + 1.5.dp.toPx()),
                end = Offset(w - cut - 2f, topY + 1.5.dp.toPx()),
                strokeWidth = 1.6.dp.toPx(),
            )

            // Recessed inner frame bevel
            drawPath(
                path = chamferPath(topY, faceH, inset = 3.5.dp.toPx()),
                color = effectiveAccent.copy(alpha = if (primary) 0.65f else 0.42f),
                style = Stroke(width = 1.0.dp.toPx()),
            )

            // Outer chamfer steel outline
            drawPath(
                path = chamferPath(topY, faceH),
                color = Color.Black.copy(alpha = 0.85f),
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // Glowing LED edge strip on left side
            drawLine(
                color = effectiveAccent.copy(alpha = if (enabled) 0.95f else 0.2f),
                start = Offset(cut * 0.75f, topY + 10.dp.toPx()),
                end = Offset(cut * 0.75f, topY + faceH - 10.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
            )

            // Machined metallic corner rivets
            val rivetColor = Color.White.copy(alpha = if (primary) 0.35f else 0.25f)
            val rx = w - 12.dp.toPx()
            drawCircle(rivetColor, 1.8.dp.toPx(), Offset(rx, topY + 8.dp.toPx()))
            drawCircle(rivetColor, 1.8.dp.toPx(), Offset(rx, topY + faceH - 8.dp.toPx()))
        }

        // Button text & icon positioned atop the moving face
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height.coerceAtLeast(48.dp))
                .offset(y = pressOffsetDp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (primary && enabled) VoidBlack else effectiveAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp,
                        fontSize = 12.sp,
                    ),
                    color = if (primary && enabled) VoidBlack else if (enabled) StarlightWhite else DuskGrey,
                )
                if (!subText.isNullOrBlank()) {
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                        color = if (primary && enabled) VoidBlack.copy(alpha = 0.72f) else MistGrey,
                    )
                }
            }
        }
    }
}

/**
 * Tactile 3D extruded cylindrical puck button for landscape combat & action pads.
 * Looks like a physical lit arcade/cockpit switch sitting inside a recessed steel socket.
 */
@Composable
fun Game3DCircularPad(
    icon: ImageVector,
    label: String,
    accent: Color,
    size: Dp = 56.dp,
    active: Boolean = false,
    alpha: Float = 0.92f,
    testTag: String = "",
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftY by animateDpAsState(
        targetValue = if (pressed) 4.dp else 0.dp,
        animationSpec = spring(stiffness = 950f),
        label = "puckShift",
    )

    Box(
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp) + 6.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = (size.toPx() * 0.46f)
            val cx = this.size.width * 0.5f
            val baseCy = this.size.height * 0.5f + 3.dp.toPx()
            val topCy = this.size.height * 0.5f - 1.dp.toPx() + shiftY.toPx()

            // Outer recessed metallic socket ring
            drawCircle(
                color = Color.Black.copy(alpha = 0.65f * alpha),
                radius = r + 3.5.dp.toPx(),
                center = Offset(cx, baseCy + 1.5.dp.toPx()),
            )
            // Extruded cylindrical skirt
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A2232).copy(alpha = alpha), Color(0xFF070A10).copy(alpha = alpha))
                ),
                radius = r,
                center = Offset(cx, baseCy),
            )
            // Top beveled metallic button cap
            val capGrad = if (active) {
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.65f * alpha),
                        Color(0xFF1E2A3D).copy(alpha = 0.95f * alpha),
                    ),
                    center = Offset(cx, topCy - r * 0.25f),
                    radius = r * 1.15f,
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF33425A).copy(alpha = 0.92f * alpha),
                        Color(0xFF161E2C).copy(alpha = 0.94f * alpha),
                    ),
                    startY = topCy - r,
                    endY = topCy + r,
                )
            }
            drawCircle(brush = capGrad, radius = r - 1.dp.toPx(), center = Offset(cx, topCy))

            // Specular glass dome arc on upper face
            drawArc(
                color = Color.White.copy(alpha = 0.34f * alpha),
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.72f, topCy - r * 0.72f),
                size = androidx.compose.ui.geometry.Size(r * 1.44f, r * 1.44f),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Glowing LED bezel ring
            drawCircle(
                color = accent.copy(alpha = (if (active) 0.95f else 0.55f) * alpha),
                radius = r - 2.2.dp.toPx(),
                center = Offset(cx, topCy),
                style = Stroke(width = if (active) 2.2.dp.toPx() else 1.4.dp.toPx()),
            )
        }
        Column(
            modifier = Modifier.offset(y = shiftY - 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accent.copy(alpha = alpha),
                modifier = Modifier.size((size.value * 0.38f).dp.coerceIn(18.dp, 28.dp)),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                color = StarlightWhite.copy(alpha = 0.9f * alpha),
            )
        }
    }
}

/** Armored chamfered 3D console panel frame for full-screen game pages. */
@Composable
fun Game3DConsolePanel(
    accent: Color = LanternAmber,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cut = 14.dp.toPx()
            val w = size.width
            val h = size.height
            val outer = Path().apply {
                moveTo(cut, 0f); lineTo(w - cut, 0f); lineTo(w, cut); lineTo(w, h - cut)
                lineTo(w - cut, h); lineTo(cut, h); lineTo(0f, h - cut); lineTo(0f, cut); close()
            }
            drawPath(outer, brush = Brush.verticalGradient(listOf(Color(0xEE141C2B), Color(0xF2080C14))))
            drawPath(outer, color = accent.copy(alpha = 0.45f), style = Stroke(width = 1.6.dp.toPx()))
            // Top illuminated bevel highlight
            drawLine(
                color = accent.copy(alpha = 0.85f),
                start = Offset(cut + 8.dp.toPx(), 1.dp.toPx()),
                end = Offset(w * 0.45f, 1.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
            )
            // Corner bolt heads
            val bOff = 12.dp.toPx()
            val boltCol = Color.White.copy(alpha = 0.25f)
            drawCircle(boltCol, 2.2.dp.toPx(), Offset(bOff + 4f, bOff + 4f))
            drawCircle(boltCol, 2.2.dp.toPx(), Offset(w - bOff - 4f, bOff + 4f))
            drawCircle(boltCol, 2.2.dp.toPx(), Offset(bOff + 4f, h - bOff - 4f))
            drawCircle(boltCol, 2.2.dp.toPx(), Offset(w - bOff - 4f, h - bOff - 4f))
        }
        Box(modifier = Modifier.fillMaxSize().padding(14.dp), content = content)
    }
}
