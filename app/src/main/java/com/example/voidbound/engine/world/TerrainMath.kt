package com.example.voidbound.engine.world

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic height sampler with flattened pads for handcrafted Points of Interest
 * (spawn beacon, outpost building, rune shrine, ancient portal) and winding exploration paths.
 */
object TerrainMath {

    fun heightAt(planet: PlanetType, x: Float, z: Float): Float {
        val seed = when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> 0.0f
            PlanetType.HOLLOW_DEPTHS -> 13.7f
            PlanetType.LOST_CIVILIZATION -> 27.3f
            PlanetType.DEMONIC_REALM -> 41.9f
        }
        val macro = sin((x * 0.048f + seed).toDouble()).toFloat() *
            cos((z * 0.044f - seed * 0.4f).toDouble()).toFloat() * 2.2f
        val mid = sin(((x + z) * 0.11f + seed).toDouble()).toFloat() * 0.65f
        val ridge = cos(((x * 0.09f - z * 0.08f) + seed * 0.7f).toDouble()).toFloat() * 0.55f

        val raw = when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> macro * 0.85f + mid + ridge * 0.6f
            PlanetType.HOLLOW_DEPTHS -> macro * 0.65f + mid * 0.8f - 0.5f * kotlin.math.abs(sin((x * 0.06f).toDouble()).toFloat())
            PlanetType.LOST_CIVILIZATION -> (macro * 0.4f + mid * 0.35f) * 0.75f
            PlanetType.DEMONIC_REALM -> macro * 1.15f + mid * 1.1f + ridge * 0.9f
        }

        // Flatten handcrafted POI zones smoothly so buildings/doors/portals rest cleanly on ground
        var flatMask = 0f
        flatMask = maxOf(flatMask, padWeight(x, z, 0f, 0f, 5.5f, 11f))         // Arrival ridge
        flatMask = maxOf(flatMask, padWeight(x, z, -11f, -15f, 8.5f, 14f))    // Outpost building
        flatMask = maxOf(flatMask, padWeight(x, z, 13f, -18f, 6.5f, 11f))     // Rune shrine alcove
        flatMask = maxOf(flatMask, padWeight(x, z, 0f, -34f, 8.0f, 14f))      // Ancient Portal plaza
        flatMask = maxOf(flatMask, padWeight(x, z, 18f, 4f, 5.0f, 9f))        // East relic overlook

        // Gently flatten main exploration trail (x near 0 going north toward -34, branching to outpost)
        val pathDist = kotlin.math.abs(x + sin((z * 0.09f).toDouble()).toFloat() * 2.2f)
        if (z in -38f..6f && pathDist < 4.8f) {
            val w = 1f - ((pathDist - 1.8f) / 3.0f).coerceIn(0f, 1f)
            flatMask = maxOf(flatMask, w * 0.72f)
        }
        return raw * (1f - flatMask)
    }

    fun isPath(x: Float, z: Float): Boolean {
        val mainTrail = z in -36f..4f && kotlin.math.abs(x + sin((z * 0.09f).toDouble()).toFloat() * 2.2f) < 2.4f
        val branchLeft = x in -14f..1f && kotlin.math.abs(z - (-11.5f + x * 0.15f)) < 2.2f
        val branchRight = x in -1f..14f && kotlin.math.abs(z - (-14f - x * 0.22f)) < 2.0f
        return mainTrail || branchLeft || branchRight
    }

    fun normalAt(planet: PlanetType, x: Float, z: Float): FloatArray {
        val e = 0.35f
        val hL = heightAt(planet, x - e, z)
        val hR = heightAt(planet, x + e, z)
        val hD = heightAt(planet, x, z - e)
        val hU = heightAt(planet, x, z + e)
        val nx = hL - hR
        val ny = 2f * e
        val nz = hD - hU
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        return floatArrayOf(nx / len, ny / len, nz / len)
    }

    private fun padWeight(x: Float, z: Float, px: Float, pz: Float, innerR: Float, outerR: Float): Float {
        val dx = x - px
        val dz = z - pz
        val d = sqrt(dx * dx + dz * dz)
        if (d <= innerR) return 1f
        if (d >= outerR) return 0f
        val t = (outerR - d) / (outerR - innerR)
        return t * t * (3f - 2f * t)
    }
}
