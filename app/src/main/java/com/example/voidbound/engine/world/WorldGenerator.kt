package com.example.voidbound.engine.world

import com.example.voidbound.engine.graphics.MeshDataBuilder
import com.example.voidbound.engine.math.Vec3
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates streamed 3D terrain chunks + handcrafted Points of Interest (buildings with
 * enterable doorways, separate 3D interior rooms, rune light puzzles, ancient portal gates,
 * collectibles, and creatures) for each of the 4 planets.
 */
object WorldGenerator {

    const val CHUNK_SIZE = 24f
    const val CHUNK_SEGMENTS = 14

    fun buildChunk(planet: PlanetType, cx: Int, cz: Int, quality: GraphicsQuality): WorldChunk {
        val segs = if (quality == GraphicsQuality.LOW) 10 else CHUNK_SEGMENTS
        val originX = cx * CHUNK_SIZE
        val originZ = cz * CHUNK_SIZE
        val step = CHUNK_SIZE / segs

        val mb = MeshDataBuilder()
        for (iz in 0..segs) {
            val z = originZ + iz * step
            for (ix in 0..segs) {
                val x = originX + ix * step
                val y = TerrainMath.heightAt(planet, x, z)
                val n = TerrainMath.normalAt(planet, x, z)
                val hBlend = ((y + 1.5f) / 3.8f).coerceIn(0f, 1f)
                val isTrail = TerrainMath.isPath(x, z)
                val baseR = lerp(planet.groundRgb[0], planet.groundHighRgb[0], hBlend)
                val baseG = lerp(planet.groundRgb[1], planet.groundHighRgb[1], hBlend)
                val baseB = lerp(planet.groundRgb[2], planet.groundHighRgb[2], hBlend)
                val r = if (isTrail) lerp(baseR, planet.pathRgb[0], 0.72f) else baseR
                val g = if (isTrail) lerp(baseG, planet.pathRgb[1], 0.72f) else baseG
                val b = if (isTrail) lerp(baseB, planet.pathRgb[2], 0.72f) else baseB
                mb.addVertex(x, y, z, n[0], n[1], n[2], ix * 0.65f, iz * 0.65f, r, g, b)
            }
        }
        val stride = segs + 1
        for (iz in 0 until segs) {
            for (ix in 0 until segs) {
                val a = (iz * stride + ix).toShort()
                val b = (iz * stride + ix + 1).toShort()
                val c = ((iz + 1) * stride + ix + 1).toShort()
                val d = ((iz + 1) * stride + ix).toShort()
                mb.addQuad(a, d, c, b)
            }
        }

        // Deterministic procedural flora, boulders, and alien accents avoiding POI clearings
        val props = ArrayList<PropInstance>()
        val occluders = ArrayList<AabbBox>()
        val lights = ArrayList<StaticLight>()
        val seed = (cx * 73856093L) xor (cz * 19349663L) xor (planet.ordinal * 83492791L)
        val rng = Random(seed)

        val propCount = if (quality == GraphicsQuality.LOW) 6 else 10
        for (i in 0 until propCount) {
            val px = originX + rng.nextFloat() * CHUNK_SIZE
            val pz = originZ + rng.nextFloat() * CHUNK_SIZE
            if (isNearPoi(px, pz) || TerrainMath.isPath(px, pz)) continue
            val py = TerrainMath.heightAt(planet, px, pz)
            val roll = rng.nextFloat()
            when {
                roll < 0.48f -> {
                    val s = 0.85f + rng.nextFloat() * 0.65f
                    props.add(
                        PropInstance(
                            id = "tree_${cx}_${cz}_$i",
                            kind = "tree",
                            x = px, y = py - 0.1f, z = pz,
                            scaleX = s, scaleY = s * (0.9f + rng.nextFloat() * 0.4f), scaleZ = s,
                            rotYDeg = rng.nextFloat() * 360f,
                            r = planet.foliageRgb[0], g = planet.foliageRgb[1], b = planet.foliageRgb[2],
                            solid = true, colliderRadius = 0.55f * s, castsShadow = true,
                        )
                    )
                    occluders.add(
                        AabbBox(
                            px - 0.42f * s, py, pz - 0.42f * s,
                            px + 0.42f * s, py + 4.0f * s, pz + 0.42f * s,
                            castsShadow = true,
                        )
                    )
                }
                roll < 0.85f -> {
                    val s = 0.75f + rng.nextFloat() * 0.9f
                    props.add(
                        PropInstance(
                            id = "rock_${cx}_${cz}_$i",
                            kind = "rock",
                            x = px, y = py - 0.12f, z = pz,
                            scaleX = s, scaleY = s * (0.8f + rng.nextFloat() * 0.6f), scaleZ = s,
                            rotYDeg = rng.nextFloat() * 360f,
                            r = planet.rockRgb[0], g = planet.rockRgb[1], b = planet.rockRgb[2],
                            solid = true, colliderRadius = 0.95f * s, castsShadow = true,
                        )
                    )
                    occluders.add(
                        AabbBox(
                            px - 0.85f * s, py, pz - 0.85f * s,
                            px + 0.85f * s, py + 1.55f * s, pz + 0.85f * s,
                            castsShadow = true,
                        )
                    )
                }
                else -> {
                    // Subtle glowing alien crystal formation for deep atmosphere
                    val s = 0.65f + rng.nextFloat() * 0.45f
                    props.add(
                        PropInstance(
                            id = "glow_${cx}_${cz}_$i",
                            kind = "crystal_prop",
                            x = px, y = py, z = pz,
                            scaleX = s, scaleY = s * 1.2f, scaleZ = s,
                            rotYDeg = rng.nextFloat() * 360f,
                            r = planet.accentRgb[0], g = planet.accentRgb[1], b = planet.accentRgb[2],
                            emissive = 0.52f,
                        )
                    )
                    if (lights.size < 2) {
                        lights.add(StaticLight(Vec3(px, py + 0.9f, pz), 6.2f, planet.accentRgb))
                    }
                }
            }
        }

        return WorldChunk(cx, cz, mb.build(), props, occluders, lights)
    }

    private fun isNearPoi(x: Float, z: Float): Boolean {
        if (dist2(x, z, 0f, 0f) < 6.5f) return true       // Spawn
        if (dist2(x, z, -11f, -15f) < 10.5f) return true  // Outpost Building
        if (dist2(x, z, 13f, -18f) < 7.0f) return true    // Rune Shrine
        if (dist2(x, z, 0f, -34f) < 9.5f) return true     // Ancient Portal
        if (dist2(x, z, 18f, 4f) < 5.5f) return true      // East Overlook
        return false
    }

    private fun dist2(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x1 - x2; val dz = z1 - z2
        return kotlin.math.sqrt(dx * dx + dz * dz)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** Handcrafted enterable 3D building for each planet (walls + open door frame + roof). */
    fun buildPrimaryBuilding(planet: PlanetType): BuildingDef {
        val cx = -11f; val cz = -15f
        val by = TerrainMath.heightAt(planet, cx, cz)
        val w = 7.6f; val h = 4.2f; val d = 6.8f
        val wallT = 0.55f
        val doorW = 2.1f
        val doorH = 2.75f
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f

        val boxes = listOf(
            // Back wall (-Z)
            AabbBox(x0, by, z0, x1, by + h, z0 + wallT, true),
            // Left wall (-X)
            AabbBox(x0, by, z0, x0 + wallT, by + h, z1, true),
            // Right wall (+X)
            AabbBox(x1 - wallT, by, z0, x1, by + h, z1, true),
            // Front wall left of doorway
            AabbBox(x0, by, z1 - wallT, cx - doorW * 0.5f, by + h, z1, true),
            // Front wall right of doorway
            AabbBox(cx + doorW * 0.5f, by, z1 - wallT, x1, by + h, z1, true),
            // Front lintel above doorway
            AabbBox(cx - doorW * 0.5f, by + doorH, z1 - wallT, cx + doorW * 0.5f, by + h, z1, true),
            // Roof slab with overhang
            AabbBox(x0 - 0.55f, by + h, z0 - 0.55f, x1 + 0.55f, by + h + 0.45f, z1 + 0.55f, true),
            // Roof parapet ridge
            AabbBox(cx - 2.1f, by + h + 0.45f, cz - 1.6f, cx + 2.1f, by + h + 1.05f, cz + 1.6f, true),
        )

        val (name, wallColor) = when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> "Abandoned Outpost" to floatArrayOf(0.40f, 0.44f, 0.48f)
            PlanetType.HOLLOW_DEPTHS -> "Basalt Relay Station" to floatArrayOf(0.32f, 0.37f, 0.45f)
            PlanetType.LOST_CIVILIZATION -> "Sunless Archive" to floatArrayOf(0.56f, 0.50f, 0.40f)
            PlanetType.DEMONIC_REALM -> "Obsidian Sanctum" to floatArrayOf(0.34f, 0.20f, 0.22f)
        }

        return BuildingDef(
            id = "bldg_${planet.id}_main",
            name = name,
            centerX = cx, baseY = by, centerZ = cz,
            width = w, height = h, depth = d,
            doorSideZ = 1f,
            interiorId = "int_${planet.id}_main",
            boxes = boxes,
            wallColor = wallColor,
            doorPos = Vec3(cx, by, z1 - 0.1f),
            lightColor = planet.accentRgb,
        )
    }

    /** Independent 3D Interior Room loaded smoothly when stepping through the building door. */
    fun buildInterior(planet: PlanetType): InteriorDef {
        val id = "int_${planet.id}_main"
        val w = 13f; val d = 14f; val h = 4.6f
        val hw = w * 0.5f; val hd = d * 0.5f
        val t = 0.6f
        val wallBoxes = listOf(
            // Perimeter walls
            AabbBox(-hw - t, 0f, -hd - t, hw + t, h, -hd, true),     // North wall
            AabbBox(-hw - t, 0f, hd, hw + t, h, hd + t, true),       // South wall
            AabbBox(-hw - t, 0f, -hd, -hw, h, hd, true),             // West wall
            AabbBox(hw, 0f, -hd, hw + t, h, hd, true),               // East wall
            // Interior shadow-casting support pillars creating eerie blind corners!
            AabbBox(-3.6f, 0f, -3.2f, -2.6f, h, -2.2f, true),
            AabbBox(2.6f, 0f, -3.2f, 3.6f, h, -2.2f, true),
            AabbBox(-3.6f, 0f, 1.8f, -2.6f, h, 2.8f, true),
            AabbBox(2.6f, 0f, 1.8f, 3.6f, h, 2.8f, true),
            // Interior partition wall hiding a treasure alcove at the back-right
            AabbBox(-0.6f, 0f, -5.2f, 0.4f, 3.8f, -1.6f, true),
        )
        val props = listOf(
            // Workbench / console
            PropInstance("int_console", "table", -4.8f, 0f, -4.8f, 2.2f, 1.1f, 1.1f, 0f, 0.34f, 0.38f, 0.44f, solid = true, colliderRadius = 0.8f, texKind = 1),
            // Supply crate
            PropInstance("int_crate1", "crate", 4.7f, 0f, 4.4f, 1.15f, 1.05f, 1.15f, 12f, 0.42f, 0.36f, 0.28f, solid = true, colliderRadius = 0.7f, texKind = 1),
            // Glowing shrine crystal in alcove
            PropInstance("int_crystal", "crystal_prop", 3.6f, 0f, -5.2f, 0.9f, 1.3f, 0.9f, 25f, planet.accentRgb[0], planet.accentRgb[1], planet.accentRgb[2], emissive = 0.8f),
        )

        val (name, emergencyLight) = when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> "Outpost Interior" to Vec3(-4.5f, 2.8f, -4.6f)
            PlanetType.HOLLOW_DEPTHS -> "Relay Chamber" to Vec3(3.6f, 2.4f, -4.8f)
            PlanetType.LOST_CIVILIZATION -> "Archive Sanctum" to null // pitch black interior!
            PlanetType.DEMONIC_REALM -> "Inner Ritual Vault" to Vec3(0f, 2.6f, -5.2f)
        }

        return InteriorDef(
            id = id,
            name = name,
            planet = planet,
            width = w, depth = d, height = h,
            spawnPos = Vec3(0f, 0f, hd - 1.9f),
            exitDoorPos = Vec3(0f, 0f, hd - 0.35f),
            ambientRgb = if (emergencyLight == null) floatArrayOf(0.015f, 0.015f, 0.020f) else floatArrayOf(0.032f, 0.036f, 0.048f),
            fogRgb = floatArrayOf(0.008f, 0.010f, 0.016f),
            fogDensity = 0.075f,
            emergencyLightPos = emergencyLight,
            emergencyLightRgb = if (planet == PlanetType.DEMONIC_REALM) floatArrayOf(0.95f, 0.25f, 0.18f) else floatArrayOf(0.24f, 0.72f, 0.78f),
            wallBoxes = wallBoxes,
            props = props,
        )
    }

    fun buildPortal(planet: PlanetType): PortalDef {
        val px = 0f; val pz = -34f
        val py = TerrainMath.heightAt(planet, px, pz)
        return PortalDef(
            id = "portal_${planet.id}",
            name = "Ancient Portal",
            x = px, y = py, z = pz,
            rotYDeg = 0f,
            defaultTargetPlanet = when (planet) {
                PlanetType.FORGOTTEN_FRONTIER -> PlanetType.HOLLOW_DEPTHS
                PlanetType.HOLLOW_DEPTHS -> PlanetType.LOST_CIVILIZATION
                PlanetType.LOST_CIVILIZATION -> PlanetType.DEMONIC_REALM
                PlanetType.DEMONIC_REALM -> PlanetType.FORGOTTEN_FRONTIER
            },
            unlockedInitially = true,
        )
    }

    /** Subtle trail beacon stones leading player along the main path without killing the mystery. */
    fun buildTrailLanterns(planet: PlanetType): List<StaticLight> {
        val pts = listOf(
            Pair(0f, -5f),
            Pair(-2.8f, -11.5f),
            Pair(-8.8f, -11.2f),
            Pair(2.6f, -21f),
        )
        return pts.map { (x, z) ->
            val y = TerrainMath.heightAt(planet, x, z) + 0.65f
            StaticLight(Vec3(x, y, z), 4.6f, floatArrayOf(planet.accentRgb[0] * 0.55f, planet.accentRgb[1] * 0.55f, planet.accentRgb[2] * 0.55f))
        }
    }

    fun buildCollectibles(planet: PlanetType): List<CollectibleDef> {
        val intId = "int_${planet.id}_main"
        val p = planet.id
        fun extItem(id: String, type: ItemType, x: Float, z: Float) =
            CollectibleDef("${p}_$id", type, x, TerrainMath.heightAt(planet, x, z), z, "exterior", planet)

        return listOf(
            // Visible early reward guiding player forward
            extItem("coin_start", ItemType.ANCIENT_COIN, -0.8f, -7.2f),
            extItem("crystal_path", ItemType.VOID_CRYSTAL, 1.5f, -20.5f),
            extItem("med_outpost", ItemType.MED_CELL, -6.2f, -11.5f),
            extItem("shard_rune", ItemType.LAMP_SHARD, 13.0f, -16.0f),
            extItem("coin_east", ItemType.ANCIENT_COIN, 17.5f, 3.8f),
            extItem("crystal_portal", ItemType.VOID_CRYSTAL, -4.6f, -31.5f),
            // Inside the 3D Building Interior (separate dark room rewards!)
            CollectibleDef("${p}_int_coin", ItemType.ANCIENT_COIN, -4.2f, 0.0f, 1.2f, intId, planet),
            CollectibleDef("${p}_int_med", ItemType.MED_CELL, -4.4f, 0.0f, -3.5f, intId, planet),
            CollectibleDef("${p}_int_relic", ItemType.ALIEN_RELIC, 3.6f, 0.0f, -4.4f, intId, planet),
        )
    }

    fun buildRuneNodes(planet: PlanetType): List<RunePuzzleNode> {
        val p = planet.id
        return listOf(
            RunePuzzleNode(
                id = "${p}_rune_shrine",
                x = 13f, y = TerrainMath.heightAt(planet, 13f, -18f), z = -18f,
                roomId = "exterior", planet = planet,
            ),
            RunePuzzleNode(
                id = "${p}_rune_portal",
                x = -5.4f, y = TerrainMath.heightAt(planet, -5.4f, -28f), z = -28f,
                roomId = "exterior", planet = planet,
            ),
        )
    }

    fun buildEnemies(planet: PlanetType): List<EnemyEntity> {
        val intId = "int_${planet.id}_main"
        val p = planet.id
        fun extEnemy(id: String, kind: EnemyKind, x: Float, z: Float) =
            EnemyEntity(
                id = "${p}_$id", kind = kind, roomId = "exterior",
                x = x, y = TerrainMath.heightAt(planet, x, z), z = z,
                homeX = x, homeZ = z, bobPhase = abs(sin(x.toDouble()).toFloat()) * 6f,
            )

        return when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> listOf(
                extEnemy("stalker_1", EnemyKind.STALKER_SCOUT, 7.5f, -13f),
                extEnemy("wisp_1", EnemyKind.LIGHT_WISP, -5.5f, -23f),
                extEnemy("demon_portal", EnemyKind.SHADOW_DEMON, 5.0f, -29f),
                EnemyEntity("${p}_int_stalker", EnemyKind.STALKER_SCOUT, intId, 2.2f, 0f, -1.8f, 2.2f, -1.8f),
            )
            PlanetType.HOLLOW_DEPTHS -> listOf(
                extEnemy("stalker_1", EnemyKind.STALKER_SCOUT, -6.5f, -20f),
                extEnemy("stalker_2", EnemyKind.STALKER_SCOUT, 9.5f, -14f),
                extEnemy("wisp_1", EnemyKind.LIGHT_WISP, 4.5f, -11f),
                extEnemy("demon_1", EnemyKind.SHADOW_DEMON, -3.8f, -29f),
                EnemyEntity("${p}_int_demon", EnemyKind.SHADOW_DEMON, intId, 3.0f, 0f, -2.5f, 3.0f, -2.5f),
            )
            PlanetType.LOST_CIVILIZATION -> listOf(
                extEnemy("guardian_1", EnemyKind.ANCIENT_GUARDIAN, 0f, -24f),
                extEnemy("stalker_1", EnemyKind.STALKER_SCOUT, 11f, -16f),
                extEnemy("wisp_1", EnemyKind.LIGHT_WISP, -8f, -24f),
                EnemyEntity("${p}_int_guard", EnemyKind.ANCIENT_GUARDIAN, intId, 0f, 0f, -4.0f, 0f, -4.0f),
            )
            PlanetType.DEMONIC_REALM -> listOf(
                extEnemy("demon_1", EnemyKind.SHADOW_DEMON, 6.5f, -15f),
                extEnemy("demon_2", EnemyKind.SHADOW_DEMON, -7.5f, -26f),
                extEnemy("guardian_boss", EnemyKind.ANCIENT_GUARDIAN, 0f, -27f),
                EnemyEntity("${p}_int_demon", EnemyKind.SHADOW_DEMON, intId, 2.5f, 0f, -3.5f, 2.5f, -3.5f),
            )
        }
    }
}
