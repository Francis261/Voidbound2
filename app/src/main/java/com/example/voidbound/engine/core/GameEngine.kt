package com.example.voidbound.engine.core

import com.example.voidbound.data.SaveSnapshot
import com.example.voidbound.engine.audio.VoidAudioEngine
import com.example.voidbound.engine.math.Vec3
import com.example.voidbound.engine.math.clamp
import com.example.voidbound.engine.math.lerpAngleRad
import com.example.voidbound.engine.world.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*
import kotlin.random.Random

/**
 * First-person 3D simulation engine for VOIDBOUND (landscape orientation).
 * Handles eye-level camera + head bob + look inertia sway, strafing movement,
 * dynamic handheld lamp, equipped Arsenal weapon attacks, Store/Upgrades,
 * enemy AI, interiors, portals, light puzzles, particles, and Room auto-saves.
 */
class GameEngine(
    val audio: VoidAudioEngine,
    private val onAutoSave: (SaveSnapshot) -> Unit,
) {
    // Player body position (feet)
    var playerX = 0f
    var playerY = 0f
    var playerZ = 2.0f
    var playerVy = 0f
    var playerYawRad = 0f // synchronized with first-person camera yaw (0 = looking -Z north)
    var isGrounded = true
    var walkCycle = 0f
    var moveSpeedNorm = 0f
    var isSprinting = false
    var interactAnim = 0f
    var damageFlash = 0f
    var footstepTimer = 0f

    // First-person camera (eye level)
    var camYawRad = 0f
    var camPitchRad = -0.05f // 0 = level horizon, + = look up, - = look down
    var camX = 0f
    var camY = 1.62f
    var camZ = 2.0f
    var camLookX = 0f
    var camLookY = 1.55f
    var camLookZ = 1.0f

    // Viewmodel sway/inertia for first-person hand + lantern + weapon
    var swayX = 0f
    var swayY = 0f
    var attackSwing = 0f
    var attackCooldown = 0f
    var muzzleFlash = 0f
    var crosshairLocked = false

    // Survival, shield, stamina & progression
    var hp = 100f
    var maxHp = 100f
    var shield = 50f
    var maxShield = 50f
    var shieldRegenDelay = 0f
    var stamina = 100f
    var maxStamina = 100f
    var lampEnergy = 100f
    var lampMode = LampMode.NORMAL
    var lampUpgradeLevel = 1
    var vitalityUpgradeLevel = 1
    var shieldUpgradeLevel = 1
    var staminaUpgradeLevel = 1

    // Arsenal & currency
    var equippedWeapon: WeaponDef = WeaponDef.SHOCK_BATON
    var ownedWeaponIds = mutableSetOf(WeaponDef.SHOCK_BATON.id)
    var coins = 45
    var crystals = 1
    var relics = 0
    var medCells = 2
    var lampShards = 0
    var collectedIds = mutableSetOf<String>()
    var solvedRuneIds = mutableSetOf<String>()
    var discoveredLocations = mutableSetOf<String>("Arrival Ridge")
    var discoveredPlanets = mutableSetOf<String>(PlanetType.FORGOTTEN_FRONTIER.id)
    var unlockedPortals = mutableSetOf<String>()

    // World & room
    var planet = PlanetType.FORGOTTEN_FRONTIER
    var activeInterior: InteriorDef? = null
    var primaryBuilding: BuildingDef = WorldGenerator.buildPrimaryBuilding(planet)
    var portal: PortalDef = WorldGenerator.buildPortal(planet)
    var trailLanterns: List<StaticLight> = WorldGenerator.buildTrailLanterns(planet)
    var collectibles: MutableList<CollectibleDef> = WorldGenerator.buildCollectibles(planet).toMutableList()
    var runeNodes: MutableList<RunePuzzleNode> = WorldGenerator.buildRuneNodes(planet).toMutableList()
    var enemies: MutableList<EnemyEntity> = WorldGenerator.buildEnemies(planet).toMutableList()

    @Volatile var chunkOccluders: List<AabbBox> = emptyList()
    @Volatile var chunkProps: List<PropInstance> = emptyList()

    // Lamp & pulse
    var worldTime = 0f
    var lampFlicker = 1f
    var lampPos = Vec3(0f, 1.45f, 1.5f)
    var lampDir = Vec3(0f, -0.05f, -1f)
    var pulseRadius = 0f
    var pulseIntensity = 0f
    var pulseCooldown = 0f
    var pulseCenter = Vec3()

    val particles = ArrayList<DustParticle>(220)
    private val rng = Random(2026)

    // Screen & transition state
    var screenMode = ScreenMode.TITLE
    var returnFromSubpage = ScreenMode.TITLE
    var hasSave = false
    private var fadeAlpha = 0f
    private var fadeDir = 0
    private var pendingTransition: (() -> Unit)? = null

    // Input (UI thread writes, GL thread reads)
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var sprintPressed = false

    // Settings
    var graphicsQuality = GraphicsQuality.MEDIUM
    var shadowEnabled = true
    var touchSensitivity = 1.0f
    var fovDeg = 66f
    var invertY = false
    var controlOpacity = 0.85f
    var audioVolume = 0.7f
    var audioMuted = false

    private var toastText: String? = null
    private var toastTimer = 0f
    private var currentPrompt = PromptInfo("")
    private var hudEmitAccum = 0f
    private var fpsAccum = 0f
    private var fpsFrames = 0
    private var lastFps = 60

    private val _hudState = MutableStateFlow(HudState())
    val hudState: StateFlow<HudState> = _hudState.asStateFlow()

    @Volatile var worldRevision = 0

    init {
        resetPlayerToPlanetSpawn(planet)
        seedParticles()
        emitHud()
    }

    fun startNewGame() {
        planet = PlanetType.FORGOTTEN_FRONTIER
        activeInterior = null
        lampUpgradeLevel = 1
        vitalityUpgradeLevel = 1
        shieldUpgradeLevel = 1
        staminaUpgradeLevel = 1
        maxHp = 100f
        hp = 100f
        maxShield = 50f
        shield = 50f
        maxStamina = 100f
        stamina = 100f
        lampEnergy = 100f
        lampMode = LampMode.NORMAL
        equippedWeapon = WeaponDef.SHOCK_BATON
        ownedWeaponIds = mutableSetOf(WeaponDef.SHOCK_BATON.id)
        coins = 45
        crystals = 1
        relics = 0
        medCells = 2
        lampShards = 0
        collectedIds.clear()
        solvedRuneIds.clear()
        discoveredLocations.clear()
        discoveredLocations.add("Arrival Ridge")
        discoveredPlanets.clear()
        discoveredPlanets.add(planet.id)
        unlockedPortals.clear()
        loadPlanetData(planet)
        resetPlayerToPlanetSpawn(planet)
        screenMode = ScreenMode.PLAYING
        hasSave = true
        showToast("FIRST-PERSON EXPEDITION ONLINE")
        audio.setEnvironment(planet, false)
        triggerAutoSave()
        emitHud()
    }

    fun continueFromSave(snap: SaveSnapshot) {
        planet = PlanetType.fromId(snap.planetId)
        lampUpgradeLevel = snap.lampUpgradeLevel.coerceAtLeast(1)
        vitalityUpgradeLevel = snap.vitalityUpgradeLevel.coerceAtLeast(1)
        shieldUpgradeLevel = snap.shieldUpgradeLevel.coerceAtLeast(1)
        staminaUpgradeLevel = snap.staminaUpgradeLevel.coerceAtLeast(1)
        maxHp = 100f + (vitalityUpgradeLevel - 1) * 25f
        hp = snap.hp.coerceIn(1f, maxHp)
        maxShield = 50f + (shieldUpgradeLevel - 1) * 25f
        shield = snap.shield.coerceIn(0f, maxShield)
        maxStamina = 100f + (staminaUpgradeLevel - 1) * 20f
        stamina = maxStamina
        lampEnergy = snap.lampEnergy.coerceIn(10f, 100f)
        equippedWeapon = WeaponDef.fromId(snap.equippedWeaponId)
        ownedWeaponIds = snap.ownedWeaponIds.split(",").filter { it.isNotBlank() }.toMutableSet()
            .apply { add(WeaponDef.SHOCK_BATON.id) }
        coins = snap.coins
        crystals = snap.crystals
        relics = snap.relics
        medCells = snap.medCells
        lampShards = snap.lampShards
        collectedIds = snap.collectedIds.split(",").filter { it.isNotBlank() }.toMutableSet()
        solvedRuneIds = snap.solvedRuneIds.split(",").filter { it.isNotBlank() }.toMutableSet()
        discoveredLocations = snap.discoveredLocations.split(",").filter { it.isNotBlank() }.toMutableSet()
        discoveredPlanets = snap.discoveredPlanets.split(",").filter { it.isNotBlank() }.toMutableSet()
        unlockedPortals = snap.unlockedPortals.split(",").filter { it.isNotBlank() }.toMutableSet()
        graphicsQuality = GraphicsQuality.entries.find { it.name == snap.graphicsQuality } ?: GraphicsQuality.MEDIUM
        shadowEnabled = snap.shadowEnabled
        touchSensitivity = snap.touchSensitivity.coerceIn(0.4f, 2.0f)
        fovDeg = snap.fovDeg.coerceIn(55f, 84f)
        invertY = snap.invertY
        controlOpacity = snap.controlOpacity.coerceIn(0.35f, 1.0f)
        audioVolume = snap.audioVolume.coerceIn(0f, 1f)
        audioMuted = snap.audioMuted
        audio.setSettings(audioVolume, audioMuted)

        loadPlanetData(planet)
        if (snap.roomId != "exterior") {
            activeInterior = WorldGenerator.buildInterior(planet)
            playerX = snap.posX
            playerY = 0f
            playerZ = snap.posZ
        } else {
            activeInterior = null
            playerX = snap.posX
            playerZ = snap.posZ
            playerY = TerrainMath.heightAt(planet, playerX, playerZ)
        }
        camYawRad = snap.camYawRad
        playerYawRad = camYawRad
        camPitchRad = -0.04f
        screenMode = ScreenMode.PLAYING
        hasSave = true
        audio.setEnvironment(planet, activeInterior != null)
        showToast("RESUMED: ${planet.displayName}")
        emitHud()
    }

    fun applyLoadedMeta(snap: SaveSnapshot?) {
        if (snap != null) {
            hasSave = true
            equippedWeapon = WeaponDef.fromId(snap.equippedWeaponId)
            ownedWeaponIds = snap.ownedWeaponIds.split(",").filter { it.isNotBlank() }.toMutableSet()
                .apply { add(WeaponDef.SHOCK_BATON.id) }
            coins = snap.coins
            crystals = snap.crystals
            relics = snap.relics
            medCells = snap.medCells
            lampShards = snap.lampShards
            lampUpgradeLevel = snap.lampUpgradeLevel.coerceAtLeast(1)
            vitalityUpgradeLevel = snap.vitalityUpgradeLevel.coerceAtLeast(1)
            shieldUpgradeLevel = snap.shieldUpgradeLevel.coerceAtLeast(1)
            staminaUpgradeLevel = snap.staminaUpgradeLevel.coerceAtLeast(1)
            graphicsQuality = GraphicsQuality.entries.find { it.name == snap.graphicsQuality } ?: GraphicsQuality.MEDIUM
            shadowEnabled = snap.shadowEnabled
            touchSensitivity = snap.touchSensitivity.coerceIn(0.4f, 2.0f)
            fovDeg = snap.fovDeg.coerceIn(55f, 84f)
            invertY = snap.invertY
            controlOpacity = snap.controlOpacity.coerceIn(0.35f, 1.0f)
            audioVolume = snap.audioVolume.coerceIn(0f, 1f)
            audioMuted = snap.audioMuted
            audio.setSettings(audioVolume, audioMuted)
            emitHud()
        }
    }

    fun makeSnapshot(): SaveSnapshot = SaveSnapshot(
        planetId = planet.id,
        roomId = activeInterior?.id ?: "exterior",
        posX = playerX,
        posY = playerY,
        posZ = playerZ,
        camYawRad = camYawRad,
        hp = hp,
        shield = shield,
        lampEnergy = lampEnergy,
        lampUpgradeLevel = lampUpgradeLevel,
        vitalityUpgradeLevel = vitalityUpgradeLevel,
        shieldUpgradeLevel = shieldUpgradeLevel,
        staminaUpgradeLevel = staminaUpgradeLevel,
        equippedWeaponId = equippedWeapon.id,
        ownedWeaponIds = ownedWeaponIds.joinToString(","),
        coins = coins,
        crystals = crystals,
        relics = relics,
        medCells = medCells,
        lampShards = lampShards,
        collectedIds = collectedIds.joinToString(","),
        solvedRuneIds = solvedRuneIds.joinToString(","),
        discoveredLocations = discoveredLocations.joinToString(","),
        discoveredPlanets = discoveredPlanets.joinToString(","),
        unlockedPortals = unlockedPortals.joinToString(","),
        graphicsQuality = graphicsQuality.name,
        shadowEnabled = shadowEnabled,
        touchSensitivity = touchSensitivity,
        fovDeg = fovDeg,
        invertY = invertY,
        controlOpacity = controlOpacity,
        audioVolume = audioVolume,
        audioMuted = audioMuted,
    )

    fun triggerAutoSave() {
        hasSave = true
        onAutoSave(makeSnapshot())
    }

    private fun loadPlanetData(target: PlanetType) {
        planet = target
        primaryBuilding = WorldGenerator.buildPrimaryBuilding(target)
        portal = WorldGenerator.buildPortal(target)
        trailLanterns = WorldGenerator.buildTrailLanterns(target)
        collectibles = WorldGenerator.buildCollectibles(target).filter { it.id !in collectedIds }.toMutableList()
        runeNodes = WorldGenerator.buildRuneNodes(target).onEach {
            if (it.id in solvedRuneIds) {
                it.charge = 1f
                it.solved = true
            }
        }.toMutableList()
        enemies = WorldGenerator.buildEnemies(target).toMutableList()
        discoveredPlanets.add(target.id)
        worldRevision++
    }

    private fun resetPlayerToPlanetSpawn(target: PlanetType) {
        playerX = 0f
        playerZ = 2.0f
        playerY = TerrainMath.heightAt(target, playerX, playerZ)
        playerVy = 0f
        playerYawRad = 0f
        camYawRad = 0f
        camPitchRad = -0.05f
        camX = playerX
        camY = playerY + EYE_HEIGHT
        camZ = playerZ
        updateCamera(0.016f)
    }

    fun rotateCamera(dx: Float, dy: Float) {
        if (screenMode != ScreenMode.PLAYING) return
        val ySign = if (invertY) -1f else 1f
        camYawRad -= dx * 0.0046f * touchSensitivity
        playerYawRad = camYawRad
        camPitchRad = clamp(camPitchRad - dy * 0.0038f * touchSensitivity * ySign, -1.02f, 0.95f)
        // Subtle inertia sway for the handheld lantern & weapon
        swayX = clamp(swayX - dx * 0.0022f, -0.07f, 0.07f)
        swayY = clamp(swayY + dy * 0.0018f, -0.05f, 0.05f)
    }

    fun cycleLampMode() {
        if (screenMode != ScreenMode.PLAYING) return
        lampMode = when (lampMode) {
            LampMode.DIM -> LampMode.NORMAL
            LampMode.NORMAL -> LampMode.FLARE
            LampMode.FLARE -> LampMode.DIM
        }
        audio.play(VoidAudioEngine.SoundEvent.LAMP_CLICK)
        showToast("LAMP: ${lampMode.label}")
        emitHud()
    }

    fun triggerJump() {
        if (screenMode != ScreenMode.PLAYING) return
        if (isGrounded) {
            playerVy = 6.2f
            isGrounded = false
            audio.play(VoidAudioEngine.SoundEvent.JUMP)
        }
    }

    /** Primary attack / fire using equipped Arsenal weapon in first-person aim direction. */
    fun triggerWeaponAttack() {
        if (screenMode != ScreenMode.PLAYING || attackCooldown > 0f) return
        val w = equippedWeapon
        attackCooldown = w.cooldown
        attackSwing = 1.0f
        muzzleFlash = if (w.style == WeaponStyle.REPEATER || w.style == WeaponStyle.RAIL) 1.0f else 0.4f
        audio.play(
            if (w.style == WeaponStyle.BATON || w.style == WeaponStyle.BLADE) VoidAudioEngine.SoundEvent.JUMP else VoidAudioEngine.SoundEvent.PULSE,
            gain = 0.8f,
        )

        val lookDir = lookDirectionVec()
        val roomId = activeInterior?.id ?: "exterior"
        var bestEnemy: EnemyEntity? = null
        var bestDist = w.range

        for (e in enemies) {
            if (e.roomId != roomId || e.state == EnemyBehaviorState.DEAD) continue
            val ex = e.x - camX
            val ey = (e.y + 1.0f) - camY
            val ez = e.z - camZ
            val dist = sqrt(ex * ex + ey * ey + ez * ez)
            if (dist > w.range) continue
            val dot = (ex * lookDir.x + ey * lookDir.y + ez * lookDir.z) / max(dist, 0.01f)
            val minDot = if (w.style == WeaponStyle.BATON || w.style == WeaponStyle.BLADE) 0.58f else 0.86f
            if (dot >= minDot && dist < bestDist) {
                bestDist = dist
                bestEnemy = e
            }
        }

        if (bestEnemy != null) {
            bestEnemy.hp -= w.damage
            bestEnemy.hitFlash = 0.42f
            spawnBurst(bestEnemy.x, bestEnemy.y + 1.1f, bestEnemy.z, 14, w.accentRgb[0], w.accentRgb[1], w.accentRgb[2])
            if (bestEnemy.hp <= 0f) {
                bestEnemy.state = EnemyBehaviorState.DEAD
                coins += 20
                audio.play(VoidAudioEngine.SoundEvent.ENEMY_DEATH, panFor(bestEnemy.x, bestEnemy.z))
                showToast("${bestEnemy.kind.displayName.uppercase()} ELIMINATED (+20)")
            } else {
                bestEnemy.state = EnemyBehaviorState.STUNNED
                bestEnemy.stateTimer = 0.65f
                audio.play(VoidAudioEngine.SoundEvent.HIT_DAMAGE, panFor(bestEnemy.x, bestEnemy.z), 0.6f)
            }
        } else if (w.style == WeaponStyle.REPEATER || w.style == WeaponStyle.RAIL) {
            val endX = camX + lookDir.x * 9f
            val endY = camY + lookDir.y * 9f
            val endZ = camZ + lookDir.z * 9f
            spawnBurst(endX, endY, endZ, 8, w.accentRgb[0], w.accentRgb[1], w.accentRgb[2])
        }
        emitHud()
    }

    fun triggerLightPulse() {
        if (screenMode != ScreenMode.PLAYING || pulseCooldown > 0f || lampEnergy < 18f) return
        lampEnergy = (lampEnergy - 18f).coerceAtLeast(0f)
        pulseCooldown = 1.6f
        pulseRadius = 0.5f
        pulseIntensity = 1.0f
        pulseCenter = Vec3(playerX, playerY + 1.2f, playerZ)
        interactAnim = 0.35f
        audio.play(VoidAudioEngine.SoundEvent.PULSE, gain = 1.0f)

        val roomId = activeInterior?.id ?: "exterior"
        for (e in enemies) {
            if (e.roomId != roomId || e.state == EnemyBehaviorState.DEAD) continue
            val d = hypot(e.x - playerX, e.z - playerZ)
            if (d < 9.5f) {
                val dmg = 26f + (lampUpgradeLevel - 1) * 10f
                e.hp -= dmg
                e.hitFlash = 0.38f
                if (e.hp <= 0f) {
                    e.state = EnemyBehaviorState.DEAD
                    audio.play(VoidAudioEngine.SoundEvent.ENEMY_DEATH, panFor(e.x, e.z))
                    coins += 18
                    showToast("${e.kind.displayName.uppercase()} BANISHED (+18)")
                } else {
                    e.state = EnemyBehaviorState.STUNNED
                    e.stateTimer = 2.6f
                }
            }
        }
        spawnBurst(playerX, playerY + 1.2f, playerZ, 22, 1f, 0.85f, 0.42f)
    }

    fun triggerInteract() {
        if (screenMode != ScreenMode.PLAYING || fadeDir != 0) return
        interactAnim = 0.4f
        when (currentPrompt.actionKind) {
            PromptAction.ENTER_DOOR -> beginTransition {
                activeInterior = WorldGenerator.buildInterior(planet)
                val spawn = activeInterior!!.spawnPos
                playerX = spawn.x
                playerY = spawn.y
                playerZ = spawn.z
                camYawRad = 0f
                playerYawRad = 0f
                camPitchRad = -0.04f
                discoveredLocations.add(activeInterior!!.name)
                audio.setEnvironment(planet, true)
                audio.play(VoidAudioEngine.SoundEvent.DOOR_TRANSITION)
                showToast("ENTERED: ${activeInterior!!.name.uppercase()}")
                triggerAutoSave()
            }
            PromptAction.EXIT_DOOR -> beginTransition {
                activeInterior = null
                playerX = primaryBuilding.doorPos.x
                playerZ = primaryBuilding.doorPos.z + 2.3f
                playerY = TerrainMath.heightAt(planet, playerX, playerZ)
                camYawRad = PI.toFloat()
                playerYawRad = PI.toFloat()
                camPitchRad = -0.05f
                audio.setEnvironment(planet, false)
                audio.play(VoidAudioEngine.SoundEvent.DOOR_TRANSITION)
                showToast(planet.displayName)
                triggerAutoSave()
            }
            PromptAction.COLLECT_ITEM -> {
                val item = collectibles.find { it.id == currentPrompt.targetId } ?: return
                collectItem(item)
            }
            PromptAction.USE_PORTAL -> {
                unlockedPortals.add(portal.id)
                openSubpage(ScreenMode.PORTAL_SELECT)
            }
            else -> {}
        }
    }

    fun travelToPlanet(target: PlanetType) {
        if (target == planet) {
            screenMode = ScreenMode.PLAYING
            emitHud()
            return
        }
        if (relics < target.requiredRelics && target.id !in discoveredPlanets) {
            showToast("NEEDS ${target.requiredRelics} ALIEN RELICS")
            emitHud()
            return
        }
        screenMode = ScreenMode.PLAYING
        beginTransition {
            activeInterior = null
            loadPlanetData(target)
            resetPlayerToPlanetSpawn(target)
            discoveredLocations.add(target.displayName)
            audio.setEnvironment(target, false)
            audio.play(VoidAudioEngine.SoundEvent.PORTAL_TRAVEL)
            showToast(target.displayName)
            triggerAutoSave()
        }
    }

    // ---- Arsenal & Store & Upgrades ----
    fun selectOrBuyWeapon(weapon: WeaponDef) {
        if (weapon.id in ownedWeaponIds) {
            equippedWeapon = weapon
            audio.play(VoidAudioEngine.SoundEvent.LAMP_CLICK)
            showToast("EQUIPPED ${weapon.displayName}")
            triggerAutoSave()
            emitHud()
            return
        }
        if (coins < weapon.coinCost || crystals < weapon.crystalCost) {
            showToast("NEED ${weapon.coinCost} COINS & ${weapon.crystalCost} CRYSTALS")
            emitHud()
            return
        }
        coins -= weapon.coinCost
        crystals -= weapon.crystalCost
        ownedWeaponIds.add(weapon.id)
        equippedWeapon = weapon
        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
        showToast("ACQUIRED ${weapon.displayName}")
        triggerAutoSave()
        emitHud()
    }

    fun purchaseStoreOffer(offer: StoreOffer) {
        if (coins < offer.coinCost || crystals < offer.crystalCost) {
            showToast("INSUFFICIENT CREDITS / CRYSTALS")
            emitHud()
            return
        }
        coins -= offer.coinCost
        crystals -= offer.crystalCost
        when (offer) {
            StoreOffer.MED_PACK -> medCells += 2
            StoreOffer.FLARE_CHARGE -> { lampEnergy = 100f; lampShards++ }
            StoreOffer.CRYSTAL_BUNDLE -> crystals++
            StoreOffer.SHIELD_OVERCHARGE -> shield = maxShield
            StoreOffer.LAMP_SHARD_PACK -> lampShards++
            StoreOffer.RELIC_CIPHER -> relics++
        }
        audio.play(VoidAudioEngine.SoundEvent.COLLECT)
        showToast("PURCHASED ${offer.title}")
        triggerAutoSave()
        emitHud()
    }

    fun useMedCell() {
        if (medCells <= 0 || hp >= maxHp) return
        medCells--
        hp = (hp + 45f).coerceAtMost(maxHp)
        audio.play(VoidAudioEngine.SoundEvent.COLLECT)
        showToast("+45 VITALITY RESTORED")
        triggerAutoSave()
        emitHud()
    }

    fun upgradeLamp() {
        val cost = lampUpgradeLevel * 40
        if (coins < cost && lampShards <= 0) {
            showToast("NEED $cost COINS OR 1 SHARD")
            emitHud()
            return
        }
        if (lampShards > 0) lampShards-- else coins -= cost
        lampUpgradeLevel++
        lampEnergy = 100f
        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
        showToast("LAMP CORE LV $lampUpgradeLevel")
        triggerAutoSave()
        emitHud()
    }

    fun upgradeVitality() {
        val cost = vitalityUpgradeLevel * 35
        if (crystals < 1 && coins < cost) {
            showToast("NEED 1 CRYSTAL OR $cost COINS")
            emitHud()
            return
        }
        if (crystals > 0) crystals-- else coins -= cost
        vitalityUpgradeLevel++
        maxHp += 25f
        hp = maxHp
        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
        showToast("VITALITY LV $vitalityUpgradeLevel")
        triggerAutoSave()
        emitHud()
    }

    fun upgradeShield() {
        val cost = shieldUpgradeLevel * 45
        if (coins < cost) {
            showToast("NEED $cost COINS")
            emitHud()
            return
        }
        coins -= cost
        shieldUpgradeLevel++
        maxShield += 25f
        shield = maxShield
        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
        showToast("EXO SHIELD LV $shieldUpgradeLevel")
        triggerAutoSave()
        emitHud()
    }

    fun upgradeStamina() {
        val cost = staminaUpgradeLevel * 35
        if (coins < cost) {
            showToast("NEED $cost COINS")
            emitHud()
            return
        }
        coins -= cost
        staminaUpgradeLevel++
        maxStamina += 20f
        stamina = maxStamina
        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
        showToast("THRUSTERS LV $staminaUpgradeLevel")
        triggerAutoSave()
        emitHud()
    }

    fun respawnAfterDeath() {
        hp = maxHp
        shield = maxShield
        lampEnergy = 100f
        activeInterior = null
        resetPlayerToPlanetSpawn(planet)
        enemies = WorldGenerator.buildEnemies(planet).toMutableList()
        screenMode = ScreenMode.PLAYING
        audio.setEnvironment(planet, false)
        showToast("YOUR LAMP BURNS AGAIN")
        triggerAutoSave()
        emitHud()
    }

    fun openSubpage(target: ScreenMode) {
        if (screenMode in listOf(ScreenMode.TITLE, ScreenMode.PAUSED, ScreenMode.PLAYING)) {
            returnFromSubpage = screenMode
        }
        screenMode = target
        emitHud()
    }

    fun closeSubpage() {
        screenMode = if (returnFromSubpage == ScreenMode.PLAYING && screenMode != ScreenMode.PAUSED) {
            ScreenMode.PLAYING
        } else {
            returnFromSubpage
        }
        emitHud()
    }

    fun setScreen(mode: ScreenMode) {
        if (mode == ScreenMode.PAUSED || mode == ScreenMode.TITLE) triggerAutoSave()
        screenMode = mode
        emitHud()
    }

    fun updateSettings(
        quality: GraphicsQuality = graphicsQuality,
        shadows: Boolean = shadowEnabled,
        sensitivity: Float = touchSensitivity,
        fov: Float = fovDeg,
        invY: Boolean = invertY,
        opacity: Float = controlOpacity,
        volume: Float = audioVolume,
        muted: Boolean = audioMuted,
    ) {
        graphicsQuality = quality
        shadowEnabled = shadows
        touchSensitivity = sensitivity.coerceIn(0.4f, 2.0f)
        fovDeg = fov.coerceIn(55f, 84f)
        invertY = invY
        controlOpacity = opacity.coerceIn(0.35f, 1.0f)
        audioVolume = volume.coerceIn(0f, 1f)
        audioMuted = muted
        audio.setSettings(audioVolume, audioMuted)
        triggerAutoSave()
        emitHud()
    }

    private fun beginTransition(action: () -> Unit) {
        pendingTransition = action
        fadeDir = 1
    }

    private fun collectItem(item: CollectibleDef) {
        collectibles.remove(item)
        collectedIds.add(item.id)
        when (item.itemType) {
            ItemType.ANCIENT_COIN -> coins += item.itemType.value
            ItemType.VOID_CRYSTAL -> crystals++
            ItemType.ALIEN_RELIC -> relics++
            ItemType.MED_CELL -> medCells++
            ItemType.LAMP_SHARD -> lampShards++
        }
        audio.play(VoidAudioEngine.SoundEvent.COLLECT)
        spawnBurst(item.x, item.y + 0.6f, item.z, 18, 1f, 0.85f, 0.35f)
        showToast("${item.itemType.displayName.uppercase()} ACQUIRED")
        triggerAutoSave()
        emitHud()
    }

    private fun showToast(msg: String) {
        toastText = msg
        toastTimer = 2.6f
    }

    fun currentLampRange(): Float {
        val base = 15.0f + (lampUpgradeLevel - 1) * 3.0f
        return base * lampMode.rangeMult
    }

    fun currentLampIntensity(): Float {
        val boost = 1f + (lampUpgradeLevel - 1) * 0.14f
        val lowFlicker = if (lampEnergy < 18f) 0.65f + 0.35f * sin(worldTime * 29f) else 1f
        return lampMode.intensityMult * boost * lampFlicker * lowFlicker
    }

    fun lookDirectionVec(): Vec3 {
        val cp = cos(camPitchRad)
        return Vec3(-sin(camYawRad) * cp, sin(camPitchRad), -cos(camYawRad) * cp).normalized()
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        fpsAccum += dt
        fpsFrames++
        if (fpsAccum >= 0.5f) {
            lastFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 120)
            fpsAccum = 0f
            fpsFrames = 0
        }

        lampFlicker = 0.94f + 0.04f * sin(worldTime * 8.3f) + 0.025f * sin(worldTime * 19.7f)

        // Subtle atmospheric breathing & slow gaze sway behind Title / Menu pages
        if (screenMode != ScreenMode.PLAYING) {
            if (screenMode == ScreenMode.TITLE) {
                camYawRad = sin(worldTime * 0.16f) * 0.24f
                camPitchRad = -0.04f + sin(worldTime * 0.32f) * 0.025f
                playerYawRad = camYawRad
                updateLampTransform()
                updateCamera(dt)
                updateParticles(dt)
            }
            return
        }

        if (fadeDir != 0) {
            fadeAlpha += fadeDir * dt * 2.4f
            if (fadeDir == 1 && fadeAlpha >= 1f) {
                fadeAlpha = 1f
                pendingTransition?.invoke()
                pendingTransition = null
                fadeDir = -1
            } else if (fadeDir == -1 && fadeAlpha <= 0f) {
                fadeAlpha = 0f
                fadeDir = 0
            }
        }

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = null
        }
        if (damageFlash > 0f) damageFlash = (damageFlash - dt * 2.2f).coerceAtLeast(0f)
        if (muzzleFlash > 0f) muzzleFlash = (muzzleFlash - dt * 7.5f).coerceAtLeast(0f)
        if (interactAnim > 0f) interactAnim = (interactAnim - dt).coerceAtLeast(0f)
        if (attackSwing > 0f) attackSwing = (attackSwing - dt * 3.4f).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (pulseCooldown > 0f) pulseCooldown = (pulseCooldown - dt).coerceAtLeast(0f)
        if (pulseIntensity > 0f) {
            pulseRadius += dt * 18f
            pulseIntensity = (pulseIntensity - dt * 1.45f).coerceAtLeast(0f)
        }

        // Smooth viewmodel sway recovery
        swayX *= (1f - dt * 9f).coerceAtLeast(0f)
        swayY *= (1f - dt * 9f).coerceAtLeast(0f)

        // Shield passive regeneration after delay
        if (shieldRegenDelay > 0f) {
            shieldRegenDelay -= dt
        } else if (shield < maxShield) {
            shield = (shield + 6.5f * dt).coerceAtMost(maxShield)
        }

        // Lamp energy recharge/drain
        lampEnergy = (lampEnergy - lampMode.drainPerSec * dt).coerceIn(0f, 100f)
        if (lampMode == LampMode.FLARE && lampEnergy <= 1f) {
            lampMode = LampMode.NORMAL
            showToast("FLARE DEPLETED")
        }

        updatePlayerMovement(dt)
        updateLampTransform()
        updateCamera(dt)
        updateCrosshairTarget()
        updateRunes(dt)
        updateEnemies(dt)
        updatePromptsAndAutoPickup()
        updateParticles(dt)

        hudEmitAccum += dt
        if (hudEmitAccum >= 0.05f) {
            hudEmitAccum = 0f
            emitHud()
        }
    }

    private fun updatePlayerMovement(dt: Float) {
        val ix = moveInputX
        val iy = moveInputY
        val mag = hypot(ix, iy).coerceAtMost(1f)
        isSprinting = sprintPressed && mag > 0.1f && stamina > 5f
        stamina = if (isSprinting) {
            (stamina - 22f * dt).coerceAtLeast(0f)
        } else {
            (stamina + 20f * dt).coerceAtMost(maxStamina)
        }

        val speed = if (isSprinting) 7.8f else 4.9f
        val fwdX = -sin(camYawRad)
        val fwdZ = -cos(camYawRad)
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)

        val moveX = (fwdX * iy + rightX * ix) * mag * speed
        val moveZ = (fwdZ * iy + rightZ * ix) * mag * speed

        if (mag > 0.08f) {
            walkCycle += dt * (if (isSprinting) 12.5f else 8.4f) * mag
            moveSpeedNorm += (mag - moveSpeedNorm) * (dt * 10f)
            footstepTimer -= dt
            if (isGrounded && footstepTimer <= 0f) {
                footstepTimer = if (isSprinting) 0.28f else 0.44f
                audio.play(VoidAudioEngine.SoundEvent.FOOTSTEP, gain = if (isSprinting) 0.6f else 0.38f)
            }
        } else {
            moveSpeedNorm *= (1f - dt * 10f).coerceAtLeast(0f)
        }

        val resolved = resolveCollisions(playerX + moveX * dt, playerZ + moveZ * dt, 0.45f)
        playerX = resolved.first
        playerZ = resolved.second

        val groundY = if (activeInterior != null) 0f else TerrainMath.heightAt(planet, playerX, playerZ)
        if (!isGrounded || playerVy > 0f) {
            playerVy -= 16.5f * dt
            playerY += playerVy * dt
        }
        if (playerY <= groundY) {
            playerY = groundY
            playerVy = 0f
            isGrounded = true
        }
    }

    private fun resolveCollisions(xIn: Float, zIn: Float, radius: Float): Pair<Float, Float> {
        var x = xIn
        var z = zIn
        val interior = activeInterior
        if (interior != null) {
            val hw = interior.width * 0.5f - radius - 0.1f
            val hd = interior.depth * 0.5f - radius - 0.1f
            x = clamp(x, -hw, hw)
            z = clamp(z, -hd, hd)
            for (box in interior.wallBoxes) {
                val r = pushOutAabb(x, z, radius, box)
                x = r.first; z = r.second
            }
            for (p in interior.props) {
                if (p.solid) {
                    val r = pushOutCircle(x, z, radius, p.x, p.z, p.colliderRadius)
                    x = r.first; z = r.second
                }
            }
        } else {
            for (box in primaryBuilding.boxes) {
                val r = pushOutAabb(x, z, radius, box)
                x = r.first; z = r.second
            }
            val p1 = pushOutCircle(x, z, radius, portal.x - 2.15f, portal.z, 0.72f)
            x = p1.first; z = p1.second
            val p2 = pushOutCircle(x, z, radius, portal.x + 2.15f, portal.z, 0.72f)
            x = p2.first; z = p2.second
            for (rn in runeNodes) {
                val rr = pushOutCircle(x, z, radius, rn.x, rn.z, 0.65f)
                x = rr.first; z = rr.second
            }
            for (p in chunkProps) {
                if (p.solid && abs(p.x - x) < 3f && abs(p.z - z) < 3f) {
                    val rr = pushOutCircle(x, z, radius, p.x, p.z, p.colliderRadius)
                    x = rr.first; z = rr.second
                }
            }
        }
        return Pair(x, z)
    }

    private fun pushOutAabb(x: Float, z: Float, r: Float, b: AabbBox): Pair<Float, Float> {
        if (playerY > b.maxY - 0.1f || playerY + 1.8f < b.minY) return Pair(x, z)
        val closestX = clamp(x, b.minX, b.maxX)
        val closestZ = clamp(z, b.minZ, b.maxZ)
        val dx = x - closestX
        val dz = z - closestZ
        val dSq = dx * dx + dz * dz
        if (dSq >= r * r) return Pair(x, z)
        if (dSq > 1e-5f) {
            val d = sqrt(dSq)
            val push = r - d
            return Pair(x + (dx / d) * push, z + (dz / d) * push)
        }
        return Pair(x, z)
    }

    private fun pushOutCircle(x: Float, z: Float, r: Float, cx: Float, cz: Float, cr: Float): Pair<Float, Float> {
        val dx = x - cx
        val dz = z - cz
        val minDist = r + cr
        val dSq = dx * dx + dz * dz
        if (dSq >= minDist * minDist || dSq < 1e-6f) return Pair(x, z)
        val d = sqrt(dSq)
        val push = minDist - d
        return Pair(x + (dx / d) * push, z + (dz / d) * push)
    }

    private fun updateLampTransform() {
        val look = lookDirectionVec()
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)
        val swing = sin(walkCycle) * 0.05f * moveSpeedNorm
        lampDir = look
        lampPos = Vec3(
            camX + look.x * 0.65f + rightX * 0.34f,
            camY + look.y * 0.5f - 0.18f + swing,
            camZ + look.z * 0.65f + rightZ * 0.34f,
        )
    }

    private fun updateCamera(dt: Float) {
        val bobY = sin(walkCycle * 2f) * 0.048f * moveSpeedNorm
        val bobSide = cos(walkCycle) * 0.025f * moveSpeedNorm
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)
        camX = playerX + rightX * bobSide
        camZ = playerZ + rightZ * bobSide
        camY = playerY + EYE_HEIGHT + bobY
        val look = lookDirectionVec()
        camLookX = camX + look.x * 10f
        camLookY = camY + look.y * 10f
        camLookZ = camZ + look.z * 10f
    }

    private fun updateCrosshairTarget() {
        val look = lookDirectionVec()
        val roomId = activeInterior?.id ?: "exterior"
        crosshairLocked = enemies.any { e ->
            if (e.roomId != roomId || e.state == EnemyBehaviorState.DEAD) return@any false
            val ex = e.x - camX; val ey = (e.y + 1.0f) - camY; val ez = e.z - camZ
            val d = sqrt(ex * ex + ey * ey + ez * ez)
            if (d > equippedWeapon.range) return@any false
            (ex * look.x + ey * look.y + ez * look.z) / max(d, 0.01f) > 0.88f
        }
    }

    private fun updateRunes(dt: Float) {
        if (activeInterior != null) return
        val range = currentLampRange() * 0.92f
        val look = lookDirectionVec()
        for (rn in runeNodes) {
            if (rn.solved) continue
            val dx = rn.x - camX
            val dz = rn.z - camZ
            val d = hypot(dx, dz)
            if (d < range) {
                val dot = (dx * look.x + dz * look.z) / max(d, 0.01f)
                if (dot > 0.45f || d < 4.5f) {
                    val rate = if (lampMode == LampMode.FLARE) 0.78f else 0.40f
                    rn.charge = (rn.charge + rate * dt).coerceAtMost(1f)
                    if (rn.charge >= 1f) {
                        rn.solved = true
                        solvedRuneIds.add(rn.id)
                        coins += 35
                        crystals++
                        audio.play(VoidAudioEngine.SoundEvent.RUNE_SOLVED)
                        spawnBurst(rn.x, rn.y + 2.2f, rn.z, 26, planet.accentRgb[0], planet.accentRgb[1], planet.accentRgb[2])
                        showToast("RUNE ILLUMINATED (+35 COINS, +1 CRYSTAL)")
                        triggerAutoSave()
                    }
                }
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val roomId = activeInterior?.id ?: "exterior"
        val lampR = currentLampRange()

        for (e in enemies) {
            if (e.roomId != roomId || e.state == EnemyBehaviorState.DEAD) continue
            e.bobPhase += dt * 3.2f
            if (e.hitFlash > 0f) e.hitFlash = (e.hitFlash - dt * 2.5f).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown -= dt

            val toPX = playerX - e.x
            val toPZ = playerZ - e.z
            val dist = hypot(toPX, toPZ)
            val inLamp = dist < lampR * 0.92f
            e.revealed = ((1f - dist / (lampR * 1.1f)).coerceIn(0f, 1f))

            if (e.state == EnemyBehaviorState.STUNNED) {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) e.state = EnemyBehaviorState.PATROL
                continue
            }

            val dirX = toPX / max(dist, 0.01f)
            val dirZ = toPZ / max(dist, 0.01f)
            var vx = 0f
            var vz = 0f

            when (e.kind) {
                EnemyKind.STALKER_SCOUT -> when {
                    lampMode == LampMode.FLARE && dist < lampR * 0.85f -> {
                        e.state = EnemyBehaviorState.FLEEING_LIGHT
                        vx = -dirX * e.kind.speed * 1.15f
                        vz = -dirZ * e.kind.speed * 1.15f
                    }
                    dist < 11.5f && dist > 1.35f -> {
                        e.state = EnemyBehaviorState.STALKING
                        vx = dirX * e.kind.speed * 0.85f
                        vz = dirZ * e.kind.speed * 0.85f
                        if (dist < 10f && rng.nextFloat() < dt * 0.35f) {
                            audio.play(VoidAudioEngine.SoundEvent.ENEMY_GROWL, panFor(e.x, e.z), (1f - dist / 14f).coerceIn(0.15f, 0.7f))
                        }
                    }
                    else -> {
                        val pd = patrolVector(e, dt)
                        vx = pd.first; vz = pd.second
                    }
                }
                EnemyKind.SHADOW_DEMON -> when {
                    dist < 1.5f -> e.state = EnemyBehaviorState.ATTACKING
                    dist < 13f -> {
                        val slow = if (inLamp) 0.52f else 1.05f
                        e.state = EnemyBehaviorState.CHASING
                        vx = dirX * e.kind.speed * slow
                        vz = dirZ * e.kind.speed * slow
                    }
                    else -> {
                        val pd = patrolVector(e, dt)
                        vx = pd.first * 0.4f; vz = pd.second * 0.4f
                    }
                }
                EnemyKind.LIGHT_WISP -> if (dist < 14f) {
                    e.state = EnemyBehaviorState.ATTRACTED_TO_LIGHT
                    if (dist > 3.2f) {
                        vx = dirX * e.kind.speed * 0.7f; vz = dirZ * e.kind.speed * 0.7f
                    } else {
                        vx = -dirZ * e.kind.speed * 0.85f; vz = dirX * e.kind.speed * 0.85f
                    }
                }
                EnemyKind.ANCIENT_GUARDIAN -> if (dist < 12f) {
                    e.state = EnemyBehaviorState.CHASING
                    vx = dirX * e.kind.speed; vz = dirZ * e.kind.speed
                } else {
                    val pd = patrolVector(e, dt)
                    vx = pd.first * 0.5f; vz = pd.second * 0.5f
                }
            }

            if (abs(vx) > 0.01f || abs(vz) > 0.01f) {
                val res = resolveCollisions(e.x + vx * dt, e.z + vz * dt, e.kind.radius)
                e.x = res.first; e.z = res.second
                e.yawRad = lerpAngleRad(e.yawRad, atan2(vx, vz), dt * 6f)
            }
            e.y = if (activeInterior != null) 0f else TerrainMath.heightAt(planet, e.x, e.z)

            if (e.kind != EnemyKind.LIGHT_WISP && dist < e.kind.radius + 0.92f && e.attackCooldown <= 0f) {
                e.attackCooldown = 1.45f
                shieldRegenDelay = 4.2f
                val dmg = e.kind.damage
                val absorbed = min(shield, dmg)
                shield -= absorbed
                hp = (hp - (dmg - absorbed)).coerceAtLeast(0f)
                damageFlash = 1.0f
                audio.play(VoidAudioEngine.SoundEvent.HIT_DAMAGE)
                showToast("HIT BY ${e.kind.displayName.uppercase()}!")
                if (hp <= 0f) {
                    screenMode = ScreenMode.GAME_OVER
                    emitHud()
                }
            }
        }
    }

    private fun patrolVector(e: EnemyEntity, dt: Float): Pair<Float, Float> {
        val dx = e.patrolTargetX - e.x
        val dz = e.patrolTargetZ - e.z
        val d = hypot(dx, dz)
        e.stateTimer -= dt
        if (d < 0.8f || e.stateTimer <= 0f) {
            e.patrolTargetX = e.homeX + (rng.nextFloat() * 2f - 1f) * 4.5f
            e.patrolTargetZ = e.homeZ + (rng.nextFloat() * 2f - 1f) * 4.5f
            e.stateTimer = 3.0f + rng.nextFloat() * 3.0f
        }
        val len = max(d, 0.05f)
        return Pair((dx / len) * e.kind.speed * 0.48f, (dz / len) * e.kind.speed * 0.48f)
    }

    private fun updatePromptsAndAutoPickup() {
        val roomId = activeInterior?.id ?: "exterior"
        var best = PromptInfo("")

        var idx = collectibles.size - 1
        while (idx >= 0) {
            val c = collectibles[idx]
            if (c.roomId == roomId) {
                val d = hypot(c.x - playerX, c.z - playerZ)
                if (d < 1.55f) {
                    collectItem(c)
                } else if (d < 3.6f && best.actionKind == PromptAction.NONE) {
                    best = PromptInfo("COLLECT ${c.itemType.displayName.uppercase()}", c.itemType.rarity, PromptAction.COLLECT_ITEM, c.id)
                }
            }
            idx--
        }

        if (activeInterior != null) {
            val dExit = hypot(activeInterior!!.exitDoorPos.x - playerX, activeInterior!!.exitDoorPos.z - playerZ)
            if (dExit < 3.0f) {
                best = PromptInfo("EXIT TO SURFACE", planet.displayName, PromptAction.EXIT_DOOR, "exit")
            }
        } else {
            val dDoor = hypot(primaryBuilding.doorPos.x - playerX, primaryBuilding.doorPos.z - playerZ)
            if (dDoor < 3.3f) {
                best = PromptInfo("ENTER ${primaryBuilding.name.uppercase()}", "3D Interior", PromptAction.ENTER_DOOR, primaryBuilding.id)
            }
            val dPortal = hypot(portal.x - playerX, portal.z - playerZ)
            if (dPortal < 4.2f) {
                best = PromptInfo("ACTIVATE PORTAL", "Select Planet", PromptAction.USE_PORTAL, portal.id)
            }
            if (best.actionKind == PromptAction.NONE) {
                val nearRune = runeNodes.firstOrNull { !it.solved && hypot(it.x - playerX, it.z - playerZ) < 4.8f }
                if (nearRune != null) {
                    best = PromptInfo("AIM LAMP AT RUNE (${(nearRune.charge * 100).toInt()}%)", "Light Puzzle", PromptAction.CHARGE_RUNE, nearRune.id)
                }
            }
        }
        currentPrompt = best
    }

    private fun seedParticles() {
        particles.clear()
        repeat(graphicsQuality.maxParticles) {
            particles.add(makeAmbientParticle(initial = true))
        }
    }

    private fun makeAmbientParticle(initial: Boolean): DustParticle {
        val rx = (rng.nextFloat() * 2f - 1f) * 16f
        val rz = (rng.nextFloat() * 2f - 1f) * 16f
        val ry = 0.4f + rng.nextFloat() * 4.5f
        val isSpore = rng.nextFloat() < 0.3f
        val accent = planet.accentRgb
        return DustParticle(
            x = playerX + rx,
            y = playerY + (if (initial) ry else 0.5f),
            z = playerZ + rz,
            vx = (rng.nextFloat() - 0.5f) * 0.4f,
            vy = 0.12f + rng.nextFloat() * 0.28f,
            vz = (rng.nextFloat() - 0.5f) * 0.4f,
            size = if (isSpore) 0.14f else 0.08f,
            alpha = if (isSpore) 0.65f else 0.35f,
            r = if (isSpore) accent[0] else 0.95f,
            g = if (isSpore) accent[1] else 0.85f,
            b = if (isSpore) accent[2] else 0.62f,
            life = rng.nextFloat() * 5f,
            maxLife = 4f + rng.nextFloat() * 5f,
        )
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float) {
        repeat(count) {
            val ang = rng.nextFloat() * (PI * 2.0).toFloat()
            val spd = 1.5f + rng.nextFloat() * 3.5f
            if (particles.size < 260) {
                particles.add(
                    DustParticle(
                        x = x, y = y, z = z,
                        vx = cos(ang) * spd,
                        vy = 0.5f + rng.nextFloat() * 2.5f,
                        vz = sin(ang) * spd,
                        size = 0.22f,
                        alpha = 0.95f,
                        r = r, g = g, b = b,
                        life = 0f, maxLife = 0.7f + rng.nextFloat() * 0.5f,
                    )
                )
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val targetCount = graphicsQuality.maxParticles
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.life >= p.maxLife || hypot(p.x - playerX, p.z - playerZ) > 22f) {
                if (particles.size > targetCount) particles.removeAt(i)
                else particles[i] = makeAmbientParticle(initial = false)
            }
            i--
        }
    }

    private fun panFor(tx: Float, tz: Float): Float {
        val dx = tx - playerX; val dz = tz - playerZ
        val rx = cos(camYawRad); val rz = -sin(camYawRad)
        return ((dx * rx + dz * rz) / 8f).coerceIn(-1f, 1f)
    }

    fun emitHud() {
        val roomId = activeInterior?.id ?: "exterior"
        val enemiesNear = enemies.any { it.roomId == roomId && it.state != EnemyBehaviorState.DEAD && hypot(it.x - playerX, it.z - playerZ) < 12f }
        val toPX = portal.x - playerX; val toPZ = portal.z - playerZ
        val pDist = hypot(toPX, toPZ)
        val relBearing = Math.toDegrees((atan2(toPX, -toPZ) + camYawRad).toDouble()).toFloat()

        val locName = when {
            activeInterior != null -> activeInterior!!.name
            hypot(playerX - portal.x, playerZ - portal.z) < 11f -> "Portal Plaza"
            hypot(playerX - primaryBuilding.centerX, playerZ - primaryBuilding.centerZ) < 10f -> primaryBuilding.name
            hypot(playerX - 13f, playerZ + 18f) < 9f -> "Rune Shrine"
            else -> "Arrival Ridge"
        }

        _hudState.value = HudState(
            screen = screenMode,
            planet = planet,
            locationName = locName,
            isInterior = activeInterior != null,
            hp = hp,
            maxHp = maxHp,
            shield = shield,
            maxShield = maxShield,
            stamina = stamina,
            lampEnergy = lampEnergy,
            lampMode = lampMode,
            lampUpgradeLevel = lampUpgradeLevel,
            vitalityUpgradeLevel = vitalityUpgradeLevel,
            shieldUpgradeLevel = shieldUpgradeLevel,
            staminaUpgradeLevel = staminaUpgradeLevel,
            equippedWeapon = equippedWeapon,
            ownedWeaponIds = ownedWeaponIds.toSet(),
            attackCooldown = attackCooldown,
            coins = coins,
            crystals = crystals,
            relics = relics,
            medCells = medCells,
            lampShards = lampShards,
            discoveredCount = discoveredLocations.size,
            solvedRunes = runeNodes.count { it.solved },
            totalRunes = runeNodes.size,
            prompt = currentPrompt,
            toastMessage = toastText,
            damageFlash = damageFlash,
            muzzleFlash = muzzleFlash,
            fadeAlpha = fadeAlpha,
            portalBearingDeg = relBearing,
            portalDistance = pDist,
            crosshairLocked = crosshairLocked,
            isSprinting = isSprinting,
            hasSave = hasSave,
            fps = lastFps,
            enemiesNearby = enemiesNear,
            graphicsQuality = graphicsQuality,
            shadowEnabled = shadowEnabled,
            touchSensitivity = touchSensitivity,
            fovDeg = fovDeg,
            invertY = invertY,
            controlOpacity = controlOpacity,
            audioVolume = audioVolume,
            audioMuted = audioMuted,
            discoveredPlanets = discoveredPlanets.toSet(),
            unlockedPortals = unlockedPortals.toSet(),
            playerPosText = "${playerX.toInt()}, ${(-playerZ).toInt()}",
            pulseCooldown = pulseCooldown,
        )
    }

    companion object {
        const val EYE_HEIGHT = 1.62f
    }
}
