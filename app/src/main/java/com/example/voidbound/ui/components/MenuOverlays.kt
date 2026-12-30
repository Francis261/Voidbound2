package com.example.voidbound.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.voidbound.engine.world.HudState
import com.example.voidbound.engine.world.ScreenMode

/**
 * Landscape Main Title Hub laid over the live animated first-person 3D scene
 * (showing the player's armored hand gripping the flickering lantern).
 */
@Composable
fun TitleMenuOverlay(
    hud: HudState,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onOpenPage: (ScreenMode) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        VoidBlack.copy(alpha = 0.86f),
                        VoidBlack.copy(alpha = 0.35f),
                        VoidBlack.copy(alpha = 0.72f),
                    )
                )
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Brand Wordmark + Primary Launch 3D Buttons
            Column(
                modifier = Modifier.weight(1f).padding(end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "VOIDBOUND",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp, letterSpacing = 8.sp),
                        color = StarlightWhite,
                    )
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(2.5.dp)
                            .background(Brush.horizontalGradient(listOf(LanternAmber, PortalCyan.copy(alpha = 0.2f)))),
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                        color = MistGrey,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.widthIn(max = 280.dp),
                ) {
                    if (hud.hasSave) {
                        Game3DButton(
                            text = "CONTINUE",
                            subText = hud.planet.displayName,
                            leadingIcon = Icons.Rounded.PlayArrow,
                            accent = LanternAmber,
                            primary = true,
                            testTag = "continue_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onContinue,
                        )
                    }
                    Game3DButton(
                        text = if (hud.hasSave) "NEW EXPEDITION" else "PLAY",
                        leadingIcon = Icons.Rounded.RocketLaunch,
                        accent = if (hud.hasSave) PortalCyan else LanternAmber,
                        primary = !hud.hasSave,
                        testTag = "new_game_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNewGame,
                    )
                }
            }

            // Right: Full-Game Navigation Deck using real 3D metallic buttons
            Column(
                modifier = Modifier.width(248.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CurrencyChip(Icons.Rounded.Toll, hud.coins, LanternGold, Modifier.weight(1f))
                    CurrencyChip(Icons.Rounded.Diamond, hud.crystals, PortalCyan, Modifier.weight(1f))
                }
                Game3DButton("ARSENAL", PortalCyan, Modifier.fillMaxWidth(), Icons.Rounded.Security, height = 48.dp, testTag = "title_arsenal_button") {
                    onOpenPage(ScreenMode.ARSENAL)
                }
                Game3DButton("STORE", LanternGold, Modifier.fillMaxWidth(), Icons.Rounded.Storefront, height = 48.dp, testTag = "title_store_button") {
                    onOpenPage(ScreenMode.STORE)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Game3DButton("STARMAP", RelicViolet, Modifier.weight(1f), Icons.Rounded.Public, height = 48.dp, testTag = "title_starmap_button") {
                        onOpenPage(ScreenMode.PORTAL_SELECT)
                    }
                    Game3DButton("CODEX", HealthEmerald, Modifier.weight(1f), Icons.Rounded.MenuBook, height = 48.dp, testTag = "title_codex_button") {
                        onOpenPage(ScreenMode.CODEX)
                    }
                }
                Game3DButton("SETTINGS", MistGrey, Modifier.fillMaxWidth(), Icons.Rounded.Settings, height = 48.dp, testTag = "title_settings_button") {
                    onOpenPage(ScreenMode.SETTINGS)
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    hud: HudState,
    onResume: () -> Unit,
    onOpenPage: (ScreenMode) -> Unit,
    onQuitToTitle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.78f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Game3DConsolePanel(
            accent = LanternAmber,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).heightIn(max = 330.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeader(
                    title = "EXPEDITION PAUSED",
                    subtitle = "${hud.planet.displayName}  •  ${hud.locationName.uppercase()}",
                    hud = hud,
                    onClose = onResume,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Game3DButton("RESUME MISSION", LanternAmber, Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow, primary = true, testTag = "resume_button", onClick = onResume)
                        Game3DButton("GEAR & UPGRADES", HealthEmerald, Modifier.fillMaxWidth(), Icons.Rounded.Backpack, testTag = "pause_inventory_button") { onOpenPage(ScreenMode.INVENTORY) }
                        Game3DButton("SAVE & EXIT", CrimsonThreat, Modifier.fillMaxWidth(), Icons.Rounded.ExitToApp, testTag = "quit_button", onClick = onQuitToTitle)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Game3DButton("ARSENAL", PortalCyan, Modifier.fillMaxWidth(), Icons.Rounded.Security, testTag = "pause_arsenal_button") { onOpenPage(ScreenMode.ARSENAL) }
                        Game3DButton("STORE", LanternGold, Modifier.fillMaxWidth(), Icons.Rounded.Storefront, testTag = "pause_store_button") { onOpenPage(ScreenMode.STORE) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Game3DButton("CODEX", RelicViolet, Modifier.weight(1f), Icons.Rounded.MenuBook, testTag = "pause_codex_button") { onOpenPage(ScreenMode.CODEX) }
                            Game3DButton("CONFIG", MistGrey, Modifier.weight(1f), Icons.Rounded.Settings, testTag = "pause_settings_button") { onOpenPage(ScreenMode.SETTINGS) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    onRespawn: () -> Unit,
    onTitle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.86f)),
        contentAlignment = Alignment.Center,
    ) {
        Game3DConsolePanel(
            accent = CrimsonThreat,
            modifier = Modifier.width(420.dp).height(240.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Text("LIGHT EXTINGUISHED", style = MaterialTheme.typography.headlineMedium, color = CrimsonThreat)
                Text("THE VOID CONSUMED YOUR SIGNAL", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Game3DButton("RELIGHT", LanternAmber, Modifier.weight(1f), Icons.Rounded.LocalFireDepartment, primary = true, testTag = "respawn_button", onClick = onRespawn)
                    Game3DButton("MAIN HUB", MistGrey, Modifier.weight(1f), Icons.Rounded.Home, testTag = "gameover_title_button", onClick = onTitle)
                }
            }
        }
    }
}
