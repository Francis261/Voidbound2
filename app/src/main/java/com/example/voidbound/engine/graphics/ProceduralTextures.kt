package com.example.voidbound.engine.graphics

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates crisp tileable procedural OpenGL textures using bulk IntArray writes
 * so startup completes rapidly and never stalls SurfaceSyncGroup on first frame.
 */
class ProceduralTextures {
    var terrainTex: Int = 0
    var stoneTex: Int = 0
    var metalTex: Int = 0
    var whiteTex: Int = 0
    var runeTex: Int = 0
    var portalTex: Int = 0

    fun init() {
        terrainTex = upload(makeTerrainBitmap(64))
        stoneTex = upload(makeStoneBitmap(64))
        metalTex = upload(makeMetalBitmap(64))
        whiteTex = upload(makeWhiteBitmap())
        runeTex = upload(makeRuneBitmap(64))
        portalTex = upload(makePortalBitmap(64), repeat = false)
    }

    fun dispose() {
        val ids = intArrayOf(terrainTex, stoneTex, metalTex, whiteTex, runeTex, portalTex)
        GLES20.glDeleteTextures(ids.size, ids, 0)
    }

    private fun upload(bitmap: Bitmap, repeat: Boolean = true): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return ids[0]
    }

    private fun makeWhiteBitmap(): Bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.WHITE)
    }

    private fun makeBitmap(size: Int, pixels: IntArray): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, size, 0, 0, size, size)
        }

    private fun makeTerrainBitmap(size: Int): Bitmap {
        val rng = Random(42)
        val px = IntArray(size * size)
        val twoPi = Math.PI * 2.0 / size
        for (y in 0 until size) {
            val ny = y * twoPi
            val row = y * size
            for (x in 0 until size) {
                val nx = x * twoPi
                val wave = (sin(nx * 3) * sin(ny * 3) * 0.5 + sin(nx * 7 + ny * 5) * 0.25) * 28.0
                val grit = rng.nextInt(-18, 19)
                val pebble = if ((x * 13 + y * 29) % 41 == 0) 24 else 0
                val v = (186 + wave.toInt() + grit + pebble).coerceIn(110, 245)
                px[row + x] = Color.rgb(v, (v * 0.99f).toInt(), (v * 1.02f).toInt().coerceAtMost(255))
            }
        }
        return makeBitmap(size, px)
    }

    private fun makeStoneBitmap(size: Int): Bitmap {
        val rng = Random(77)
        val px = IntArray(size * size)
        val blockH = size / 4
        val blockW = size / 2
        for (y in 0 until size) {
            val rIdx = y / blockH
            val rowOffset = if (rIdx % 2 == 0) 0 else blockW / 2
            val ly = y % blockH
            val row = y * size
            for (x in 0 until size) {
                val lx = (x + rowOffset) % blockW
                val mortar = ly < 2 || lx < 2
                val grain = rng.nextInt(-14, 15)
                val crack = if (((x + y * 2) % 53 == 0) && !mortar) -28 else 0
                val shade = if (mortar) 92 + grain / 2 else 192 + grain + crack + (if (ly < 4 || lx < 4) 14 else 0)
                val c = shade.coerceIn(70, 240)
                px[row + x] = Color.rgb(c, c, (c * 1.03f).toInt().coerceAtMost(255))
            }
        }
        return makeBitmap(size, px)
    }

    private fun makeMetalBitmap(size: Int): Bitmap {
        val rng = Random(101)
        val px = IntArray(size * size)
        val half = size / 2
        for (y in 0 until size) {
            val row = y * size
            val brushY = if (y % 2 == 0) 5 else -4
            for (x in 0 until size) {
                val panelSeam = (x % half < 1) || (y % half < 1)
                val rivet = ((x % half == 4 || x % half == half - 4) && (y % half == 4 || y % half == half - 4))
                val v = when {
                    panelSeam -> 80
                    rivet -> 240
                    else -> 182 + rng.nextInt(-8, 9) + brushY
                }.coerceIn(60, 245)
                px[row + x] = Color.rgb(v, (v * 1.01f).toInt().coerceAtMost(255), (v * 1.05f).toInt().coerceAtMost(255))
            }
        }
        return makeBitmap(size, px)
    }

    private fun makeRuneBitmap(size: Int): Bitmap {
        val px = IntArray(size * size)
        val half = size * 0.5f
        for (y in 0 until size) {
            val dy = (y - half) / half
            val row = y * size
            for (x in 0 until size) {
                val dx = (x - half) / half
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                val outerRing = kotlin.math.abs(dist - 0.72f) < 0.065f
                val innerRing = kotlin.math.abs(dist - 0.40f) < 0.055f
                val diamond = kotlin.math.abs(kotlin.math.abs(dx) + kotlin.math.abs(dy) - 0.62f) < 0.055f
                val axis = (kotlin.math.abs(dx) < 0.05f && dist < 0.85f) || (kotlin.math.abs(dy) < 0.05f && dist < 0.52f)
                val v = if (outerRing || innerRing || diamond || axis) 255 else 110
                px[row + x] = Color.rgb(v, v, v)
            }
        }
        return makeBitmap(size, px)
    }

    private fun makePortalBitmap(size: Int): Bitmap {
        val px = IntArray(size * size)
        val half = size * 0.5f
        for (y in 0 until size) {
            val dy = (y - half) / half
            val row = y * size
            for (x in 0 until size) {
                val dx = (x - half) / half
                val r = kotlin.math.sqrt(dx * dx + dy * dy)
                if (r > 1f) {
                    px[row + x] = 0
                } else {
                    val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
                    val swirl = sin((angle * 4f + r * 9f).toDouble()).toFloat() * 0.5f + 0.5f
                    val rim = kotlin.math.max(0f, (r - 0.65f) / 0.35f)
                    val core = kotlin.math.max(0f, 1f - r * 1.15f)
                    val alpha = ((0.35f + swirl * 0.45f + rim * 0.2f) * (1f - r * r * r) * 255f).toInt().coerceIn(0, 255)
                    val cr = ((0.2f + core * 0.8f + swirl * 0.2f) * 255f).toInt().coerceIn(0, 255)
                    val cg = ((0.75f + core * 0.25f) * 255f).toInt().coerceIn(0, 255)
                    val cb = ((0.85f + rim * 0.15f) * 255f).toInt().coerceIn(0, 255)
                    px[row + x] = Color.argb(alpha, cr, cg, cb)
                }
            }
        }
        return makeBitmap(size, px)
    }
}
