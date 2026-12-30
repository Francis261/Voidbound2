package com.example.voidbound.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.voidbound.engine.world.HudState
import com.example.voidbound.engine.world.PromptAction
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sleek horizontal landscape First-Person HUD with center reticle crosshair,
 * top vital gauges (HP, Shield, Lamp, Stamina), quick 3D navigation buttons
 * (Gear, Arsenal, Store, Pause), portal compass, and interaction prompt.
 */
@Composable
fun HudOverlay(
    hud: HudState,
    onPause: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenArsenal: () -> Unit,
    onOpenStore: () -> Unit,
    onInteractPromptClick: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Damage crimson screen vignette
        if (hud.damageFlash > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, CrimsonThreat.copy(alpha = hud.damageFlash * 0.55f))
                        )
                    ),
            )
        }

        // First-Person micro crosshair reticle centered in screen
        Canvas(modifier = Modifier.align(Alignment.Center).size(34.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val col = if (hud.crosshairLocked) CrimsonThreat else StarlightWhite.copy(alpha = 0.55f)
            val gap = if (hud.crosshairLocked) 5.dp.toPx() else 7.dp.toPx()
            val len = 5.dp.toPx()
            drawCircle(if (hud.crosshairLocked) CrimsonThreat else LanternGold.copy(alpha = 0.85f), 2.dp.toPx(), c)
            drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), 1.4.dp.toPx())
            drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), 1.4.dp.toPx())
            drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), 1.4.dp.toPx())
            drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), 1.4.dp.toPx())
        }

        // Landscape Top Command Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left: Vitality / Shield / Lamp / Weapon chip
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!hud.isInterior) CompassPip(hud.portalBearingDeg)
                    Column {
                        Text(
                            text = "${hud.locationName.uppercase()}  •  ${hud.planet.displayName}",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                            color = StarlightWhite.copy(alpha = 0.92f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudBar("HP", (hud.hp / hud.maxHp).coerceIn(0f, 1f), if (hud.hp < 30f) CrimsonThreat else HealthEmerald)
                            HudBar("SH", (hud.shield / hud.maxShield).coerceIn(0f, 1f), StaminaSky)
                            HudBar("LT", (hud.lampEnergy / 100f).coerceIn(0f, 1f), LanternAmber)
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniCounter(Icons.Rounded.Toll, hud.coins, LanternGold)
                    MiniCounter(Icons.Rounded.Diamond, hud.crystals, PortalCyan)
                    MiniCounter(Icons.Rounded.AutoAwesome, hud.relics, RelicViolet)
                    Text(
                        text = hud.equippedWeapon.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color(hud.equippedWeapon.accentRgb[0], hud.equippedWeapon.accentRgb[1], hud.equippedWeapon.accentRgb[2]),
                    )
                    Text(
                        text = "${hud.fps} FPS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MistGrey.copy(alpha = 0.65f),
                    )
                }
            }

            // Right: Real 3D Quick-Access Console Pads (Store, Arsenal, Gear, Pause)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Game3DCircularPad(Icons.Rounded.Storefront, "SHOP", LanternGold, size = 48.dp, alpha = 0.88f, testTag = "hud_store_button", contentDescription = "Open Store", onClick = onOpenStore)
                Game3DCircularPad(Icons.Rounded.Security, "ARMS", PortalCyan, size = 48.dp, alpha = 0.88f, testTag = "hud_arsenal_button", contentDescription = "Open Arsenal", onClick = onOpenArsenal)
                Game3DCircularPad(Icons.Rounded.Backpack, "GEAR", RelicViolet, size = 48.dp, alpha = 0.88f, testTag = "inventory_button", contentDescription = stringResource(R.string.cd_inventory), onClick = onOpenInventory)
                Game3DCircularPad(Icons.Rounded.Pause, "MENU", StarlightWhite, size = 48.dp, alpha = 0.88f, testTag = "pause_button", contentDescription = stringResource(R.string.cd_pause), onClick = onPause)
            }
        }

        // Toast notification
        AnimatedVisibility(
            visible = hud.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 60.dp),
        ) {
            Text(
                text = hud.toastMessage.orEmpty(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = LanternGold,
                modifier = Modifier
                    .background(CarbonPanel.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .border(1.dp, LanternAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }

        // Contextual interaction prompt near doors / portals / collectibles / runes
        AnimatedVisibility(
            visible = hud.prompt.label.isNotBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 26.dp),
        ) {
            val isRune = hud.prompt.actionKind == PromptAction.CHARGE_RUNE
            val stroke = if (isRune) LanternAmber.copy(alpha = 0.78f) else PortalCyan.copy(alpha = 0.8f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarbonPanel.copy(alpha = 0.88f))
                    .border(1.2.dp, stroke, RoundedCornerShape(10.dp))
                    .clickable(enabled = !isRune, onClick = onInteractPromptClick)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("interaction_prompt"),
            ) {
                Icon(
                    imageVector = if (isRune) Icons.Rounded.Flare else Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = if (isRune) LanternGold else PortalCyan,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = hud.prompt.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = if (isRune) LanternGold else PortalCyan,
                )
            }
        }

        // Door / Portal fade overlay
        if (hud.fadeAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().background(VoidBlack.copy(alpha = hud.fadeAlpha.coerceIn(0f, 1f))))
        }
    }
}

@Composable
private fun HudBar(label: String, progress: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = color)
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(VoidBlack.copy(alpha = 0.7f))
                .border(0.8.dp, StarlightWhite.copy(alpha = 0.16f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun MiniCounter(icon: androidx.compose.ui.graphics.vector.ImageVector, count: Int, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = StarlightWhite.copy(alpha = 0.9f))
    }
}

@Composable
private fun CompassPip(bearingDeg: Float) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val r = size.minDimension * 0.45f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(VoidBlack.copy(alpha = 0.65f), r, c)
        drawCircle(PortalCyan.copy(alpha = 0.5f), r, c, style = Stroke(1.4.dp.toPx()))
        val rad = Math.toRadians((bearingDeg - 90f).toDouble()).toFloat()
        drawCircle(PortalCyan, 3.2.dp.toPx(), Offset(c.x + cos(rad) * (r * 0.72f), c.y + sin(rad) * (r * 0.72f)))
        drawCircle(LanternAmber.copy(alpha = 0.85f), 1.6.dp.toPx(), c)
    }
}
