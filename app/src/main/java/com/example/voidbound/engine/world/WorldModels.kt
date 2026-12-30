package com.example.voidbound.engine.world

import com.example.voidbound.engine.graphics.Mesh
import com.example.voidbound.engine.math.Vec3

enum class GraphicsQuality(val label: String, val chunkRadius: Int, val maxParticles: Int, val shadows: Boolean, val qualityFloat: Float) {
    LOW("LOW", 1, 60, false, 0f),
    MEDIUM("MEDIUM", 1, 120, true, 1f),
    HIGH("HIGH", 2, 190, true, 2f),
}

enum class LampMode(val label: String, val rangeMult: Float, val intensityMult: Float, val coneMix: Float, val drainPerSec: Float) {
    DIM("DIM", 0.72f, 0.78f, 0.18f, -15f),
    NORMAL("STD", 1.0f, 1.22f, 0.44f, -4f),
    FLARE("FLARE", 1.55f, 1.85f, 0.72f, 16f),
}

enum class ItemType(val displayName: String, val rarity: String, val value: Int) {
    ANCIENT_COIN("Ancient Coin", "Common", 15),
    VOID_CRYSTAL("Void Crystal", "Rare", 40),
    ALIEN_RELIC("Alien Relic", "Mythic", 100),
    MED_CELL("Med Cell", "Supply", 0),
    LAMP_SHARD("Lamp Core Shard", "Rare", 60),
}

enum class WeaponStyle { BATON, BLADE, REPEATER, RAIL }

enum class WeaponDef(
    val id: String,
    val displayName: String,
    val category: String,
    val description: String,
    val damage: Float,
    val range: Float,
    val cooldown: Float,
    val coinCost: Int,
    val crystalCost: Int,
    val style: WeaponStyle,
    val accentRgb: FloatArray,
) {
    SHOCK_BATON(
        id = "shock_baton",
        displayName = "ARC BATON",
        category = "MELEE",
        description = "Standard expedition stun rod. Fast strikes push back stalkers.",
        damage = 22f,
        range = 3.2f,
        cooldown = 0.45f,
        coinCost = 0,
        crystalCost = 0,
        style = WeaponStyle.BATON,
        accentRgb = floatArrayOf(0.32f, 0.85f, 1.0f),
    ),
    VOID_BLADE(
        id = "void_blade",
        displayName = "ECLIPSE BLADE",
        category = "MELEE",
        description = "Superheated alloy edge forged for cleaving armored guardians.",
        damage = 42f,
        range = 3.7f,
        cooldown = 0.58f,
        coinCost = 75,
        crystalCost = 1,
        style = WeaponStyle.BLADE,
        accentRgb = floatArrayOf(0.95f, 0.45f, 0.25f),
    ),
    PLASMA_REPEATER(
        id = "plasma_repeater",
        displayName = "SOLAR PISTOL",
        category = "RANGED",
        description = "Fires concentrated amber bolts that illuminate and pierce darkness.",
        damage = 34f,
        range = 16.0f,
        cooldown = 0.42f,
        coinCost = 120,
        crystalCost = 2,
        style = WeaponStyle.REPEATER,
        accentRgb = floatArrayOf(1.0f, 0.78f, 0.28f),
    ),
    AETHER_RAIL(
        id = "aether_rail",
        displayName = "VOID LANCE",
        category = "HEAVY",
        description = "Long-range relic rail emitter capable of staggering boss demons.",
        damage = 68f,
        range = 24.0f,
        cooldown = 0.95f,
        coinCost = 210,
        crystalCost = 3,
        style = WeaponStyle.RAIL,
        accentRgb = floatArrayOf(0.72f, 0.45f, 1.0f),
    );

    companion object {
        fun fromId(id: String): WeaponDef = entries.find { it.id == id } ?: SHOCK_BATON
    }
}

enum class StoreOffer(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val coinCost: Int,
    val crystalCost: Int,
    val badge: String,
) {
    MED_PACK("med_pack", "MED CELL x2", "Restores +45 HP each on demand", "SUPPLY", 30, 0, "HEAL"),
    FLARE_CHARGE("flare_charge", "FLARE BATTERY", "Refills lamp to 100% + 1 Shard boost", "LIGHT", 45, 0, "POWER"),
    CRYSTAL_BUNDLE("crystal_bundle", "VOID CRYSTAL", "Rare alloy crystal for weapons & upgrades", "MATERIAL", 65, 0, "RARE"),
    SHIELD_OVERCHARGE("shield_boost", "SHIELD CELL", "Immediately restores +100% Exo Shield", "DEFENSE", 40, 0, "ARMOR"),
    LAMP_SHARD_PACK("shard_pack", "LAMP CORE SHARD", "Upgrades Lantern range & pulse blast", "LIGHT", 85, 1, "UPGRADE"),
    RELIC_CIPHER("relic_cipher", "ANCIENT RELIC", "Key artifact that unlocks sealed planets", "ARTIFACT", 160, 2, "MYTHIC"),
}

data class CodexEntry(
    val id: String,
    val category: String, // "PLANET", "CREATURE", "LORE"
    val title: String,
    val subtitle: String,
    val description: String,
    val threat: String,
)

object VoidCodex {
    val entries: List<CodexEntry> = listOf(
        CodexEntry("frontier", "PLANET", "The Forgotten Frontier", "Sector 01 • Alien Forest", "Shrouded in perpetual dusk. An abandoned outpost sits off the northern ridge, guarding a gateway to the Hollow Depths.", "LOW"),
        CodexEntry("depths", "PLANET", "The Hollow Depths", "Sector 02 • Basalt Caverns", "Subterranean chasms lit only by bioluminescent mineral clusters. Predators hunt just outside your lantern's edge.", "MODERATE"),
        CodexEntry("civilization", "PLANET", "The Lost Civilization", "Sector 03 • Ruined Archive", "Shattered monolithic cities left by vanished star-architects. Their rune pillars awaken when touched by pure lamp light.", "HIGH"),
        CodexEntry("demonic", "PLANET", "The Demonic Realm", "Sector 04 • Obsidian Waste", "An ember-choked void dimension ruled by Shadow Demons and Sentinel constructs guarding ancient relics.", "EXTREME"),
        CodexEntry("stalker", "CREATURE", "Stalker Scout", "Sub-Surface Predator", "Fast quadrupedal hunter that circles outside the glow. Intense FLARE beams force it to recoil and flee.", "MEDIUM"),
        CodexEntry("demon", "CREATURE", "Shadow Demon", "Void Apparition", "Hides effortlessly in total darkness and lunges relentlessly. Sustained lamp exposure slows its advance.", "HIGH"),
        CodexEntry("guardian", "CREATURE", "Ancient Guardian", "Monolith Construct", "Heavy relic sentinel patrolling sanctuaries. Use Light Pulse to stun before striking with heavy Arsenal weapons.", "BOSS"),
        CodexEntry("wisp", "CREATURE", "Lumina Wisp", "Curious Drifter", "Harmless glowing entity attracted to expedition lanterns, often signaling hidden paths or crystals nearby.", "PASSIVE"),
        CodexEntry("lamp_lore", "LORE", "The Last Lantern", "Core Equipment", "Without the amber flame core, the void swallows direction and sight. Upgrade your Lantern Core in Gear to pierce deeper.", "INFO"),
    )
}

enum class EnemyKind(
    val displayName: String,
    val maxHp: Float,
    val speed: Float,
    val damage: Float,
    val radius: Float,
    val eyeRgb: FloatArray,
) {
    STALKER_SCOUT("Stalker Scout", 45f, 4.6f, 10f, 0.72f, floatArrayOf(0.25f, 0.96f, 0.72f)),
    SHADOW_DEMON("Shadow Demon", 80f, 3.8f, 18f, 0.85f, floatArrayOf(1.0f, 0.25f, 0.22f)),
    ANCIENT_GUARDIAN("Ancient Guardian", 120f, 2.3f, 24f, 1.0f, floatArrayOf(1.0f, 0.78f, 0.28f)),
    LIGHT_WISP("Lumina Wisp", 25f, 3.2f, 4f, 0.5f, floatArrayOf(0.45f, 0.95f, 1.0f)),
}

enum class EnemyBehaviorState {
    HIDING, PATROL, STALKING, FLEEING_LIGHT, ATTRACTED_TO_LIGHT, CHASING, ATTACKING, STUNNED, DEAD
}

data class AabbBox(
    val minX: Float, val minY: Float, val minZ: Float,
    val maxX: Float, val maxY: Float, val maxZ: Float,
    val castsShadow: Boolean = true,
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
    val sizeX: Float get() = maxX - minX
    val sizeY: Float get() = maxY - minY
    val sizeZ: Float get() = maxZ - minZ
}

data class PropInstance(
    val id: String,
    val kind: String,
    val x: Float, val y: Float, val z: Float,
    val scaleX: Float = 1f, val scaleY: Float = 1f, val scaleZ: Float = 1f,
    val rotYDeg: Float = 0f,
    val r: Float = 1f, val g: Float = 1f, val b: Float = 1f,
    val solid: Boolean = false,
    val colliderRadius: Float = 0f,
    val castsShadow: Boolean = false,
    val emissive: Float = 0f,
    val texKind: Int = 0,
)

data class BuildingDef(
    val id: String,
    val name: String,
    val centerX: Float, val baseY: Float, val centerZ: Float,
    val width: Float, val height: Float, val depth: Float,
    val doorSideZ: Float,
    val interiorId: String,
    val boxes: List<AabbBox>,
    val wallColor: FloatArray,
    val doorPos: Vec3,
    val lightColor: FloatArray,
)

data class PortalDef(
    val id: String,
    val name: String,
    val x: Float, val y: Float, val z: Float,
    val rotYDeg: Float = 0f,
    val defaultTargetPlanet: PlanetType,
    val unlockedInitially: Boolean = true,
)

data class CollectibleDef(
    val id: String,
    val itemType: ItemType,
    val x: Float, val y: Float, val z: Float,
    val roomId: String,
    val planet: PlanetType,
)

data class RunePuzzleNode(
    val id: String,
    val x: Float, val y: Float, val z: Float,
    val roomId: String,
    val planet: PlanetType,
    var charge: Float = 0f,
    var solved: Boolean = false,
)

data class EnemyEntity(
    val id: String,
    val kind: EnemyKind,
    val roomId: String,
    var x: Float, var y: Float, var z: Float,
    val homeX: Float, val homeZ: Float,
    var yawRad: Float = 0f,
    var hp: Float = kind.maxHp,
    var state: EnemyBehaviorState = EnemyBehaviorState.PATROL,
    var stateTimer: Float = 0f,
    var attackCooldown: Float = 0f,
    var hitFlash: Float = 0f,
    var patrolTargetX: Float = homeX,
    var patrolTargetZ: Float = homeZ,
    var revealed: Float = 0f,
    var bobPhase: Float = 0f,
)

data class InteriorDef(
    val id: String,
    val name: String,
    val planet: PlanetType,
    val width: Float,
    val depth: Float,
    val height: Float,
    val spawnPos: Vec3,
    val exitDoorPos: Vec3,
    val ambientRgb: FloatArray,
    val fogRgb: FloatArray,
    val fogDensity: Float,
    val emergencyLightPos: Vec3?,
    val emergencyLightRgb: FloatArray,
    val wallBoxes: List<AabbBox>,
    val props: List<PropInstance>,
)

data class StaticLight(
    val pos: Vec3,
    val radius: Float,
    val rgb: FloatArray,
)

class WorldChunk(
    val cx: Int,
    val cz: Int,
    val terrainMesh: Mesh,
    val props: List<PropInstance>,
    val occluders: List<AabbBox>,
    val lights: List<StaticLight>,
) {
    fun dispose() {
        terrainMesh.dispose()
    }
}

class DustParticle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var size: Float,
    var alpha: Float,
    var r: Float, var g: Float, var b: Float,
    var life: Float,
    var maxLife: Float,
)

data class PromptInfo(
    val label: String,
    val subLabel: String = "",
    val actionKind: PromptAction = PromptAction.NONE,
    val targetId: String = "",
)

enum class PromptAction {
    NONE, ENTER_DOOR, EXIT_DOOR, USE_PORTAL, COLLECT_ITEM, CHARGE_RUNE
}

enum class ScreenMode {
    TITLE, PLAYING, PAUSED, INVENTORY, ARSENAL, STORE, CODEX, PORTAL_SELECT, SETTINGS, GAME_OVER
}

data class HudState(
    val screen: ScreenMode = ScreenMode.TITLE,
    val planet: PlanetType = PlanetType.FORGOTTEN_FRONTIER,
    val locationName: String = "Arrival Ridge",
    val isInterior: Boolean = false,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val shield: Float = 50f,
    val maxShield: Float = 50f,
    val stamina: Float = 100f,
    val lampEnergy: Float = 100f,
    val lampMode: LampMode = LampMode.NORMAL,
    val lampUpgradeLevel: Int = 1,
    val vitalityUpgradeLevel: Int = 1,
    val shieldUpgradeLevel: Int = 1,
    val staminaUpgradeLevel: Int = 1,
    val equippedWeapon: WeaponDef = WeaponDef.SHOCK_BATON,
    val ownedWeaponIds: Set<String> = setOf(WeaponDef.SHOCK_BATON.id),
    val attackCooldown: Float = 0f,
    val coins: Int = 0,
    val crystals: Int = 0,
    val relics: Int = 0,
    val medCells: Int = 1,
    val lampShards: Int = 0,
    val discoveredCount: Int = 1,
    val solvedRunes: Int = 0,
    val totalRunes: Int = 2,
    val prompt: PromptInfo = PromptInfo(""),
    val toastMessage: String? = null,
    val damageFlash: Float = 0f,
    val muzzleFlash: Float = 0f,
    val fadeAlpha: Float = 0f,
    val portalBearingDeg: Float = 0f,
    val portalDistance: Float = 0f,
    val crosshairLocked: Boolean = false,
    val isSprinting: Boolean = false,
    val hasSave: Boolean = false,
    val fps: Int = 60,
    val enemiesNearby: Boolean = false,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val shadowEnabled: Boolean = true,
    val touchSensitivity: Float = 1.0f,
    val fovDeg: Float = 66f,
    val invertY: Boolean = false,
    val controlOpacity: Float = 0.85f,
    val audioVolume: Float = 0.7f,
    val audioMuted: Boolean = false,
    val discoveredPlanets: Set<String> = setOf(PlanetType.FORGOTTEN_FRONTIER.id),
    val unlockedPortals: Set<String> = emptySet(),
    val playerPosText: String = "0, 0",
    val pulseCooldown: Float = 0f,
)
