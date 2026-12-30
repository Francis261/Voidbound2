package com.example.voidbound.engine.graphics

import kotlin.math.cos
import kotlin.math.sin

/** Builds reusable 3D meshes including first-person armored hands, lantern, and Arsenal weapons. */
object VoidAssetLibrary {

    class ExplorerRig(
        val fpRightArm: Mesh,
        val fpLeftArm: Mesh,
        val fpBaton: Mesh,
        val fpBlade: Mesh,
        val fpRepeater: Mesh,
        val fpRail: Mesh,
        val lampBody: Mesh,
        val lampCore: Mesh,
    ) {
        fun dispose() {
            fpRightArm.dispose(); fpLeftArm.dispose()
            fpBaton.dispose(); fpBlade.dispose(); fpRepeater.dispose(); fpRail.dispose()
            lampBody.dispose(); lampCore.dispose()
        }
    }

    class PortalAssets(
        val frame: Mesh,
        val ring: Mesh,
        val disc: Mesh,
    ) {
        fun dispose() {
            frame.dispose(); ring.dispose(); disc.dispose()
        }
    }

    class SharedMeshes(
        val explorer: ExplorerRig,
        val portal: PortalAssets,
        val unitBox: Mesh,
        val crystal: Mesh,
        val coin: Mesh,
        val medCell: Mesh,
        val treeTrunk: Mesh,
        val treeCanopy: Mesh,
        val rock: Mesh,
        val runePillar: Mesh,
        val stalkerBody: Mesh,
        val demonBody: Mesh,
        val guardianBody: Mesh,
        val wispBody: Mesh,
        val lampHaloCone: Mesh,
        val shadowQuad: Mesh,
    ) {
        fun dispose() {
            explorer.dispose(); portal.dispose()
            unitBox.dispose(); crystal.dispose(); coin.dispose(); medCell.dispose()
            treeTrunk.dispose(); treeCanopy.dispose(); rock.dispose(); runePillar.dispose()
            stalkerBody.dispose(); demonBody.dispose(); guardianBody.dispose(); wispBody.dispose()
            lampHaloCone.dispose(); shadowQuad.dispose()
        }
    }

    fun buildAll(): SharedMeshes = SharedMeshes(
        explorer = buildFirstPersonRig(),
        portal = buildPortalAssets(),
        unitBox = MeshDataBuilder().apply { addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.5f) }.build(),
        crystal = buildCrystal(),
        coin = buildCoin(),
        medCell = buildMedCell(),
        treeTrunk = buildTreeTrunk(),
        treeCanopy = buildTreeCanopy(),
        rock = buildRock(),
        runePillar = buildRunePillar(),
        stalkerBody = buildStalker(),
        demonBody = buildDemon(),
        guardianBody = buildGuardian(),
        wispBody = buildWisp(),
        lampHaloCone = buildLampHaloCone(),
        shadowQuad = buildDiscQuad(1.0f),
    )

    private fun buildFirstPersonRig(): ExplorerRig {
        // Right armored exo-suit forearm + gauntlet gripping the lantern handle
        val fpRightArm = MeshDataBuilder().apply {
            // Forearm sleeve stretching backward toward camera-right
            addBox(0.06f, -0.10f, 0.30f, 0.14f, 0.13f, 0.44f, 0.28f, 0.34f, 0.42f, 1.5f)
            // Armored wrist cuff with brass trim
            addBox(0.03f, -0.05f, 0.10f, 0.155f, 0.145f, 0.08f, 0.62f, 0.50f, 0.30f, 1f)
            // Gauntlet palm
            addBox(0.0f, -0.02f, 0.01f, 0.115f, 0.10f, 0.13f, 0.46f, 0.52f, 0.58f, 1f)
            // Curled fingers gripping iron lantern bail
            addBox(0.0f, 0.045f, -0.015f, 0.11f, 0.045f, 0.07f, 0.34f, 0.40f, 0.48f, 1f)
            // Thumb brace
            addBox(-0.06f, 0.015f, 0.015f, 0.038f, 0.055f, 0.06f, 0.50f, 0.55f, 0.62f, 1f)
        }.build()

        // Left armored forearm + gauntlet for Arsenal weapon off-hand
        val fpLeftArm = MeshDataBuilder().apply {
            addBox(-0.06f, -0.10f, 0.28f, 0.135f, 0.125f, 0.42f, 0.26f, 0.31f, 0.38f, 1.5f)
            addBox(-0.03f, -0.05f, 0.10f, 0.15f, 0.14f, 0.08f, 0.26f, 0.68f, 0.66f, 1f)
            addBox(0.0f, -0.01f, 0.01f, 0.11f, 0.10f, 0.12f, 0.44f, 0.50f, 0.56f, 1f)
            addBox(0.0f, 0.04f, -0.02f, 0.105f, 0.042f, 0.065f, 0.32f, 0.38f, 0.46f, 1f)
        }.build()

        // Weapon 1: Arc Baton
        val fpBaton = MeshDataBuilder().apply {
            addCylinder(0f, 0.0f, 0f, 0.028f, 0.028f, 0.52f, 8, 0.35f, 0.38f, 0.44f)
            addBox(0f, 0.09f, 0f, 0.09f, 0.03f, 0.09f, 0.58f, 0.62f, 0.68f)
            addCylinder(0f, 0.36f, 0f, 0.038f, 0.022f, 0.22f, 8, 0.30f, 0.88f, 1.0f)
        }.build()

        // Weapon 2: Eclipse Blade
        val fpBlade = MeshDataBuilder().apply {
            addCylinder(0f, -0.04f, 0f, 0.03f, 0.03f, 0.16f, 8, 0.26f, 0.24f, 0.26f)
            addBox(0f, 0.12f, 0f, 0.14f, 0.03f, 0.06f, 0.72f, 0.56f, 0.30f)
            addBox(0f, 0.42f, 0f, 0.024f, 0.58f, 0.085f, 0.92f, 0.46f, 0.26f)
            addOctahedron(0f, 0.74f, 0f, 0.022f, 0.12f, 0.042f, 1.0f, 0.72f, 0.34f)
        }.build()

        // Weapon 3: Solar Pistol / Repeater
        val fpRepeater = MeshDataBuilder().apply {
            addBox(0f, -0.02f, 0.03f, 0.065f, 0.14f, 0.085f, 0.26f, 0.28f, 0.34f)
            addBox(0f, 0.07f, -0.10f, 0.085f, 0.10f, 0.34f, 0.46f, 0.50f, 0.56f)
            addBox(0f, 0.07f, -0.30f, 0.055f, 0.055f, 0.16f, 0.95f, 0.74f, 0.28f)
            addBox(0f, 0.135f, -0.06f, 0.045f, 0.035f, 0.14f, 0.22f, 0.85f, 0.82f)
        }.build()

        // Weapon 4: Void Lance Rail
        val fpRail = MeshDataBuilder().apply {
            addBox(0f, 0.02f, 0.02f, 0.095f, 0.13f, 0.28f, 0.28f, 0.26f, 0.36f)
            addBox(-0.045f, 0.05f, -0.28f, 0.032f, 0.055f, 0.48f, 0.55f, 0.48f, 0.68f)
            addBox(0.045f, 0.05f, -0.28f, 0.032f, 0.055f, 0.48f, 0.55f, 0.48f, 0.68f)
            addCylinder(0f, 0.05f, -0.12f, 0.026f, 0.018f, 0.05f, 8, 0.76f, 0.46f, 1.0f)
            addBox(0f, 0.05f, -0.26f, 0.028f, 0.028f, 0.40f, 0.78f, 0.48f, 1.0f)
        }.build()

        val lampBody = MeshDataBuilder().apply {
            // Wire handle bail extending up into the right hand
            addBox(-0.095f, 0.34f, 0f, 0.02f, 0.16f, 0.02f, 0.42f, 0.36f, 0.28f)
            addBox(0.095f, 0.34f, 0f, 0.02f, 0.16f, 0.02f, 0.42f, 0.36f, 0.28f)
            addBox(0f, 0.415f, 0f, 0.21f, 0.022f, 0.022f, 0.52f, 0.44f, 0.32f)
            // Lantern base & domed cap
            addCylinder(0f, -0.02f, 0f, 0.115f, 0.135f, 0.07f, 8, 0.24f, 0.21f, 0.18f, capBottom = true)
            addCylinder(0f, 0.24f, 0f, 0.145f, 0.065f, 0.10f, 8, 0.30f, 0.24f, 0.18f)
            // Four brass corner cage struts
            addBox(-0.09f, 0.145f, -0.09f, 0.024f, 0.22f, 0.024f, 0.50f, 0.38f, 0.22f)
            addBox(0.09f, 0.145f, -0.09f, 0.024f, 0.22f, 0.024f, 0.50f, 0.38f, 0.22f)
            addBox(-0.09f, 0.145f, 0.09f, 0.024f, 0.22f, 0.024f, 0.50f, 0.38f, 0.22f)
            addBox(0.09f, 0.145f, 0.09f, 0.024f, 0.22f, 0.024f, 0.50f, 0.38f, 0.22f)
        }.build()

        val lampCore = MeshDataBuilder().apply {
            addOctahedron(0f, 0.145f, 0f, 0.088f, 0.11f, 0.088f, 1.0f, 0.86f, 0.44f)
        }.build()

        return ExplorerRig(fpRightArm, fpLeftArm, fpBaton, fpBlade, fpRepeater, fpRail, lampBody, lampCore)
    }

    private fun buildPortalAssets(): PortalAssets {
        val frame = MeshDataBuilder().apply {
            addBox(0f, 0.16f, 0f, 6.2f, 0.32f, 2.8f, 0.26f, 0.28f, 0.34f, 0.35f)
            addBox(0f, 0.38f, 0f, 5.2f, 0.18f, 2.0f, 0.32f, 0.35f, 0.42f, 0.4f)
            addBox(-2.15f, 2.65f, 0f, 0.95f, 4.5f, 1.15f, 0.34f, 0.37f, 0.44f, 0.35f)
            addBox(2.15f, 2.65f, 0f, 0.95f, 4.5f, 1.15f, 0.34f, 0.37f, 0.44f, 0.35f)
            addBox(-2.15f, 5.05f, 0f, 1.25f, 0.42f, 1.40f, 0.42f, 0.46f, 0.54f, 0.4f)
            addBox(2.15f, 5.05f, 0f, 1.25f, 0.42f, 1.40f, 0.42f, 0.46f, 0.54f, 0.4f)
            addBox(0f, 5.15f, 0f, 5.6f, 0.68f, 1.05f, 0.36f, 0.39f, 0.46f, 0.35f)
            addOctahedron(0f, 5.9f, 0f, 0.48f, 0.62f, 0.42f, 0.45f, 0.52f, 0.60f)
        }.build()

        val ring = MeshDataBuilder().apply {
            val segs = 24
            val radius = 1.72f
            val thick = 0.14f
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * (Math.PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / segs) * (Math.PI * 2.0).toFloat()
                val cx0 = cos(a0) * radius; val cy0 = sin(a0) * radius
                val cx1 = cos(a1) * radius; val cy1 = sin(a1) * radius
                val v0 = addVertex(cx0, cy0, thick, cos(a0), sin(a0), 0.3f, 0f, 0f, 0.3f, 0.92f, 0.88f)
                val v1 = addVertex(cx1, cy1, thick, cos(a1), sin(a1), 0.3f, 1f, 0f, 0.3f, 0.92f, 0.88f)
                val v2 = addVertex(cx1 * 0.88f, cy1 * 0.88f, 0f, -cos(a1), -sin(a1), 0.5f, 1f, 1f, 0.6f, 1f, 0.96f)
                val v3 = addVertex(cx0 * 0.88f, cy0 * 0.88f, 0f, -cos(a0), -sin(a0), 0.5f, 0f, 1f, 0.6f, 1f, 0.96f)
                addQuad(v0, v1, v2, v3)
                addQuad(v3, v2, v1, v0)
            }
        }.build()

        val disc = MeshDataBuilder().apply {
            val r = 1.75f
            val v0 = addVertex(-r, -r, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
            val v1 = addVertex(r, -r, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f)
            val v2 = addVertex(r, r, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
            val v3 = addVertex(-r, r, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 1f, 1f)
            addQuad(v0, v1, v2, v3)
            addQuad(v3, v2, v1, v0)
        }.build()

        return PortalAssets(frame, ring, disc)
    }

    private fun buildCrystal(): Mesh = MeshDataBuilder().apply {
        addOctahedron(0f, 0.58f, 0f, 0.24f, 0.55f, 0.22f, 0.48f, 0.92f, 1.0f)
        addOctahedron(0.18f, 0.34f, 0.08f, 0.12f, 0.30f, 0.12f, 0.72f, 0.58f, 1.0f)
        addOctahedron(-0.16f, 0.28f, -0.06f, 0.11f, 0.26f, 0.11f, 0.35f, 0.85f, 0.95f)
    }.build()

    private fun buildCoin(): Mesh = MeshDataBuilder().apply {
        addCylinder(0f, 0.35f, 0f, 0.32f, 0.32f, 0.09f, 12, 1.0f, 0.82f, 0.32f, capTop = true, capBottom = true)
        addOctahedron(0f, 0.48f, 0f, 0.16f, 0.24f, 0.16f, 1.0f, 0.92f, 0.55f)
    }.build()

    private fun buildMedCell(): Mesh = MeshDataBuilder().apply {
        addBox(0f, 0.35f, 0f, 0.42f, 0.28f, 0.32f, 0.86f, 0.92f, 0.90f, 1f)
        addBox(0f, 0.50f, 0f, 0.18f, 0.08f, 0.06f, 0.25f, 0.95f, 0.62f, 1f)
        addBox(0f, 0.50f, 0f, 0.06f, 0.08f, 0.18f, 0.25f, 0.95f, 0.62f, 1f)
    }.build()

    private fun buildTreeTrunk(): Mesh = MeshDataBuilder().apply {
        addCylinder(0f, 0f, 0f, 0.44f, 0.22f, 3.6f, 7, 0.30f, 0.25f, 0.28f, capTop = false, twistRad = 0.65f)
        addBox(0.32f, 0.22f, 0.1f, 0.38f, 0.44f, 0.22f, 0.24f, 0.20f, 0.22f)
        addBox(-0.28f, 0.18f, -0.2f, 0.36f, 0.36f, 0.20f, 0.24f, 0.20f, 0.22f)
    }.build()

    private fun buildTreeCanopy(): Mesh = MeshDataBuilder().apply {
        addCylinder(0f, 2.3f, 0f, 1.95f, 0.32f, 1.9f, 7, 0.20f, 0.34f, 0.38f, capTop = true, twistRad = 0.3f)
        addCylinder(0f, 3.4f, 0f, 1.45f, 0.20f, 1.8f, 7, 0.22f, 0.38f, 0.42f, capTop = true, twistRad = -0.25f)
        addCylinder(0f, 4.4f, 0f, 0.95f, 0.06f, 1.4f, 6, 0.26f, 0.45f, 0.48f, capTop = true)
    }.build()

    private fun buildRock(): Mesh = MeshDataBuilder().apply {
        addOctahedron(0f, 0.52f, 0f, 1.05f, 0.85f, 0.92f, 0.42f, 0.44f, 0.48f)
        addOctahedron(0.62f, 0.30f, 0.32f, 0.56f, 0.50f, 0.52f, 0.36f, 0.38f, 0.42f)
        addOctahedron(-0.55f, 0.24f, -0.28f, 0.48f, 0.42f, 0.56f, 0.38f, 0.40f, 0.44f)
    }.build()

    private fun buildRunePillar(): Mesh = MeshDataBuilder().apply {
        addBox(0f, 0.16f, 0f, 1.15f, 0.32f, 1.15f, 0.30f, 0.33f, 0.38f, 0.5f)
        addBox(0f, 1.45f, 0f, 0.68f, 2.35f, 0.68f, 0.38f, 0.42f, 0.48f, 0.5f)
        addOctahedron(0f, 2.95f, 0f, 0.30f, 0.46f, 0.30f, 0.46f, 0.52f, 0.60f)
    }.build()

    private fun buildStalker(): Mesh = MeshDataBuilder().apply {
        addBox(0f, 0.56f, 0f, 0.54f, 0.30f, 0.95f, 0.28f, 0.34f, 0.38f, 1f)
        addOctahedron(0f, 0.66f, 0.55f, 0.24f, 0.18f, 0.30f, 0.38f, 0.42f, 0.46f)
        addOctahedron(0f, 0.85f, -0.15f, 0.08f, 0.24f, 0.14f, 0.16f, 0.65f, 0.58f)
        addOctahedron(0f, 0.82f, 0.15f, 0.07f, 0.20f, 0.12f, 0.16f, 0.65f, 0.58f)
        addBox(-0.38f, 0.30f, 0.30f, 0.12f, 0.55f, 0.12f, 0.20f, 0.25f, 0.28f)
        addBox(0.38f, 0.30f, 0.30f, 0.12f, 0.55f, 0.12f, 0.20f, 0.25f, 0.28f)
        addBox(-0.38f, 0.30f, -0.32f, 0.12f, 0.55f, 0.12f, 0.20f, 0.25f, 0.28f)
        addBox(0.38f, 0.30f, -0.32f, 0.12f, 0.55f, 0.12f, 0.20f, 0.25f, 0.28f)
    }.build()

    private fun buildDemon(): Mesh = MeshDataBuilder().apply {
        addCylinder(0f, 0.35f, 0f, 0.62f, 0.28f, 1.45f, 7, 0.14f, 0.10f, 0.16f, capTop = true, twistRad = 0.5f)
        addSphere(0f, 1.92f, 0.06f, 0.30f, 6, 8, 0.16f, 0.12f, 0.18f)
        addCylinder(-0.22f, 2.08f, 0.04f, 0.09f, 0.015f, 0.58f, 6, 0.45f, 0.18f, 0.20f, twistRad = -0.3f)
        addCylinder(0.22f, 2.08f, 0.04f, 0.09f, 0.015f, 0.58f, 6, 0.45f, 0.18f, 0.20f, twistRad = 0.3f)
        addBox(-0.62f, 1.48f, -0.05f, 0.55f, 0.85f, 0.12f, 0.20f, 0.12f, 0.22f)
        addBox(0.62f, 1.48f, -0.05f, 0.55f, 0.85f, 0.12f, 0.20f, 0.12f, 0.22f)
    }.build()

    private fun buildGuardian(): Mesh = MeshDataBuilder().apply {
        addBox(0f, 0.65f, 0f, 0.92f, 1.25f, 0.68f, 0.36f, 0.38f, 0.42f, 0.5f)
        addBox(0f, 1.75f, 0f, 1.28f, 1.05f, 0.82f, 0.44f, 0.45f, 0.50f, 0.5f)
        addOctahedron(0f, 2.65f, 0f, 0.36f, 0.48f, 0.36f, 0.58f, 0.52f, 0.42f)
        addBox(-0.88f, 1.35f, 0.12f, 0.34f, 1.45f, 0.34f, 0.32f, 0.34f, 0.38f)
        addBox(0.88f, 1.35f, 0.12f, 0.34f, 1.45f, 0.34f, 0.32f, 0.34f, 0.38f)
    }.build()

    private fun buildWisp(): Mesh = MeshDataBuilder().apply {
        addOctahedron(0f, 0f, 0f, 0.22f, 0.28f, 0.22f, 0.55f, 0.95f, 1.0f)
        addBox(-0.34f, 0f, 0f, 0.38f, 0.06f, 0.24f, 0.38f, 0.82f, 0.95f)
        addBox(0.34f, 0f, 0f, 0.38f, 0.06f, 0.24f, 0.38f, 0.82f, 0.95f)
    }.build()

    private fun buildLampHaloCone(): Mesh = MeshDataBuilder().apply {
        val segs = 14
        val len = 7.2f
        val rad = 2.8f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (Math.PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (Math.PI * 2.0).toFloat()
            val vTip = addVertex(0f, 0f, 0f, 0f, 0f, 1f, 0.5f, 1f, 1f, 0.85f, 0.48f)
            val v1 = addVertex(cos(a0) * rad, sin(a0) * rad, len, 0f, 0f, 1f, 0f, 0f, 1f, 0.7f, 0.25f)
            val v2 = addVertex(cos(a1) * rad, sin(a1) * rad, len, 0f, 0f, 1f, 1f, 0f, 1f, 0.7f, 0.25f)
            addTri(vTip, v1, v2)
        }
    }.build()

    private fun buildDiscQuad(r: Float): Mesh = MeshDataBuilder().apply {
        val v0 = addVertex(-r, 0f, -r, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
        val v1 = addVertex(r, 0f, -r, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f)
        val v2 = addVertex(r, 0f, r, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
        val v3 = addVertex(-r, 0f, r, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f)
        addQuad(v0, v1, v2, v3)
    }.build()
}
