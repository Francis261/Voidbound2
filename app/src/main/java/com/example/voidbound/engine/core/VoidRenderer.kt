package com.example.voidbound.engine.core

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import com.example.voidbound.engine.graphics.*
import com.example.voidbound.engine.math.Mat4Utils
import com.example.voidbound.engine.world.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * First-Person OpenGL ES 2.0 3D Renderer for VOIDBOUND (landscape).
 * Renders the shadowed dark 3D world followed by a dedicated depth-cleared
 * First-Person Viewmodel pass showing ONLY the player's armored hand gripping
 * the swaying lantern (right) and the equipped Arsenal weapon (left).
 */
class VoidRenderer(
    private val engine: GameEngine,
) : GLSurfaceView.Renderer {

    private lateinit var worldShader: ShaderProgram
    private lateinit var unlitShader: ShaderProgram
    private lateinit var particleShader: ShaderProgram
    private lateinit var textures: ProceduralTextures
    private lateinit var assets: VoidAssetLibrary.SharedMeshes

    private val chunks = HashMap<Long, WorldChunk>()
    private var loadedRevision = -1

    private val projMatrix = FloatArray(16)
    private val vmProjMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private var viewportAspect = 16f / 9f
    private var viewportHeight = 720f
    private var lastFov = -1f

    private val occMinArr = FloatArray(VoidShaders.MAX_OCCLUDERS * 3)
    private val occMaxArr = FloatArray(VoidShaders.MAX_OCCLUDERS * 3)
    private val extraPosArr = FloatArray(VoidShaders.MAX_EXTRA_LIGHTS * 4)
    private val extraColArr = FloatArray(VoidShaders.MAX_EXTRA_LIGHTS * 3)

    private val maxParticleFloats = 300 * 8
    private val particleArray = FloatArray(maxParticleFloats)
    private val particleBuffer: FloatBuffer = ByteBuffer.allocateDirect(maxParticleFloats * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var lastFrameMs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        worldShader = ShaderProgram(VoidShaders.WORLD_VERTEX, VoidShaders.WORLD_FRAGMENT, "VoidWorld")
        unlitShader = ShaderProgram(VoidShaders.UNLIT_VERTEX, VoidShaders.UNLIT_FRAGMENT, "VoidUnlit")
        particleShader = ShaderProgram(VoidShaders.PARTICLE_VERTEX, VoidShaders.PARTICLE_FRAGMENT, "VoidParticles")

        textures = ProceduralTextures().apply { init() }
        assets = VoidAssetLibrary.buildAll()

        chunks.clear()
        loadedRevision = -1
        lastFov = -1f
        lastFrameMs = SystemClock.elapsedRealtime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewportHeight = height.toFloat().coerceAtLeast(1f)
        viewportAspect = width.toFloat() / viewportHeight
        lastFov = -1f
        updateProjectionIfNeeded()
    }

    private fun updateProjectionIfNeeded() {
        val fov = engine.fovDeg.coerceIn(55f, 84f)
        if (abs(fov - lastFov) > 0.2f) {
            lastFov = fov
            Mat4Utils.perspective(projMatrix, fov, viewportAspect, 0.12f, 92f)
            Mat4Utils.perspective(vmProjMatrix, 56f, viewportAspect, 0.05f, 6f)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtime()
        val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastFrameMs = now

        engine.update(dt)
        updateProjectionIfNeeded()

        if (loadedRevision != engine.worldRevision) {
            clearChunks()
            loadedRevision = engine.worldRevision
        }
        val interior = engine.activeInterior
        if (interior == null) streamChunks()

        val fog = interior?.fogRgb ?: engine.planet.fogRgb
        GLES20.glClearColor(fog[0], fog[1], fog[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        Mat4Utils.lookAt(
            viewMatrix,
            engine.camX, engine.camY, engine.camZ,
            engine.camLookX, engine.camLookY, engine.camLookZ,
        )
        Mat4Utils.multiply(vpMatrix, projMatrix, viewMatrix)

        worldShader.use()
        setupLightingUniforms(interior)

        if (interior != null) drawInterior(interior) else drawExterior()

        val roomId = interior?.id ?: "exterior"
        drawEnemies(roomId)
        drawCollectibles(roomId)
        drawTranslucentEffects(interior)

        // Dedicated depth-cleared First-Person Viewmodel pass (ONLY player hands + lamp + equipped weapon!)
        drawFirstPersonViewmodel()
    }

    private fun clearChunks() {
        chunks.values.forEach { it.dispose() }
        chunks.clear()
        engine.chunkOccluders = emptyList()
        engine.chunkProps = emptyList()
    }

    private fun streamChunks() {
        val radius = engine.graphicsQuality.chunkRadius
        val pcx = kotlin.math.floor(engine.playerX / WorldGenerator.CHUNK_SIZE).toInt()
        val pcz = kotlin.math.floor(engine.playerZ / WorldGenerator.CHUNK_SIZE).toInt()
        val keep = HashSet<Long>()
        val allOcc = ArrayList<AabbBox>()
        val allProps = ArrayList<PropInstance>()

        // Prioritize closest chunks (especially current chunk & forward north chunk)
        val needed = ArrayList<Pair<Int, Int>>()
        for (dz in -radius..radius) {
            for (dx in -radius..radius) {
                val cx = pcx + dx
                val cz = pcz + dz
                val key = (cx.toLong() shl 32) xor (cz.toLong() and 0xffffffffL)
                keep.add(key)
                if (key !in chunks) {
                    needed.add(Pair(cx, cz))
                }
            }
        }
        // Build at most 2 chunks per frame so initial swap finishes fast (<100ms)
        val buildCap = if (chunks.isEmpty()) 2 else 1
        needed.sortBy { (cx, cz) ->
            val dx = cx - pcx
            val dz = cz - pcz
            dx * dx + dz * dz
        }
        var built = 0
        for ((cx, cz) in needed) {
            if (built >= buildCap) break
            val key = (cx.toLong() shl 32) xor (cz.toLong() and 0xffffffffL)
            chunks[key] = WorldGenerator.buildChunk(engine.planet, cx, cz, engine.graphicsQuality)
            built++
        }

        val it = chunks.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.key !in keep) {
                e.value.dispose()
                it.remove()
            } else {
                val dx = abs(e.value.cx - pcx)
                val dz = abs(e.value.cz - pcz)
                if (dx <= 1 && dz <= 1) {
                    allOcc.addAll(e.value.occluders)
                    allProps.addAll(e.value.props)
                }
            }
        }
        engine.chunkOccluders = allOcc
        engine.chunkProps = allProps
    }

    private fun setupLightingUniforms(interior: InteriorDef?) {
        val lp = engine.lampPos
        val ld = engine.lampDir
        GLES20.glUniform3f(worldShader.uniform("uCameraPos"), engine.camX, engine.camY, engine.camZ)
        GLES20.glUniform3f(worldShader.uniform("uLampPos"), lp.x, lp.y, lp.z)
        GLES20.glUniform3f(worldShader.uniform("uLampDir"), ld.x, ld.y, ld.z)
        val isFlare = engine.lampMode == LampMode.FLARE
        GLES20.glUniform3f(
            worldShader.uniform("uLampColor"),
            1.0f,
            if (isFlare) 0.88f else 0.74f,
            if (isFlare) 0.58f else 0.40f,
        )
        GLES20.glUniform1f(worldShader.uniform("uLampRange"), engine.currentLampRange())
        GLES20.glUniform1f(worldShader.uniform("uLampIntensity"), engine.currentLampIntensity() + engine.muzzleFlash * 0.8f)
        GLES20.glUniform1f(worldShader.uniform("uLampConeMix"), engine.lampMode.coneMix)

        val amb = interior?.ambientRgb ?: engine.planet.ambientRgb
        val fog = interior?.fogRgb ?: engine.planet.fogRgb
        val fogD = interior?.fogDensity ?: engine.planet.fogDensity
        GLES20.glUniform3f(worldShader.uniform("uAmbientColor"), amb[0], amb[1], amb[2])
        GLES20.glUniform3f(worldShader.uniform("uFogColor"), fog[0], fog[1], fog[2])
        GLES20.glUniform1f(worldShader.uniform("uFogDensity"), fogD)
        GLES20.glUniform1f(worldShader.uniform("uShadowEnabled"), if (engine.shadowEnabled && engine.graphicsQuality.shadows) 1f else 0f)
        GLES20.glUniform1f(worldShader.uniform("uQuality"), engine.graphicsQuality.qualityFloat)
        GLES20.glUniform1f(worldShader.uniform("uPulseRadius"), engine.pulseRadius)
        GLES20.glUniform1f(worldShader.uniform("uPulseIntensity"), engine.pulseIntensity)
        GLES20.glUniform3f(worldShader.uniform("uPulseCenter"), engine.pulseCenter.x, engine.pulseCenter.y, engine.pulseCenter.z)
        GLES20.glUniform1f(worldShader.uniform("uHitFlash"), 0f)
        GLES20.glUniform1f(worldShader.uniform("uRuneReveal"), 0f)
        GLES20.glUniform1f(worldShader.uniform("uSelfLit"), 0f)
        GLES20.glUniform3f(worldShader.uniform("uEmissiveTint"), 0f, 0f, 0f)
        GLES20.glUniform1f(worldShader.uniform("uEmissiveStrength"), 0f)
        GLES20.glUniform1f(worldShader.uniform("uTexScale"), 1f)

        val candidates = ArrayList<AabbBox>()
        if (interior != null) {
            candidates.addAll(interior.wallBoxes)
        } else {
            candidates.addAll(engine.primaryBuilding.boxes)
            candidates.addAll(engine.chunkOccluders)
        }
        val sortedOcc = candidates
            .filter { it.castsShadow && hypot(it.centerX - lp.x, it.centerZ - lp.z) < 22f }
            .sortedBy { hypot(it.centerX - lp.x, it.centerZ - lp.z) }
            .take(VoidShaders.MAX_OCCLUDERS)

        for (i in sortedOcc.indices) {
            val b = sortedOcc[i]
            occMinArr[i * 3] = b.minX; occMinArr[i * 3 + 1] = b.minY; occMinArr[i * 3 + 2] = b.minZ
            occMaxArr[i * 3] = b.maxX; occMaxArr[i * 3 + 1] = b.maxY; occMaxArr[i * 3 + 2] = b.maxZ
        }
        GLES20.glUniform1i(worldShader.uniform("uOccluderCount"), sortedOcc.size)
        if (sortedOcc.isNotEmpty()) {
            GLES20.glUniform3fv(worldShader.uniform("uOccMin"), sortedOcc.size, occMinArr, 0)
            GLES20.glUniform3fv(worldShader.uniform("uOccMax"), sortedOcc.size, occMaxArr, 0)
        }

        val lightList = ArrayList<StaticLight>()
        if (interior != null) {
            interior.emergencyLightPos?.let {
                val fl = 0.72f + 0.28f * sin(engine.worldTime * 6.5f)
                lightList.add(StaticLight(it, 7.5f, floatArrayOf(interior.emergencyLightRgb[0] * fl, interior.emergencyLightRgb[1] * fl, interior.emergencyLightRgb[2] * fl)))
            }
            lightList.add(StaticLight(interior.exitDoorPos.copy(y = 1.6f), 4.8f, floatArrayOf(0.88f, 0.72f, 0.38f)))
        } else {
            val p = engine.portal
            val pPulse = 0.85f + 0.22f * sin(engine.worldTime * 2.8f)
            lightList.add(StaticLight(com.example.voidbound.engine.math.Vec3(p.x, p.y + 2.6f, p.z + 0.4f), 13.5f, floatArrayOf(engine.planet.accentRgb[0] * pPulse, engine.planet.accentRgb[1] * pPulse, engine.planet.accentRgb[2] * pPulse)))
            val b = engine.primaryBuilding
            lightList.add(StaticLight(com.example.voidbound.engine.math.Vec3(b.doorPos.x, b.doorPos.y + 1.8f, b.doorPos.z + 0.9f), 6.5f, floatArrayOf(0.92f, 0.65f, 0.28f)))
            for (rn in engine.runeNodes) {
                if (rn.charge > 0.1f) {
                    lightList.add(StaticLight(com.example.voidbound.engine.math.Vec3(rn.x, rn.y + 2.0f, rn.z), 7.2f, floatArrayOf(engine.planet.accentRgb[0] * rn.charge, engine.planet.accentRgb[1] * rn.charge, engine.planet.accentRgb[2] * rn.charge)))
                }
            }
            lightList.addAll(engine.trailLanterns)
        }
        val activeLights = lightList
            .sortedBy { hypot(it.pos.x - engine.playerX, it.pos.z - engine.playerZ) }
            .take(VoidShaders.MAX_EXTRA_LIGHTS)

        for (i in activeLights.indices) {
            val l = activeLights[i]
            extraPosArr[i * 4] = l.pos.x; extraPosArr[i * 4 + 1] = l.pos.y; extraPosArr[i * 4 + 2] = l.pos.z; extraPosArr[i * 4 + 3] = l.radius
            extraColArr[i * 3] = l.rgb[0]; extraColArr[i * 3 + 1] = l.rgb[1]; extraColArr[i * 3 + 2] = l.rgb[2]
        }
        GLES20.glUniform1i(worldShader.uniform("uExtraLightCount"), activeLights.size)
        if (activeLights.isNotEmpty()) {
            GLES20.glUniform4fv(worldShader.uniform("uExtraLightPos"), activeLights.size, extraPosArr, 0)
            GLES20.glUniform3fv(worldShader.uniform("uExtraLightColor"), activeLights.size, extraColArr, 0)
        }
    }

    private fun bindTex(texId: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(worldShader.uniform("uTexture"), 0)
    }

    private fun setTintAndDraw(mesh: Mesh, emR: Float = 0f, emG: Float = 0f, emB: Float = 0f, emStr: Float = 0f, selfLit: Float = 0f, customVp: FloatArray = vpMatrix) {
        Mat4Utils.multiply(mvpMatrix, customVp, modelMatrix)
        GLES20.glUniformMatrix4fv(worldShader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(worldShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(worldShader.uniform("uEmissiveTint"), emR, emG, emB)
        GLES20.glUniform1f(worldShader.uniform("uEmissiveStrength"), emStr)
        GLES20.glUniform1f(worldShader.uniform("uSelfLit"), selfLit)
        mesh.draw(worldShader)
    }

    private fun drawExterior() {
        bindTex(textures.terrainTex)
        GLES20.glUniform1f(worldShader.uniform("uTexScale"), 1f)
        Mat4Utils.identity(modelMatrix)
        for (chunk in chunks.values) setTintAndDraw(chunk.terrainMesh)

        bindTex(textures.stoneTex)
        for (tl in engine.trailLanterns) {
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, tl.pos.x, tl.pos.y - 0.65f, tl.pos.z)
            Mat4Utils.scale(modelMatrix, 0.28f, 0.75f, 0.28f)
            setTintAndDraw(assets.unitBox, tl.rgb[0], tl.rgb[1], tl.rgb[2], 0.55f, 0.15f)
        }

        val b = engine.primaryBuilding
        bindTex(textures.metalTex)
        for (box in b.boxes) {
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, box.centerX, box.minY, box.centerZ)
            Mat4Utils.scale(modelMatrix, box.sizeX, box.sizeY, box.sizeZ)
            setTintAndDraw(assets.unitBox, b.wallColor[0] * 0.12f, b.wallColor[1] * 0.12f, b.wallColor[2] * 0.14f, 0.08f)
        }
        bindTex(textures.runeTex)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, b.doorPos.x, b.doorPos.y, b.doorPos.z - 0.25f)
        Mat4Utils.scale(modelMatrix, 1.9f, 2.6f, 0.18f)
        setTintAndDraw(assets.unitBox, 0.85f, 0.58f, 0.22f, 0.48f, 0.30f)

        for (ch in chunks.values) {
            for (p in ch.props) {
                if (hypot(p.x - engine.playerX, p.z - engine.playerZ) > 38f) continue
                when (p.kind) {
                    "tree" -> {
                        bindTex(textures.stoneTex)
                        Mat4Utils.identity(modelMatrix)
                        Mat4Utils.translate(modelMatrix, p.x, p.y, p.z)
                        Mat4Utils.rotateY(modelMatrix, p.rotYDeg)
                        Mat4Utils.scale(modelMatrix, p.scaleX, p.scaleY, p.scaleZ)
                        setTintAndDraw(assets.treeTrunk)
                        bindTex(textures.terrainTex)
                        setTintAndDraw(assets.treeCanopy, p.r * 0.08f, p.g * 0.12f, p.b * 0.14f, 0.12f)
                    }
                    "rock" -> {
                        bindTex(textures.stoneTex)
                        Mat4Utils.identity(modelMatrix)
                        Mat4Utils.translate(modelMatrix, p.x, p.y, p.z)
                        Mat4Utils.rotateY(modelMatrix, p.rotYDeg)
                        Mat4Utils.scale(modelMatrix, p.scaleX, p.scaleY, p.scaleZ)
                        setTintAndDraw(assets.rock)
                    }
                    "crystal_prop" -> {
                        bindTex(textures.whiteTex)
                        Mat4Utils.identity(modelMatrix)
                        Mat4Utils.translate(modelMatrix, p.x, p.y, p.z)
                        Mat4Utils.rotateY(modelMatrix, p.rotYDeg)
                        Mat4Utils.scale(modelMatrix, p.scaleX, p.scaleY, p.scaleZ)
                        setTintAndDraw(assets.crystal, p.r, p.g, p.b, p.emissive, 0.35f)
                    }
                }
            }
        }

        bindTex(textures.runeTex)
        for (rn in engine.runeNodes) {
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, rn.x, rn.y, rn.z)
            GLES20.glUniform1f(worldShader.uniform("uRuneReveal"), 1.0f)
            val ac = engine.planet.accentRgb
            val baseEm = if (rn.solved) 0.95f else (0.06f + rn.charge * 0.85f)
            setTintAndDraw(assets.runePillar, ac[0], ac[1], ac[2], baseEm, baseEm * 0.45f)
        }
        GLES20.glUniform1f(worldShader.uniform("uRuneReveal"), 0f)

        val portal = engine.portal
        bindTex(textures.stoneTex)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, portal.x, portal.y, portal.z)
        Mat4Utils.rotateY(modelMatrix, portal.rotYDeg)
        setTintAndDraw(assets.portal.frame)

        bindTex(textures.whiteTex)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, portal.x, portal.y + 2.65f, portal.z)
        Mat4Utils.rotateZ(modelMatrix, engine.worldTime * 34f)
        val ac = engine.planet.accentRgb
        setTintAndDraw(assets.portal.ring, ac[0], ac[1], ac[2], 0.95f, 0.82f)
    }

    private fun drawInterior(interior: InteriorDef) {
        bindTex(textures.stoneTex)
        GLES20.glUniform1f(worldShader.uniform("uTexScale"), 4f)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, 0f, -0.2f, 0f)
        Mat4Utils.scale(modelMatrix, interior.width + 1f, 0.2f, interior.depth + 1f)
        setTintAndDraw(assets.unitBox)
        GLES20.glUniform1f(worldShader.uniform("uTexScale"), 1f)

        bindTex(textures.metalTex)
        for (box in interior.wallBoxes) {
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, box.centerX, box.minY, box.centerZ)
            Mat4Utils.scale(modelMatrix, box.sizeX, box.sizeY, box.sizeZ)
            setTintAndDraw(assets.unitBox)
        }
        bindTex(textures.runeTex)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, interior.exitDoorPos.x, 0f, interior.exitDoorPos.z + 0.22f)
        Mat4Utils.scale(modelMatrix, 1.9f, 2.5f, 0.16f)
        setTintAndDraw(assets.unitBox, 0.95f, 0.68f, 0.28f, 0.55f, 0.35f)

        for (p in interior.props) {
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, p.x, p.y, p.z)
            Mat4Utils.rotateY(modelMatrix, p.rotYDeg)
            Mat4Utils.scale(modelMatrix, p.scaleX, p.scaleY, p.scaleZ)
            if (p.kind == "crystal_prop") {
                bindTex(textures.whiteTex)
                setTintAndDraw(assets.crystal, p.r, p.g, p.b, p.emissive, 0.45f)
            } else {
                bindTex(textures.metalTex)
                setTintAndDraw(assets.unitBox)
            }
        }
    }

    /**
     * Dedicated depth-cleared First-Person Viewmodel Pass.
     * ONLY renders the player's armored RIGHT hand holding the flickering lantern
     * and the armored LEFT hand holding the equipped Arsenal weapon.
     */
    private fun drawFirstPersonViewmodel() {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        worldShader.use()

        // Local camera-space lighting so the hand & lantern glow warmly regardless of world darkness
        GLES20.glUniform3f(worldShader.uniform("uCameraPos"), 0f, 0f, 0f)
        GLES20.glUniform3f(worldShader.uniform("uLampPos"), 0.42f, -0.05f, -0.78f)
        GLES20.glUniform3f(worldShader.uniform("uLampDir"), -0.35f, 0.1f, -0.9f)
        GLES20.glUniform1f(worldShader.uniform("uLampRange"), 4.2f)
        GLES20.glUniform1f(worldShader.uniform("uLampIntensity"), 1.65f * engine.lampFlicker)
        GLES20.glUniform1f(worldShader.uniform("uLampConeMix"), 0f)
        GLES20.glUniform3f(worldShader.uniform("uAmbientColor"), 0.22f, 0.20f, 0.22f)
        GLES20.glUniform1f(worldShader.uniform("uFogDensity"), 0.0f)
        GLES20.glUniform1f(worldShader.uniform("uShadowEnabled"), 0f)
        GLES20.glUniform1i(worldShader.uniform("uOccluderCount"), 0)
        GLES20.glUniform1i(worldShader.uniform("uExtraLightCount"), 0)
        GLES20.glUniform1f(worldShader.uniform("uPulseIntensity"), 0f)
        GLES20.glUniform1f(worldShader.uniform("uHitFlash"), engine.damageFlash * 0.4f)

        val bobY = sin(engine.walkCycle * 2f) * 0.025f * engine.moveSpeedNorm + sin(engine.worldTime * 2.0f) * 0.008f
        val bobX = cos(engine.walkCycle) * 0.018f * engine.moveSpeedNorm
        val swingAngle = sin(engine.walkCycle) * 6.5f * engine.moveSpeedNorm

        // ---- RIGHT HAND + EXPEDITION LANTERN ----
        val rx = 0.46f + bobX + engine.swayX
        val ry = -0.22f + bobY + engine.swayY + engine.interactAnim * 0.16f
        val rz = -0.74f - engine.interactAnim * 0.14f

        bindTex(textures.metalTex)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, rx, ry, rz)
        Mat4Utils.rotateZ(modelMatrix, swingAngle * 0.5f)
        Mat4Utils.rotateY(modelMatrix, -8f + engine.swayX * 80f)
        setTintAndDraw(assets.explorer.fpRightArm, 0.18f, 0.12f, 0.06f, 0.14f, 0.12f, vmProjMatrix)

        // Hanging lantern dangling smoothly from the right gauntlet
        val lSwing = sin(engine.walkCycle) * 9f * engine.moveSpeedNorm + engine.swayX * 95f
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, rx, ry - 0.36f, rz - 0.02f)
        Mat4Utils.rotateZ(modelMatrix, lSwing)
        Mat4Utils.rotateX(modelMatrix, -engine.moveSpeedNorm * 8f - engine.interactAnim * 18f)
        setTintAndDraw(assets.explorer.lampBody, 0.25f, 0.18f, 0.06f, 0.15f, 0.15f, vmProjMatrix)

        // Glowing flame crystal inside lantern cage
        bindTex(textures.whiteTex)
        val glow = 0.9f + engine.lampMode.intensityMult * 0.55f
        setTintAndDraw(assets.explorer.lampCore, 1.0f * glow, 0.80f * glow, 0.36f * glow, 1.5f, 1.4f, vmProjMatrix)

        // ---- LEFT HAND + EQUIPPED ARSENAL WEAPON ----
        if (engine.screenMode == ScreenMode.PLAYING || engine.screenMode == ScreenMode.ARSENAL) {
            val w = engine.equippedWeapon
            val atk = engine.attackSwing
            val lx = -0.44f - bobX * 0.7f + engine.swayX * 0.85f + atk * 0.16f
            val ly = -0.30f + bobY * 0.8f + engine.swayY * 0.85f + atk * 0.08f
            val lz = -0.68f - atk * (if (w.style == WeaponStyle.BATON || w.style == WeaponStyle.BLADE) 0.22f else -0.08f)

            bindTex(textures.metalTex)
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, lx, ly, lz)
            Mat4Utils.rotateY(modelMatrix, 10f + engine.swayX * 65f)
            Mat4Utils.rotateX(modelMatrix, atk * (if (w.style == WeaponStyle.BATON || w.style == WeaponStyle.BLADE) -42f else 18f))
            setTintAndDraw(assets.explorer.fpLeftArm, w.accentRgb[0] * 0.12f, w.accentRgb[1] * 0.12f, w.accentRgb[2] * 0.12f, 0.10f, 0.10f, vmProjMatrix)

            // Draw weapon mesh attached to left hand
            val mesh = when (w.style) {
                WeaponStyle.BATON -> assets.explorer.fpBaton
                WeaponStyle.BLADE -> assets.explorer.fpBlade
                WeaponStyle.REPEATER -> assets.explorer.fpRepeater
                WeaponStyle.RAIL -> assets.explorer.fpRail
            }
            if (w.style == WeaponStyle.BATON || w.style == WeaponStyle.BLADE) {
                Mat4Utils.translate(modelMatrix, 0f, 0.02f, -0.02f)
                Mat4Utils.rotateX(modelMatrix, -22f - atk * 38f)
            } else {
                Mat4Utils.translate(modelMatrix, 0f, 0.04f, -0.02f)
            }
            bindTex(textures.whiteTex)
            val emBoost = 0.35f + engine.muzzleFlash * 1.4f
            setTintAndDraw(mesh, w.accentRgb[0], w.accentRgb[1], w.accentRgb[2], emBoost, 0.28f, vmProjMatrix)
        }
        GLES20.glUniform1f(worldShader.uniform("uHitFlash"), 0f)
    }

    private fun drawEnemies(roomId: String) {
        for (e in engine.enemies) {
            if (e.roomId != roomId || e.state == EnemyBehaviorState.DEAD) continue
            val yawDeg = Math.toDegrees(e.yawRad.toDouble()).toFloat()
            val floatY = when (e.kind) {
                EnemyKind.SHADOW_DEMON -> 0.25f + sin(e.bobPhase) * 0.22f
                EnemyKind.LIGHT_WISP -> 1.35f + sin(e.bobPhase * 1.4f) * 0.32f
                else -> 0f
            }
            GLES20.glUniform1f(worldShader.uniform("uHitFlash"), e.hitFlash)
            bindTex(textures.stoneTex)

            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, e.x, e.y + floatY, e.z)
            Mat4Utils.rotateY(modelMatrix, yawDeg)
            when (e.kind) {
                EnemyKind.STALKER_SCOUT -> setTintAndDraw(assets.stalkerBody)
                EnemyKind.SHADOW_DEMON -> setTintAndDraw(assets.demonBody, 0.28f, 0.03f, 0.05f, 0.25f)
                EnemyKind.ANCIENT_GUARDIAN -> setTintAndDraw(assets.guardianBody, 0.35f, 0.25f, 0.08f, 0.22f)
                EnemyKind.LIGHT_WISP -> {
                    bindTex(textures.whiteTex)
                    setTintAndDraw(assets.wispBody, 0.38f, 0.92f, 1.0f, 1.0f, 0.8f)
                }
            }

            if (e.kind != EnemyKind.LIGHT_WISP) {
                val eyeY = when (e.kind) {
                    EnemyKind.STALKER_SCOUT -> 0.72f
                    EnemyKind.SHADOW_DEMON -> 1.94f + floatY
                    else -> 2.65f
                }
                val eyeZ = if (e.kind == EnemyKind.STALKER_SCOUT) 0.72f else 0.34f
                val er = e.kind.eyeRgb
                bindTex(textures.whiteTex)
                for (side in intArrayOf(-1, 1)) {
                    Mat4Utils.identity(modelMatrix)
                    Mat4Utils.translate(modelMatrix, e.x, e.y + eyeY, e.z)
                    Mat4Utils.rotateY(modelMatrix, yawDeg)
                    Mat4Utils.translate(modelMatrix, side * 0.11f, 0f, eyeZ)
                    Mat4Utils.scale(modelMatrix, 0.08f, 0.06f, 0.06f)
                    setTintAndDraw(assets.unitBox, er[0], er[1], er[2], 1.35f, 1.0f)
                }
            }
        }
        GLES20.glUniform1f(worldShader.uniform("uHitFlash"), 0f)
    }

    private fun drawCollectibles(roomId: String) {
        bindTex(textures.whiteTex)
        for (c in engine.collectibles) {
            if (c.roomId != roomId) continue
            val bob = sin(engine.worldTime * 3.0f + c.x) * 0.14f
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, c.x, c.y + 0.18f + bob, c.z)
            Mat4Utils.rotateY(modelMatrix, engine.worldTime * 68f + c.z * 20f)
            when (c.itemType) {
                ItemType.ANCIENT_COIN -> setTintAndDraw(assets.coin, 1.0f, 0.78f, 0.22f, 0.65f, 0.45f)
                ItemType.VOID_CRYSTAL -> setTintAndDraw(assets.crystal, 0.35f, 0.88f, 1.0f, 0.85f, 0.55f)
                ItemType.ALIEN_RELIC -> {
                    Mat4Utils.scale(modelMatrix, 1.25f, 1.25f, 1.25f)
                    setTintAndDraw(assets.crystal, 0.82f, 0.45f, 1.0f, 1.15f, 0.75f)
                }
                ItemType.MED_CELL -> setTintAndDraw(assets.medCell, 0.24f, 0.92f, 0.55f, 0.55f, 0.35f)
                ItemType.LAMP_SHARD -> setTintAndDraw(assets.crystal, 1.0f, 0.68f, 0.22f, 1.05f, 0.68f)
            }
        }
    }

    private fun drawTranslucentEffects(interior: InteriorDef?) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        unlitShader.use()
        if (interior == null) {
            val p = engine.portal
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.portalTex)
            GLES20.glUniform1i(unlitShader.uniform("uTexture"), 0)
            GLES20.glUniform1f(unlitShader.uniform("uUseTex"), 1f)
            val ac = engine.planet.accentRgb
            GLES20.glUniform4f(unlitShader.uniform("uTint"), ac[0], ac[1], ac[2], 0.85f)
            Mat4Utils.identity(modelMatrix)
            Mat4Utils.translate(modelMatrix, p.x, p.y + 2.65f, p.z)
            Mat4Utils.rotateZ(modelMatrix, -engine.worldTime * 42f)
            Mat4Utils.multiply(mvpMatrix, vpMatrix, modelMatrix)
            GLES20.glUniformMatrix4fv(unlitShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
            assets.portal.disc.draw(unlitShader)
        }

        // Subtle forward volumetric lantern cone in world space
        GLES20.glUniform1f(unlitShader.uniform("uUseTex"), 0f)
        val alphaCone = if (engine.lampMode == LampMode.FLARE) 0.11f else 0.055f
        GLES20.glUniform4f(unlitShader.uniform("uTint"), 1.0f, 0.78f, 0.38f, alphaCone)
        Mat4Utils.identity(modelMatrix)
        Mat4Utils.translate(modelMatrix, engine.lampPos.x, engine.lampPos.y - 0.1f, engine.lampPos.z)
        Mat4Utils.rotateY(modelMatrix, Math.toDegrees(engine.camYawRad.toDouble()).toFloat() + 180f)
        Mat4Utils.rotateX(modelMatrix, Math.toDegrees(-engine.camPitchRad.toDouble()).toFloat())
        Mat4Utils.multiply(mvpMatrix, vpMatrix, modelMatrix)
        GLES20.glUniformMatrix4fv(unlitShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        assets.lampHaloCone.draw(unlitShader)

        drawParticles()

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawParticles() {
        val count = engine.particles.size.coerceAtMost(300)
        if (count == 0) return
        var idx = 0
        for (i in 0 until count) {
            val p = engine.particles[i]
            val lifeFade = sin((p.life / p.maxLife).coerceIn(0f, 1f) * Math.PI.toFloat())
            particleArray[idx++] = p.x
            particleArray[idx++] = p.y
            particleArray[idx++] = p.z
            particleArray[idx++] = p.size
            particleArray[idx++] = p.r
            particleArray[idx++] = p.g
            particleArray[idx++] = p.b
            particleArray[idx++] = p.alpha * lifeFade
        }
        particleBuffer.clear()
        particleBuffer.put(particleArray, 0, count * 8)
        particleBuffer.position(0)

        particleShader.use()
        GLES20.glUniformMatrix4fv(particleShader.uniform("uMVPMatrix"), 1, false, vpMatrix, 0)
        GLES20.glUniform1f(particleShader.uniform("uPointScale"), viewportHeight * 0.72f)

        val posLoc = particleShader.attrib("aPosition")
        val sizeLoc = particleShader.attrib("aSize")
        val colLoc = particleShader.attrib("aColor")

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        particleBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 32, particleBuffer)
        particleBuffer.position(3)
        GLES20.glEnableVertexAttribArray(sizeLoc)
        GLES20.glVertexAttribPointer(sizeLoc, 1, GLES20.GL_FLOAT, false, 32, particleBuffer)
        particleBuffer.position(4)
        GLES20.glEnableVertexAttribArray(colLoc)
        GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, 32, particleBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(sizeLoc)
        GLES20.glDisableVertexAttribArray(colLoc)
    }

    fun dispose() {
        clearChunks()
        if (::assets.isInitialized) assets.dispose()
        if (::textures.isInitialized) textures.dispose()
        if (::worldShader.isInitialized) worldShader.dispose()
        if (::unlitShader.isInitialized) unlitShader.dispose()
        if (::particleShader.isInitialized) particleShader.dispose()
    }
}
