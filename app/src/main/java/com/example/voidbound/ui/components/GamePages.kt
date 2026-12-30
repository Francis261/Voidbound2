package com.example.voidbound.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.voidbound.engine.world.*

@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    hud: HudState,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp), color = StarlightWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = LanternAmber)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CurrencyChip(Icons.Rounded.Toll, hud.coins, LanternGold)
            CurrencyChip(Icons.Rounded.Diamond, hud.crystals, PortalCyan)
            CurrencyChip(Icons.Rounded.AutoAwesome, hud.relics, RelicViolet)
            Game3DCircularPad(
                icon = Icons.Rounded.Close,
                label = "BACK",
                accent = MistGrey,
                size = 48.dp,
                testTag = "modal_close_button",
                contentDescription = "Close page",
                onClick = onClose,
            )
        }
    }
}

@Composable
fun CurrencyChip(
    icon: ImageVector,
    amount: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VoidBlack.copy(alpha = 0.65f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(amount.toString(), style = MaterialTheme.typography.labelSmall, color = StarlightWhite)
    }
}

/** Full-screen landscape ARSENAL page: browse, unlock, and equip 3D left-hand weapons. */
@Composable
fun ArsenalPage(
    hud: HudState,
    onSelectOrBuy: (WeaponDef) -> Unit,
    onClose: () -> Unit,
) {
    var selected by remember { mutableStateOf(hud.equippedWeapon) }
    val owned = selected.id in hud.ownedWeaponIds
    val equipped = selected == hud.equippedWeapon
    val accent = Color(selected.accentRgb[0], selected.accentRgb[1], selected.accentRgb[2])

    FullPageBackdrop(accent) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("ARSENAL ARMORY", "EQUIPPED: ${hud.equippedWeapon.displayName}", hud, onClose)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Left: Weapon list
                Column(
                    modifier = Modifier.weight(0.45f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WeaponDef.entries.forEach { w ->
                        val isSel = w == selected
                        val isOwn = w.id in hud.ownedWeaponIds
                        val isEq = w == hud.equippedWeapon
                        val wCol = Color(w.accentRgb[0], w.accentRgb[1], w.accentRgb[2])
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) wCol.copy(alpha = 0.2f) else VoidBlack.copy(alpha = 0.55f))
                                .border(1.4.dp, if (isSel) wCol else PanelStroke, RoundedCornerShape(10.dp))
                                .clickable { selected = w }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("weapon_item_${w.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(w.displayName, style = MaterialTheme.typography.labelLarge, color = if (isSel) wCol else StarlightWhite)
                                Text(w.category, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MistGrey)
                            }
                            Text(
                                text = when {
                                    isEq -> "EQUIPPED"
                                    isOwn -> "OWNED"
                                    else -> "${w.coinCost}C"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEq) HealthEmerald else if (isOwn) PortalCyan else LanternGold,
                            )
                        }
                    }
                }

                // Right: Selected weapon specs + 3D action button
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidBlack.copy(alpha = 0.52f))
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${selected.displayName}  •  ${selected.category}", style = MaterialTheme.typography.titleMedium, color = accent)
                        Text(selected.description, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Spacer(modifier = Modifier.height(4.dp))
                        StatBar("DAMAGE", (selected.damage / 75f).coerceIn(0f, 1f), "${selected.damage.toInt()} PWR", CrimsonThreat)
                        StatBar("RANGE", (selected.range / 25f).coerceIn(0f, 1f), "${selected.range.toInt()} M", PortalCyan)
                        StatBar("RATE", (1f - (selected.cooldown / 1.1f)).coerceIn(0.15f, 1f), "${String.format("%.2f", selected.cooldown)} S", LanternAmber)
                    }
                    Game3DButton(
                        text = when {
                            equipped -> "EQUIPPED"
                            owned -> "EQUIP WEAPON"
                            else -> "UNLOCK  (${selected.coinCost}C • ${selected.crystalCost} CR)"
                        },
                        leadingIcon = if (equipped) Icons.Rounded.CheckCircle else if (owned) Icons.Rounded.Security else Icons.Rounded.ShoppingCart,
                        accent = if (equipped) HealthEmerald else accent,
                        primary = !equipped,
                        enabled = !equipped,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "weapon_action_button",
                        onClick = { onSelectOrBuy(selected) },
                    )
                }
            }
        }
    }
}

/** Full-screen landscape STORE / EXCHANGE page. */
@Composable
fun StorePage(
    hud: HudState,
    onBuyOffer: (StoreOffer) -> Unit,
    onClose: () -> Unit,
) {
    FullPageBackdrop(LanternGold) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("VOID EXCHANGE STORE", "SUPPLIES, MATERIALS & RELIC KEYS", hud, onClose)
            val rows = StoreOffer.entries.chunked(2)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { offer ->
                            val affordable = hud.coins >= offer.coinCost && hud.crystals >= offer.crystalCost
                            val badgeCol = when (offer.category) {
                                "HEAL", "SUPPLY" -> HealthEmerald
                                "LIGHT" -> LanternAmber
                                "DEFENSE" -> StaminaSky
                                "ARTIFACT" -> RelicViolet
                                else -> PortalCyan
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VoidBlack.copy(alpha = 0.56f))
                                    .border(1.dp, badgeCol.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(offer.title, style = MaterialTheme.typography.labelLarge, color = StarlightWhite)
                                    Text(offer.badge, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = badgeCol)
                                }
                                Text(offer.subtitle, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                                Game3DButton(
                                    text = if (offer.crystalCost > 0) "${offer.coinCost}C + ${offer.crystalCost} CR" else "${offer.coinCost} COINS",
                                    accent = if (affordable) badgeCol else DuskGrey,
                                    primary = affordable,
                                    height = 48.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "store_buy_${offer.id}",
                                    onClick = { onBuyOffer(offer) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Full-screen landscape GEAR & UPGRADES page. */
@Composable
fun InventoryPage(
    hud: HudState,
    onUseMedCell: () -> Unit,
    onUpgradeLamp: () -> Unit,
    onUpgradeVitality: () -> Unit,
    onUpgradeShield: () -> Unit,
    onUpgradeStamina: () -> Unit,
    onClose: () -> Unit,
) {
    FullPageBackdrop(HealthEmerald) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("EXPEDITION GEAR", "RUNES SOLVED: ${hud.solvedRunes}/${hud.totalRunes}  •  DISCOVERED: ${hud.discoveredCount}", hud, onClose)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Left: Inventory items & consumables
                Column(modifier = Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GearStatTile("SHARDS", hud.lampShards, LanternAmber, Icons.Rounded.Bolt, Modifier.weight(1f))
                        GearStatTile("MED CELLS", hud.medCells, HealthEmerald, Icons.Rounded.Healing, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GearStatTile("HP", "${hud.hp.toInt()}/${hud.maxHp.toInt()}", HealthEmerald, Icons.Rounded.Favorite, Modifier.weight(1f))
                        GearStatTile("SHIELD", "${hud.shield.toInt()}/${hud.maxShield.toInt()}", StaminaSky, Icons.Rounded.Shield, Modifier.weight(1f))
                    }
                    if (hud.medCells > 0) {
                        Game3DButton(
                            text = "USE MED CELL (+45 HP)",
                            leadingIcon = Icons.Rounded.Healing,
                            accent = HealthEmerald,
                            primary = true,
                            enabled = hud.hp < hud.maxHp,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "use_medcell_button",
                            onClick = onUseMedCell,
                        )
                    }
                }

                // Right: 4 Upgrade Systems
                Column(
                    modifier = Modifier.weight(0.58f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Game3DButton("LANTERN CORE LV ${hud.lampUpgradeLevel}", LanternAmber, Modifier.fillMaxWidth(), Icons.Rounded.Flare, "Range & Pulse  •  1 Shard or ${hud.lampUpgradeLevel * 40}C", height = 50.dp, testTag = "upgrade_lamp_button", onClick = onUpgradeLamp)
                    Game3DButton("EXO VITALITY LV ${hud.vitalityUpgradeLevel}", HealthEmerald, Modifier.fillMaxWidth(), Icons.Rounded.Favorite, "+25 Max HP  •  1 Crystal or ${hud.vitalityUpgradeLevel * 35}C", height = 50.dp, testTag = "upgrade_vitality_button", onClick = onUpgradeVitality)
                    Game3DButton("EXO SHIELD LV ${hud.shieldUpgradeLevel}", StaminaSky, Modifier.fillMaxWidth(), Icons.Rounded.Shield, "+25 Max Shield  •  ${hud.shieldUpgradeLevel * 45}C", height = 50.dp, testTag = "upgrade_shield_button", onClick = onUpgradeShield)
                    Game3DButton("THRUSTERS LV ${hud.staminaUpgradeLevel}", PortalCyan, Modifier.fillMaxWidth(), Icons.Rounded.Speed, "+20 Stamina  •  ${hud.staminaUpgradeLevel * 35}C", height = 50.dp, testTag = "upgrade_stamina_button", onClick = onUpgradeStamina)
                }
            }
        }
    }
}

/** Full-screen landscape STARMAP / PORTAL PLANET SELECTOR page. */
@Composable
fun StarmapPage(
    hud: HudState,
    onTravel: (PlanetType) -> Unit,
    onClose: () -> Unit,
) {
    FullPageBackdrop(RelicViolet) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("STARMAP & PORTAL NEXUS", "SELECT SECTOR DESTINATION", hud, onClose)
            val rows = PlanetType.entries.chunked(2)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
                        pair.forEach { target ->
                            val isCurrent = target == hud.planet
                            val unlocked = target.requiredRelics <= hud.relics || target.id in hud.discoveredPlanets
                            val accent = Color(target.accentRgb[0], target.accentRgb[1], target.accentRgb[2])
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) accent.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.56f))
                                    .border(1.4.dp, if (isCurrent) accent else PanelStroke, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(if (unlocked) accent else DuskGrey))
                                    Text(target.displayName, style = MaterialTheme.typography.labelLarge, color = if (unlocked) StarlightWhite else DuskGrey)
                                }
                                Text(target.subtitle, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                                Game3DButton(
                                    text = if (isCurrent) "ACTIVE SECTOR" else if (unlocked) "WARP NOW" else "NEEDS ${target.requiredRelics} RELICS",
                                    accent = if (isCurrent) HealthEmerald else accent,
                                    primary = unlocked && !isCurrent,
                                    enabled = unlocked && !isCurrent,
                                    height = 48.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "portal_planet_${target.id}",
                                    onClick = { onTravel(target) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Full-screen landscape CODEX / BESTIARY & LORE page. */
@Composable
fun CodexPage(
    hud: HudState,
    onClose: () -> Unit,
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(filter) {
        if (filter == "ALL") VoidCodex.entries else VoidCodex.entries.filter { it.category == filter }
    }
    FullPageBackdrop(PortalCyan) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("EXPEDITION CODEX", "PLANETS, CREATURES & ARCHIVES", hud, onClose)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "PLANET", "CREATURE", "LORE").forEach { cat ->
                    Game3DButton(
                        text = cat,
                        accent = if (filter == cat) PortalCyan else MistGrey,
                        primary = filter == cat,
                        height = 48.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "codex_tab_$cat",
                        onClick = { filter = cat },
                    )
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val badgeCol = when (entry.threat) {
                        "EXTREME", "HIGH", "BOSS" -> CrimsonThreat
                        "MODERATE", "MEDIUM" -> LanternAmber
                        else -> PortalCyan
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VoidBlack.copy(alpha = 0.56f))
                            .border(1.dp, PanelStroke, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("${entry.title.uppercase()}  •  ${entry.subtitle}", style = MaterialTheme.typography.labelLarge, color = StarlightWhite)
                            Text(entry.description, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        }
                        Text(entry.threat, style = MaterialTheme.typography.labelSmall, color = badgeCol)
                    }
                }
            }
        }
    }
}

/** Full-screen landscape SETTINGS page. */
@Composable
fun SettingsPage(
    hud: HudState,
    onQualityChange: (GraphicsQuality) -> Unit,
    onShadowsToggle: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onFovChange: (Float) -> Unit,
    onInvertYToggle: (Boolean) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onMuteToggle: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    FullPageBackdrop(MistGrey) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeader("SYSTEM SETTINGS", "GRAPHICS, FIRST-PERSON CONTROLS & AUDIO", hud, onClose)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("GRAPHICS QUALITY", style = MaterialTheme.typography.labelSmall, color = LanternAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        GraphicsQuality.entries.forEach { q ->
                            Game3DButton(q.label, if (q == hud.graphicsQuality) LanternAmber else MistGrey, Modifier.weight(1f), primary = q == hud.graphicsQuality, height = 48.dp, testTag = "quality_${q.name.lowercase()}") { onQualityChange(q) }
                        }
                    }
                    ToggleRow("REAL-TIME LAMP SHADOWS", hud.shadowEnabled, "shadows_switch", onShadowsToggle)
                    SliderRow("FIELD OF VIEW  ${hud.fovDeg.toInt()}°", hud.fovDeg, 55f..84f, "fov_slider", onFovChange)
                }
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SliderRow("LOOK SENSITIVITY  ${String.format("%.1f", hud.touchSensitivity)}x", hud.touchSensitivity, 0.5f..1.8f, "sensitivity_slider", onSensitivityChange)
                    ToggleRow("INVERT LOOK Y-AXIS", hud.invertY, "invert_y_switch", onInvertYToggle)
                    SliderRow("CONTROL OPACITY  ${(hud.controlOpacity * 100).toInt()}%", hud.controlOpacity, 0.35f..1.0f, "opacity_slider", onOpacityChange)
                    ToggleRow("MUTE AUDIO", hud.audioMuted, "mute_switch", onMuteToggle)
                    if (!hud.audioMuted) {
                        SliderRow("MASTER VOLUME  ${(hud.audioVolume * 100).toInt()}%", hud.audioVolume, 0f..1f, "volume_slider", onVolumeChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullPageBackdrop(accent: Color, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.84f))
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Game3DConsolePanel(accent = accent, modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
private fun StatBar(label: String, progress: Float, valueText: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistGrey)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(VoidBlack),
        ) {
            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(progress).background(color))
        }
    }
}

@Composable
private fun GearStatTile(label: String, value: Any, accent: Color, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VoidBlack.copy(alpha = 0.56f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MistGrey)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, testTag: String, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = StarlightWhite)
        Switch(checked = checked, onCheckedChange = onToggle, modifier = Modifier.testTag(testTag))
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, testTag: String, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MistGrey)
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.testTag(testTag))
    }
}
