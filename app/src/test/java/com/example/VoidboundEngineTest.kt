package com.example

import com.example.voidbound.engine.audio.VoidAudioEngine
import com.example.voidbound.engine.core.GameEngine
import com.example.voidbound.engine.world.*
import org.junit.Assert.*
import org.junit.Test

class VoidboundEngineTest {

    @Test
    fun terrainPadsAreFlatAtKeyPois() {
        val frontier = PlanetType.FORGOTTEN_FRONTIER
        assertEquals(0f, TerrainMath.heightAt(frontier, 0f, 0f), 0.01f)
        assertEquals(0f, TerrainMath.heightAt(frontier, -11f, -15f), 0.01f)
        assertEquals(0f, TerrainMath.heightAt(frontier, 0f, -34f), 0.01f)
    }

    @Test
    fun worldGeneratorCreatesBuildingWithDoorwayAndInterior() {
        for (planet in PlanetType.entries) {
            val building = WorldGenerator.buildPrimaryBuilding(planet)
            val interior = WorldGenerator.buildInterior(planet)
            val portal = WorldGenerator.buildPortal(planet)
            val collectibles = WorldGenerator.buildCollectibles(planet)
            val enemies = WorldGenerator.buildEnemies(planet)

            assertTrue(building.boxes.isNotEmpty())
            assertTrue(interior.wallBoxes.isNotEmpty())
            assertEquals(interior.id, building.interiorId)
            assertTrue(collectibles.any { it.roomId == interior.id })
            assertTrue(collectibles.any { it.roomId == "exterior" })
            assertTrue(enemies.isNotEmpty())
            assertEquals(planet.id, portal.id.removePrefix("portal_"))
        }
    }

    @Test
    fun firstPersonCameraMovementAndPersistenceWork() {
        var saved = false
        val engine = GameEngine(VoidAudioEngine()) { saved = true }
        engine.startNewGame()
        assertTrue(saved)
        assertEquals(ScreenMode.PLAYING, engine.screenMode)
        assertEquals(engine.playerY + GameEngine.EYE_HEIGHT, engine.camY, 0.1f)

        val startZ = engine.playerZ
        engine.moveInputY = 1f
        repeat(20) { engine.update(0.05f) }
        assertTrue("Player should move forward (-Z)", engine.playerZ < startZ - 1f)

        val snap = engine.makeSnapshot()
        assertEquals(engine.equippedWeapon.id, snap.equippedWeaponId)

        val restored = GameEngine(VoidAudioEngine()) {}
        restored.continueFromSave(snap)
        assertEquals(snap.planetId, restored.planet.id)
        assertEquals(snap.equippedWeaponId, restored.equippedWeapon.id)
    }

    @Test
    fun arsenalStoreAndUpgradesWork() {
        val engine = GameEngine(VoidAudioEngine()) {}
        engine.startNewGame()
        engine.coins = 300
        engine.crystals = 5

        // Unlock & equip Void Blade
        engine.selectOrBuyWeapon(WeaponDef.VOID_BLADE)
        assertEquals(WeaponDef.VOID_BLADE, engine.equippedWeapon)
        assertTrue(WeaponDef.VOID_BLADE.id in engine.ownedWeaponIds)

        // Store purchase
        val startMeds = engine.medCells
        engine.purchaseStoreOffer(StoreOffer.MED_PACK)
        assertEquals(startMeds + 2, engine.medCells)

        // Shield & Lamp upgrades
        engine.upgradeShield()
        assertEquals(2, engine.shieldUpgradeLevel)
        engine.upgradeLamp()
        assertEquals(2, engine.lampUpgradeLevel)
    }

    @Test
    fun lampModeCyclesProperly() {
        val engine = GameEngine(VoidAudioEngine()) {}
        engine.startNewGame()
        assertEquals(LampMode.NORMAL, engine.lampMode)
        engine.cycleLampMode()
        assertEquals(LampMode.FLARE, engine.lampMode)
        val flareRange = engine.currentLampRange()
        engine.cycleLampMode()
        assertEquals(LampMode.DIM, engine.lampMode)
        assertTrue(flareRange > engine.currentLampRange())
    }
}
