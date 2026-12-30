package com.example.voidbound.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import com.example.R
import com.example.ui.theme.*
import com.example.voidbound.engine.world.HudState
import com.example.voidbound.engine.world.LampMode
import com.example.voidbound.engine.world.PromptAction
import kotlin.math.hypot

/**
 * Landscape First-Person Touch Controls using real 3D beveled hardware pads:
 * - Left half: virtual strafing/movement thumbstick
 * - Right half: free 360° first-person look drag area (yaw & pitch)
 * - Right-bottom cluster: 3D circular pads for ATTACK/FIRE, PULSE, LAMP, ACT, RUN, JUMP
 */
@Composable
fun VirtualControlsLayer(
    hud: HudState,
    onMoveInput: (Float, Float) -> Unit,
    onCameraDrag: (Float, Float) -> Unit,
    onSprintToggle: (Boolean) -> Unit,
    onJump: () -> Unit,
    onInteract: () -> Unit,
    onAttack: () -> Unit,
    onPulse: () -> Unit,
    onCycleLamp: () -> Unit,
) {
    var joyCenter by remember { mutableStateOf(Offset.Zero) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    var joyActive by remember { mutableStateOf(false) }
    val alpha = hud.controlOpacity.coerceIn(0.35f, 1.0f)

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left: First-person strafe/move thumbstick zone
            Box(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .testTag("joystick_zone")
                    .pointerInput(Unit) {
                        val maxR = 110f
                        detectDragGestures(
                            onDragStart = { start ->
                                joyCenter = start
                                joyKnob = Offset.Zero
                                joyActive = true
                            },
                            onDragEnd = {
                                joyActive = false
                                joyKnob = Offset.Zero
                                onMoveInput(0f, 0f)
                            },
                            onDragCancel = {
                                joyActive = false
                                joyKnob = Offset.Zero
                                onMoveInput(0f, 0f)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val delta = change.position - joyCenter
                                val dist = hypot(delta.x, delta.y)
                                val clamped = if (dist > maxR) Offset(delta.x / dist * maxR, delta.y / dist * maxR) else delta
                                joyKnob = clamped
                                onMoveInput(clamped.x / maxR, -clamped.y / maxR)
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseCenter = if (joyActive) joyCenter else Offset(96.dp.toPx(), size.height - 92.dp.toPx())
                    // 3D recessed stick housing
                    drawCircle(Color.Black.copy(alpha = 0.48f * alpha), radius = 58.dp.toPx(), center = baseCenter)
                    drawCircle(
                        color = (if (joyActive) LanternAmber else StarlightWhite).copy(alpha = (if (joyActive) 0.72f else 0.25f) * alpha),
                        radius = 58.dp.toPx(),
                        center = baseCenter,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    // 3D metallic knob puck
                    val knobCenter = baseCenter + joyKnob
                    drawCircle(Color.Black.copy(alpha = 0.65f * alpha), radius = 24.dp.toPx(), center = knobCenter + Offset(0f, 3.dp.toPx()))
                    drawCircle(
                        color = (if (joyActive) LanternAmber else Color(0xFF425470)).copy(alpha = 0.85f * alpha),
                        radius = 22.dp.toPx(),
                        center = knobCenter,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.35f * alpha),
                        radius = 19.dp.toPx(),
                        center = knobCenter,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }
            }

            // Right: First-person free look drag surface (yaw & pitch)
            Box(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .testTag("camera_drag_zone")
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onCameraDrag(dragAmount.x, dragAmount.y)
                        }
                    },
            )
        }

        // Left-bottom subtle Sprint lock 3D pad above thumbstick corner
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .safeDrawingPadding()
                .padding(start = 18.dp, bottom = 148.dp),
        ) {
            Game3DCircularPad(
                icon = Icons.Rounded.DirectionsRun,
                label = "RUN",
                accent = if (hud.isSprinting) StaminaSky else MistGrey,
                size = 48.dp,
                active = hud.isSprinting,
                alpha = alpha,
                testTag = "run_button",
                contentDescription = stringResource(R.string.cd_run),
                onClick = { onSprintToggle(!hud.isSprinting) },
            )
        }

        // Right-bottom ergonomic landscape 3D tactile action cluster
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(end = 18.dp, bottom = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Secondary utility column
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (hud.prompt.actionKind != PromptAction.NONE && hud.prompt.actionKind != PromptAction.CHARGE_RUNE) {
                    Game3DCircularPad(
                        icon = Icons.Rounded.TouchApp,
                        label = "ACT",
                        accent = PortalCyan,
                        size = 54.dp,
                        active = true,
                        alpha = alpha,
                        testTag = "interact_button",
                        contentDescription = stringResource(R.string.cd_interact),
                        onClick = onInteract,
                    )
                }
                Game3DCircularPad(
                    icon = Icons.Rounded.WbTwilight,
                    label = hud.lampMode.label,
                    accent = when (hud.lampMode) {
                        LampMode.FLARE -> LanternGold
                        LampMode.NORMAL -> LanternAmber
                        LampMode.DIM -> DuskGrey
                    },
                    size = 50.dp,
                    active = hud.lampMode == LampMode.FLARE,
                    alpha = alpha,
                    testTag = "lamp_mode_button",
                    contentDescription = stringResource(R.string.cd_lamp_mode),
                    onClick = onCycleLamp,
                )
            }

            // Combat & Pulse column
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Game3DCircularPad(
                    icon = Icons.Rounded.Flare,
                    label = "PULSE",
                    accent = if (hud.pulseCooldown > 0f) DuskGrey else LanternGold,
                    size = 52.dp,
                    active = hud.enemiesNearby && hud.pulseCooldown <= 0f,
                    alpha = alpha,
                    testTag = "pulse_button",
                    contentDescription = stringResource(R.string.cd_pulse),
                    onClick = onPulse,
                )
                Game3DCircularPad(
                    icon = Icons.Rounded.Bolt,
                    label = if (hud.equippedWeapon.category == "MELEE") "STRIKE" else "FIRE",
                    accent = Color(
                        hud.equippedWeapon.accentRgb[0],
                        hud.equippedWeapon.accentRgb[1],
                        hud.equippedWeapon.accentRgb[2],
                    ),
                    size = 66.dp,
                    active = hud.crosshairLocked || hud.attackCooldown <= 0f && hud.enemiesNearby,
                    alpha = alpha,
                    testTag = "attack_button",
                    contentDescription = "Use equipped weapon",
                    onClick = onAttack,
                )
            }

            // Jump pad tucked far right thumb reach
            Game3DCircularPad(
                icon = Icons.Rounded.KeyboardArrowUp,
                label = "JUMP",
                accent = StarlightWhite,
                size = 52.dp,
                active = false,
                alpha = alpha,
                testTag = "jump_button",
                contentDescription = stringResource(R.string.cd_jump),
                onClick = onJump,
            )
        }
    }
}
