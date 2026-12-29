package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class CroakRushRenderer(
    private val engine: GameEngine
) : GLSurfaceView.Renderer {

    private lateinit var skyShader: SkyShader
    private lateinit var streetShader: StreetShader
    private lateinit var buildingShader: BuildingShader
    private lateinit var litShader: LitShader
    private lateinit var emissiveShader: EmissiveShader

    private lateinit var boxMesh: Mesh
    private lateinit var sphereMesh: Mesh
    private lateinit var cylMesh: Mesh
    private lateinit var coneMesh: Mesh
    private lateinit var ringMesh: Mesh
    private lateinit var discMesh: Mesh
    private lateinit var beaconTubeMesh: Mesh
    private lateinit var screenQuadMesh: Mesh
    private lateinit var frogRenderer: FrogRenderer

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspectRatio: Float = 16f / 9f
    private var lastFrameNanos: Long = 0L

    // Pre-allocated 3D raindrop streak offsets (zero GC per frame)
    private val rainCount = 128
    private val rainX = FloatArray(rainCount)
    private val rainY = FloatArray(rainCount)
    private val rainZ = FloatArray(rainCount)
    private val rainSpeed = FloatArray(rainCount)
    private val rainLen = FloatArray(rainCount)

    // Pre-allocated rooftop rain splash ripple offsets
    private val splashCount = 18
    private val splashX = FloatArray(splashCount)
    private val splashZ = FloatArray(splashCount)
    private val splashPhase = FloatArray(splashCount)

    // Realistic street traffic car paint colors
    private val carColors = arrayOf(
        floatArrayOf(0.95f, 0.72f, 0.12f), // Taxi yellow
        floatArrayOf(0.68f, 0.72f, 0.78f), // Metallic silver
        floatArrayOf(0.18f, 0.22f, 0.28f), // Midnight slate
        floatArrayOf(0.76f, 0.14f, 0.18f), // Crimson sedan
        floatArrayOf(0.16f, 0.36f, 0.74f)  // Electric blue
    )

    init {
        var seed = 1337L
        fun nextF(): Float {
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            return seed.toFloat() / 0x7fffffffL
        }
        for (i in 0 until rainCount) {
            rainX[i] = (nextF() - 0.5f) * 44f
            rainY[i] = nextF() * 34f
            rainZ[i] = (nextF() - 0.5f) * 44f
            rainSpeed[i] = 28f + nextF() * 14f
            rainLen[i] = 1.6f + nextF() * 1.4f
        }
        for (i in 0 until splashCount) {
            splashX[i] = (nextF() - 0.5f) * 14f
            splashZ[i] = (nextF() - 0.5f) * 14f
            splashPhase[i] = nextF()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.06f, 0.14f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        skyShader = SkyShader()
        streetShader = StreetShader()
        buildingShader = BuildingShader()
        litShader = LitShader()
        emissiveShader = EmissiveShader()

        // Higher-tessellation PS3-tier silhouettes for hero & world objects
        boxMesh = MeshFactory.createBox()
        sphereMesh = MeshFactory.createSphere(stacks = 18, slices = 24)
        cylMesh = MeshFactory.createCylinder(segments = 20)
        coneMesh = MeshFactory.createCylinder(segments = 20, topRadius = 0.06f, bottomRadius = 1.0f)
        ringMesh = MeshFactory.createRing(majorSegs = 28, minorSegs = 12, tube = 0.13f)
        discMesh = MeshFactory.createDisc(segments = 24)
        beaconTubeMesh = MeshFactory.createBeaconTube(segments = 18)
        screenQuadMesh = MeshFactory.createScreenQuad()
        frogRenderer = FrogRenderer(sphereMesh, boxMesh, cylMesh, discMesh)

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = if (height > 0) width.toFloat() / height.toFloat() else 16f / 9f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        engine.step(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Volumetric Twilight Cloud Sky Dome with Moon & Storms
        drawSky()

        // Setup 3D Perspective Camera (dynamic FOV punch on grapple/fly catch!)
        val fov = (58f + engine.fovKick).coerceIn(54f, 76f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspectRatio, 0.4f, 300f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camPos.x, engine.camPos.y, engine.camPos.z,
            engine.camTarget.x, engine.camTarget.y, engine.camTarget.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 2. Detailed Wet Asphalt City Street Canyon (lane lines, crosswalks, lamp pools, reflections)
        drawStreets()

        // 3. Detailed Skyscrapers with Wet Rooftop Puddles, Ripples, Parallax Windows & Parapets
        drawBuildings()

        // 4. Sculpted Multi-Part Rooftop Props (AC fans, Penthouses, Braced Water Towers, Helipads, Skylights, Billboards)
        drawRooftopProps()

        // 5. Realistic 3D Moving Street Cars with Wet-Road Headlight Cones & Taillight Bars
        drawStreetTraffic()

        // 6. Low-Lying Volumetric Twilight Canyon Mist Sheets between Towers
        drawCanyonMist()

        // 7. Glowing Grapple Anchor Pylons & Lock Reticle
        drawGrappleAnchors()

        // 8. Articulated Wet-Shaded Bipedal Frog Hero
        frogRenderer.drawFrog(engine, vpMatrix, litShader, emissiveShader)
        if (engine.shieldTimeLeft > 0f && engine.shieldCharges > 0 && !engine.ragdoll.active) {
            drawBirdShield()
        }

        // 9. Single Oversized Glowing Target Fly + Sky Beacon Beam + Floor Glow
        drawTargetFly()

        // 10. Stretchy Pink Tongue Grapple Whip
        if (engine.isTongueActive) {
            drawTongue()
        }

        // 11. Feathered Diving Predator Birds & Rooftop Landing Ring
        drawPredatorBirds()

        // 11b. Rooftop Smasher Enemies (Bat / Tennis Racket) & Hollywood Paparazzi
        drawRooftopSmashers()
        if (engine.worldTheme == WorldTheme.HOLLYWOOD) {
            drawPaparazzi()
        }

        // 12. Distant Jagged Storm Lightning Bolt + Active Strike Telegraph/Bolt
        if (engine.lightningFlash > 0.25f) {
            drawLightningBolt()
        }
        if (engine.lightningStrike.active) {
            drawActiveLightningStrike()
        }

        // 13. Floating City Motes & Celebratory Burst Particles
        drawMotesAndParticles()

        // 14. Dynamic 3D Rain Streaks, Splashes & Drifting Snowflakes
        if (engine.rainIntensity > 0.02f) {
            drawRain()
            drawRainSplashes()
        }
        if (engine.snowIntensity > 0.02f) {
            drawSnow()
        }
    }

    private fun drawSky() {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyShader.program)
        GLES20.glUniform1f(skyShader.uTime, engine.elapsedTime)
        GLES20.glUniform1f(skyShader.uCamYaw, engine.camYawDeg)
        GLES20.glUniform1f(skyShader.uCamPitch, engine.camPitchDeg)
        GLES20.glUniform1f(skyShader.uOvercast, engine.overcast)
        GLES20.glUniform1f(skyShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(skyShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())
        screenQuadMesh.draw(skyShader.aPos, -1, skyShader.aUv)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun drawStreets() {
        val floorSize = 380f * engine.citySpread
        GLES20.glUseProgram(streetShader.program)
        GLES20.glUniform3f(streetShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(streetShader.uCitySpread, engine.citySpread)
        GLES20.glUniform1f(streetShader.uCellSpacing, engine.world.cellSpacing)
        GLES20.glUniform1f(streetShader.uWetness, engine.rainIntensity)
        GLES20.glUniform1f(streetShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(streetShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(streetShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(streetShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())
        GLES20.glUniform1f(streetShader.uSnow, engine.snowIntensity)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.5f, 0f)
        Matrix.scaleM(modelMatrix, 0, floorSize, 1.0f, floorSize)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(streetShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(streetShader.uMvp, 1, false, mvpMatrix, 0)
        boxMesh.draw(streetShader.aPos)
    }

    private fun drawBuildings() {
        GLES20.glUseProgram(buildingShader.program)
        GLES20.glUniform3f(buildingShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(buildingShader.uTime, engine.elapsedTime)
        GLES20.glUniform1f(buildingShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(buildingShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(buildingShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(buildingShader.uWetness, engine.rainIntensity)
        GLES20.glUniform1f(buildingShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())
        GLES20.glUniform1f(buildingShader.uSnow, engine.snowIntensity)

        val buildings = engine.world.buildings
        val theme = engine.worldTheme
        val isMoon = theme == WorldTheme.MOON
        val isValhalla = theme == WorldTheme.VALHALLA
        val t = engine.elapsedTime

        fun drawBuildingBlock(mesh: Mesh, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, b: Building) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy, cz)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(buildingShader.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(buildingShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(buildingShader.uBaseColor, b.colorR, b.colorG, b.colorB)
            GLES20.glUniform3f(buildingShader.uRoofColor, b.roofColorR, b.roofColorG, b.roofColorB)
            GLES20.glUniform1f(buildingShader.uSeed, b.windowSeed)
            GLES20.glUniform1f(buildingShader.uWindowScale, if (b.isPlayable) 1.0f else 0.78f)
            GLES20.glUniform1f(buildingShader.uHeight, b.height)
            mesh.draw(buildingShader.aPos, buildingShader.aNormal)
        }

        for (i in 0 until buildings.size) {
            val b = buildings[i]
            if (isMoon) {
                if (!b.isPlayable) {
                    // Distant pedestal lunar bio-domes & radar towers (no tall urban skyscrapers!)
                    val pedH = b.height * 0.62f
                    drawBuildingBlock(cylMesh, b.centerX, pedH * 0.5f, b.centerZ, b.halfW * 0.42f, pedH, b.halfD * 0.42f, b)
                    val rimH = b.height * 0.38f
                    drawBuildingBlock(cylMesh, b.centerX, pedH + rimH * 0.5f, b.centerZ, b.halfW * 1.15f, rimH, b.halfD * 1.15f, b)
                } else {
                    when (b.styleVariant) {
                        1, 4 -> {
                            // Pedestal Mushroom Geodesic Bio-Dome Station: central white column + wide upper saucer deck!
                            val pedH = b.height * 0.54f
                            val deckH = b.height - pedH
                            drawBuildingBlock(cylMesh, b.centerX, pedH * 0.5f, b.centerZ, b.halfW * 0.44f, pedH, b.halfD * 0.44f, b)
                            drawBuildingBlock(cylMesh, b.centerX, pedH + deckH * 0.5f, b.centerZ, b.halfW * 1.08f, deckH, b.halfD * 1.08f, b)
                        }
                        0, 3 -> {
                            // Cantilevered Mid-Century Retro Moon Outpost: recessed lower base + overhanging upper panoramic pod!
                            val lowerH = b.height * 0.45f
                            val upperH = b.height - lowerH
                            drawBuildingBlock(boxMesh, b.centerX, lowerH * 0.5f, b.centerZ, b.halfW * 1.56f, lowerH, b.halfD * 1.56f, b)
                            drawBuildingBlock(boxMesh, b.centerX, lowerH + upperH * 0.5f, b.centerZ, b.halfW * 2.0f, upperH, b.halfD * 2.0f, b)
                        }
                        else -> {
                            // Sleek low-slung curved observatory lab corridor
                            drawBuildingBlock(boxMesh, b.centerX, b.height * 0.5f, b.centerZ, b.halfW * 2f, b.height, b.halfD * 2f, b)
                        }
                    }
                }
            } else {
                drawBuildingBlock(boxMesh, b.centerX, b.height * 0.5f, b.centerZ, b.halfW * 2f, b.height, b.halfD * 2f, b)
            }
        }

        // Architectural sculpted details (Skyscraper parapets, Icelandic Viking stave-halls, Lunar retro/bio-dome structures)
        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, if (isMoon) 0.42f else 0.24f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.22f)
        GLES20.glUniform3f(litShader.uRimColor, 0.52f, 0.64f, 0.90f)
        bindLitWeather()

        if (!isValhalla && !isMoon) {
            // Urban skyscraper concrete parapet coping walls (Neo Tokyo & Hollywood)
            for (i in 0 until engine.world.playableBuildings.size) {
                val b = engine.world.playableBuildings[i]
                val pH = 0.52f
                val pT = 0.42f
                val pY = b.height + pH * 0.5f - 0.04f
                val cr = (b.roofColorR * 1.12f).coerceAtMost(1f)
                val cg = (b.roofColorG * 1.12f).coerceAtMost(1f)
                val cb = (b.roofColorB * 1.12f).coerceAtMost(1f)
                drawLitMesh(boxMesh, b.centerX, pY, b.minZ + pT * 0.5f, b.halfW * 2f, pH, pT, cr, cg, cb)
                drawLitMesh(boxMesh, b.centerX, pY, b.maxZ - pT * 0.5f, b.halfW * 2f, pH, pT, cr, cg, cb)
                drawLitMesh(boxMesh, b.minX + pT * 0.5f, pY, b.centerZ, pT, pH, b.halfD * 2f - pT * 2f, cr, cg, cb)
                drawLitMesh(boxMesh, b.maxX - pT * 0.5f, pY, b.centerZ, pT, pH, b.halfD * 2f - pT * 2f, cr, cg, cb)
            }
        } else if (isValhalla) {
            // VALHALLA: 5 Icelandic Viking stave-hall variations inspired by reference photo!
            val redR = 0.78f; val redG = 0.20f; val redB = 0.14f      // Vivid red-orange carved gable fascia
            val darkR = 0.13f; val darkG = 0.14f; val darkB = 0.17f   // Charcoal corrugated roof & stave timber
            val woodR = 0.46f; val woodG = 0.24f; val woodB = 0.12f   // Carved dragon prow wood
            val stoneR = 0.38f; val stoneG = 0.40f; val stoneB = 0.42f
            val turfR = 0.30f; val turfG = 0.46f; val turfB = 0.18f

            for (i in 0 until buildings.size) {
                val b = buildings[i]
                // Overhanging charcoal eaves + signature crimson-red Nordic fascia trim around roofline!
                drawLitMesh(boxMesh, b.centerX, b.height - 0.36f, b.centerZ, b.halfW * 2.16f, 0.44f, b.halfD * 2.16f, darkR, darkG, darkB)
                drawLitMesh(boxMesh, b.centerX, b.height - 0.10f, b.minZ - 0.36f, b.halfW * 2.22f, 0.28f, 0.24f, redR, redG, redB)
                drawLitMesh(boxMesh, b.centerX, b.height - 0.10f, b.maxZ + 0.36f, b.halfW * 2.22f, 0.28f, 0.24f, redR, redG, redB)
                drawLitMesh(boxMesh, b.minX - 0.36f, b.height - 0.10f, b.centerZ, 0.24f, 0.28f, b.halfD * 2.22f, redR, redG, redB)
                drawLitMesh(boxMesh, b.maxX + 0.36f, b.height - 0.10f, b.centerZ, 0.24f, 0.28f, b.halfD * 2.22f, redR, redG, redB)

                if (!b.isPlayable) {
                    // Distant Icelandic village halls with pitched charcoal roofs & crimson stave spires!
                    drawLitMesh(coneMesh, b.centerX, b.height + 2.4f, b.centerZ, b.halfW * 0.92f, 4.8f, b.halfD * 0.92f, darkR, darkG, darkB)
                    drawLitMesh(boxMesh, b.centerX, b.height + 0.35f, b.centerZ, b.halfW * 1.9f, 0.28f, b.halfD * 1.9f, redR, redG, redB)
                    if (b.styleVariant % 2 == 0) {
                        drawLitMesh(coneMesh, b.centerX, b.height + 5.8f, b.centerZ, 1.3f, 3.6f, 1.3f, darkR, darkG, darkB)
                        drawLitMesh(coneMesh, b.centerX, b.height + 7.7f, b.centerZ, 0.32f, 1.1f, 0.32f, woodR, woodG, woodB)
                    }
                    continue
                }

                // Dry-stone cobblestone perimeter garden wall base (low curb around foundation)
                drawLitMesh(boxMesh, b.centerX, 0.72f, b.maxZ + 0.38f, b.halfW * 2.10f, 1.44f, 0.56f, stoneR, stoneG, stoneB)
                drawLitMesh(boxMesh, b.centerX, 0.72f, b.minZ - 0.38f, b.halfW * 2.10f, 1.44f, 0.56f, stoneR, stoneG, stoneB)

                when (b.styleVariant) {
                    0 -> {
                        // VARIANT 0 (Grand Stave Hall — exact hero match to photo!):
                        // Multi-tiered stave-church cupola spire positioned at back edge so central roof stays wide open!
                        val sx = b.centerX + b.halfW * 0.36f
                        val sz = b.minZ + 2.0f
                        // Tier 1 charcoal base + crimson fascia + white diamond lattice window + round wooden medallion
                        drawLitMesh(boxMesh, sx, b.height + 1.35f, sz, 3.3f, 2.7f, 3.3f, darkR, darkG, darkB)
                        drawLitMesh(boxMesh, sx, b.height + 2.75f, sz, 3.75f, 0.26f, 3.75f, redR, redG, redB)
                        drawLitMesh(boxMesh, sx, b.height + 1.45f, sz + 1.68f, 0.95f, 1.15f, 0.14f, 0.92f, 0.92f, 0.88f)
                        drawLitMesh(cylMesh, sx, b.height + 1.95f, sz + 1.74f, 0.44f, 0.16f, 0.44f, woodR, woodG, woodB, rotX = 90f)
                        // Tier 2 narrower stave belfry + steep pyramidal charcoal spire + dragon finial
                        drawLitMesh(boxMesh, sx, b.height + 3.65f, sz, 2.05f, 1.75f, 2.05f, darkR, darkG, darkB)
                        drawLitMesh(boxMesh, sx, b.height + 4.55f, sz, 2.45f, 0.22f, 2.45f, redR, redG, redB)
                        drawLitMesh(coneMesh, sx, b.height + 6.45f, sz, 1.55f, 3.6f, 1.55f, darkR, darkG, darkB)
                        drawLitMesh(coneMesh, sx, b.height + 8.55f, sz, 0.28f, 1.15f, 0.28f, woodR, woodG, woodB)
                        // Sweeping curved dragon-head prows at opposite corners + carved ring-crest beam!
                        drawLitMesh(boxMesh, b.minX - 0.55f, b.height + 0.95f, b.minZ - 0.55f, 0.36f, 2.2f, 0.36f, woodR, woodG, woodB, rotY = 45f, rotZ = 28f)
                        drawLitMesh(coneMesh, b.minX - 0.95f, b.height + 2.05f, b.minZ - 0.95f, 0.34f, 0.85f, 0.34f, redR, redG, redB, rotY = 45f, rotZ = 42f)
                        drawLitMesh(boxMesh, b.maxX + 0.55f, b.height + 0.95f, b.maxZ + 0.55f, 0.36f, 2.2f, 0.36f, woodR, woodG, woodB, rotY = 45f, rotZ = -28f)
                        drawLitMesh(coneMesh, b.maxX + 0.95f, b.height + 2.05f, b.maxZ + 0.95f, 0.34f, 0.85f, 0.34f, redR, redG, redB, rotY = 45f, rotZ = -42f)
                        for (ri in -2..2) {
                            drawLitMesh(cylMesh, b.centerX + ri * 1.45f, b.height + 0.34f, b.minZ + 0.24f, 0.32f, 0.14f, 0.32f, woodR, woodG, woodB, rotX = 90f)
                        }
                    }
                    1 -> {
                        // VARIANT 1 (Turf-Roof Viking Longhouse — left annex of photo!):
                        // Lush green-gold mossy sod roof curb & stone edging + timber gable dormer + Norse totem!
                        drawLitMesh(boxMesh, b.centerX, b.height + 0.16f, b.minZ + 0.55f, b.halfW * 2.04f, 0.36f, 1.15f, turfR, turfG, turfB)
                        drawLitMesh(boxMesh, b.centerX, b.height + 0.16f, b.maxZ - 0.55f, b.halfW * 2.04f, 0.36f, 1.15f, turfR, turfG, turfB)
                        drawLitMesh(boxMesh, b.minX + 0.55f, b.height + 0.16f, b.centerZ, 1.15f, 0.36f, b.halfD * 1.85f, turfR, turfG, turfB)
                        drawLitMesh(boxMesh, b.maxX - 0.55f, b.height + 0.16f, b.centerZ, 1.15f, 0.36f, b.halfD * 1.85f, turfR, turfG, turfB)
                        // Small charcoal & crimson gable dormer hut on corner
                        val dx = b.minX + 2.1f
                        val dz = b.minZ + 2.0f
                        drawLitMesh(boxMesh, dx, b.height + 1.0f, dz, 2.5f, 1.9f, 2.5f, darkR, darkG, darkB)
                        drawLitMesh(coneMesh, dx, b.height + 2.85f, dz, 1.9f, 1.9f, 1.9f, turfR * 0.92f, turfG * 0.95f, turfB)
                        drawLitMesh(boxMesh, dx, b.height + 1.98f, dz + 1.28f, 2.7f, 0.22f, 0.18f, redR, redG, redB)
                        drawLitMesh(boxMesh, dx, b.height + 1.0f, dz + 1.28f, 0.78f, 0.92f, 0.12f, 0.92f, 0.92f, 0.88f)
                    }
                    2 -> {
                        // VARIANT 2 (Twin-Gable Mead Hall with Norse shield wall & dragon prows!)
                        val gy = b.height + 0.95f
                        drawLitMesh(coneMesh, b.centerX, gy + 0.4f, b.minZ + 1.25f, 2.4f, 2.6f, 1.6f, darkR, darkG, darkB)
                        drawLitMesh(boxMesh, b.centerX, b.height + 0.22f, b.minZ + 0.25f, 4.4f, 0.26f, 0.26f, redR, redG, redB)
                        drawLitMesh(coneMesh, b.centerX, gy + 0.4f, b.maxZ - 1.25f, 2.4f, 2.6f, 1.6f, darkR, darkG, darkB)
                        drawLitMesh(boxMesh, b.centerX, b.height + 0.22f, b.maxZ - 0.25f, 4.4f, 0.26f, 0.26f, redR, redG, redB)
                        // Sweeping dragon prows at the twin peaks
                        drawLitMesh(coneMesh, b.centerX, b.height + 2.95f, b.minZ + 1.15f, 0.30f, 1.05f, 0.30f, woodR, woodG, woodB, rotX = -26f)
                        drawLitMesh(coneMesh, b.centerX, b.height + 2.95f, b.maxZ - 1.15f, 0.30f, 1.05f, 0.30f, woodR, woodG, woodB, rotX = 26f)
                        // Round painted Norse shields hung along upper timber walls
                        for (si in -1..1) {
                            val sx = b.centerX + si * (b.halfW * 0.52f)
                            val sr = if (si == 0) redR else 0.18f
                            val sg = if (si == 0) redG else 0.44f
                            val sb = if (si == 0) redB else 0.62f
                            drawLitMesh(cylMesh, sx, b.height - 1.6f, b.maxZ + 0.16f, 0.72f, 0.16f, 0.72f, sr, sg, sb, rotX = 90f)
                            drawLitMesh(sphereMesh, sx, b.height - 1.6f, b.maxZ + 0.26f, 0.22f, 0.22f, 0.14f, 0.88f, 0.72f, 0.26f)
                            drawLitMesh(cylMesh, sx, b.height - 1.6f, b.minZ - 0.16f, 0.72f, 0.16f, 0.72f, sr, sg, sb, rotX = 90f)
                        }
                    }
                    3 -> {
                        // VARIANT 3 (Village Rowhouse Gables — repeating triangular dormers from right side of photo!)
                        for (di in -1..1) {
                            val dx = b.centerX + di * (b.halfW * 0.58f)
                            val dz = b.minZ + 1.15f
                            drawLitMesh(boxMesh, dx, b.height + 0.75f, dz, 1.75f, 1.5f, 1.75f, darkR, darkG, darkB)
                            drawLitMesh(coneMesh, dx, b.height + 2.15f, dz, 1.45f, 1.45f, 1.45f, darkR, darkG, darkB)
                            drawLitMesh(boxMesh, dx, b.height + 1.52f, dz + 0.90f, 1.95f, 0.18f, 0.14f, redR, redG, redB)
                            drawLitMesh(boxMesh, dx, b.height + 0.72f, dz + 0.90f, 0.66f, 0.76f, 0.10f, 0.92f, 0.92f, 0.88f)
                        }
                    }
                    else -> {
                        // VARIANT 4 (Nordic Watch-Keep with stone Viking statue & pine tree inspired by photo!)
                        // Corner stave watchtower
                        val tx = b.maxX - 1.75f
                        val tz = b.minZ + 1.75f
                        drawLitMesh(boxMesh, tx, b.height + 1.8f, tz, 2.4f, 3.6f, 2.4f, darkR, darkG, darkB)
                        drawLitMesh(boxMesh, tx, b.height + 3.65f, tz, 2.8f, 0.24f, 2.8f, redR, redG, redB)
                        drawLitMesh(coneMesh, tx, b.height + 5.2f, tz, 1.75f, 2.9f, 1.75f, darkR, darkG, darkB)
                        // Sculpted mossy-gray Viking warrior statue on cobble plinth at front-left ground corner!
                        val vx = b.minX - 1.55f
                        val vz = b.maxZ + 1.45f
                        drawLitMesh(boxMesh, vx, 0.65f, vz, 1.45f, 1.3f, 1.45f, stoneR, stoneG, stoneB)
                        drawLitMesh(boxMesh, vx, 2.15f, vz, 0.86f, 1.7f, 0.64f, 0.44f, 0.49f, 0.46f)
                        drawLitMesh(sphereMesh, vx, 3.25f, vz, 0.36f, 0.38f, 0.36f, 0.46f, 0.51f, 0.48f)
                        drawLitMesh(coneMesh, vx, 3.68f, vz, 0.38f, 0.56f, 0.38f, 0.42f, 0.46f, 0.44f)
                        // Dark Nordic pine tree beside opposite ground corner!
                        val px = b.maxX + 1.65f
                        val pz = b.maxZ + 1.45f
                        drawLitMesh(cylMesh, px, 1.6f, pz, 0.24f, 3.2f, 0.24f, 0.26f, 0.16f, 0.10f)
                        drawLitMesh(coneMesh, px, 3.2f, pz, 1.65f, 2.6f, 1.65f, 0.11f, 0.26f, 0.14f)
                        drawLitMesh(coneMesh, px, 4.7f, pz, 1.25f, 2.3f, 1.25f, 0.12f, 0.30f, 0.15f)
                        drawLitMesh(coneMesh, px, 6.0f, pz, 0.82f, 1.9f, 0.82f, 0.14f, 0.34f, 0.17f)
                    }
                }
            }
        } else if (isMoon) {
            // LUNAR CITY: 5 variations inspired by BOTH uploaded Lunar images!
            // (Retro mid-century cantilevered moon outposts with exterior stairs + Pedestal geodesic bio-domes + Curved labs + Radar dish towers!)
            val hullW = 0.90f; val hullG = 0.93f; val hullB = 0.91f
            val tealR = 0.26f; val tealG = 0.48f; val tealB = 0.56f
            val silverR = 0.72f; val silverG = 0.77f; val silverB = 0.84f

            for (i in 0 until buildings.size) {
                val b = buildings[i]
                if (!b.isPlayable) {
                    // Distant pedestal lunar bio-domes & tall radar dish towers across the moonscape!
                    val rimY = b.height * 0.62f
                    // 4 hanging cylindrical fuel/cryo pods under the saucer rim
                    for (pi in 0 until 4) {
                        val a = pi * (PI * 0.5).toFloat() + 0.4f
                        val px = b.centerX + cos(a) * (b.halfW * 0.84f)
                        val pz = b.centerZ + sin(a) * (b.halfD * 0.84f)
                        drawLitMesh(cylMesh, px, rimY - 1.2f, pz, 0.95f, 2.4f, 0.95f, hullW, hullG, hullB)
                        drawLitMesh(sphereMesh, px, rimY - 2.35f, pz, 0.95f, 0.65f, 0.95f, silverR, silverG, silverB)
                    }
                    // Alternating tall parabolic radar dish mast on every 3rd distant station
                    if (b.styleVariant == 3) {
                        drawLitMesh(cylMesh, b.centerX, b.height + 2.8f, b.centerZ, 0.65f, 5.6f, 0.65f, silverR, silverG, silverB)
                        drawLitMesh(coneMesh, b.centerX, b.height + 6.2f, b.centerZ, 3.2f, 1.5f, 3.2f, hullW, hullG, hullB, rotY = t * 14f + i * 40f, rotX = 28f)
                    }
                    continue
                }

                when (b.styleVariant) {
                    0 -> {
                        // VARIANT 0 (Mid-Century Retro Cantilevered Moon Outpost — exact match to Image 1!):
                        // Bold cream-white cantilevered upper fascia border + diagonal metal staircase + white comm mast + roof hatch!
                        val upperMidY = b.height * 0.73f
                        val upperH = b.height * 0.54f
                        drawLitMesh(boxMesh, b.centerX, b.height - 0.16f, b.centerZ, b.halfW * 2.12f, 0.34f, b.halfD * 2.12f, hullW, hullG, hullB)
                        drawLitMesh(boxMesh, b.centerX, b.height * 0.46f, b.centerZ, b.halfW * 2.12f, 0.32f, b.halfD * 2.12f, hullW, hullG, hullB)
                        // Rounded corner bevel posts framing the panoramic window wrap
                        for (sx in floatArrayOf(-1f, 1f)) {
                            for (sz in floatArrayOf(-1f, 1f)) {
                                drawLitMesh(cylMesh, b.centerX + sx * b.halfW, upperMidY, b.centerZ + sz * b.halfD, 0.36f, upperH, 0.36f, hullW, hullG, hullB)
                            }
                        }
                        // Diagonal exterior lunar metal staircase with white safety handrail (from ground up to upper deck!)
                        val stairX = b.minX - 1.35f
                        val stairZ = b.maxZ - 1.2f
                        val stairLen = b.height * 0.68f
                        drawLitMesh(boxMesh, stairX, b.height * 0.24f, stairZ + 1.4f, 1.25f, 0.24f, stairLen, tealR, tealG, tealB, rotX = 36f)
                        drawLitMesh(boxMesh, stairX - 0.62f, b.height * 0.34f, stairZ + 1.4f, 0.08f, 0.10f, stairLen, hullW, hullG, hullB, rotX = 36f)
                        drawLitMesh(boxMesh, stairX + 0.62f, b.height * 0.34f, stairZ + 1.4f, 0.08f, 0.10f, stairLen, hullW, hullG, hullB, rotX = 36f)
                        // Rooftop rounded white hatch cupola & vertical retro comms spire
                        drawLitMesh(cylMesh, b.centerX + b.halfW * 0.36f, b.height + 0.36f, b.minZ + 1.9f, 1.45f, 0.72f, 1.45f, hullW, hullG, hullB)
                        drawLitMesh(cylMesh, b.minX + 1.7f, b.height + 2.4f, b.minZ + 1.7f, 0.24f, 4.8f, 0.24f, hullW, hullG, hullB)
                    }
                    1 -> {
                        // VARIANT 1 (Pedestal Geodesic Bio-Dome Station — exact match to Image 2!):
                        // Ribbed circular white collar + 4 hanging under-rim cylindrical cryo pods + corner geodesic dome ring!
                        val underY = b.height * 0.52f
                        drawLitMesh(cylMesh, b.centerX, b.height - 0.18f, b.centerZ, b.halfW * 1.14f, 0.38f, b.halfD * 1.14f, hullW, hullG, hullB)
                        drawLitMesh(cylMesh, b.centerX, underY, b.centerZ, b.halfW * 1.10f, 0.42f, b.halfD * 1.10f, silverR, silverG, silverB)
                        // 4 hanging cylindrical white cryo-fuel pods beneath the saucer rim
                        for (pi in 0 until 4) {
                            val a = pi * (PI * 0.5).toFloat() + 0.785f
                            val px = b.centerX + cos(a) * (b.halfW * 0.86f)
                            val pz = b.centerZ + sin(a) * (b.halfD * 0.86f)
                            drawLitMesh(cylMesh, px, underY - 1.05f, pz, 0.82f, 2.1f, 0.82f, hullW, hullG, hullB)
                            drawLitMesh(sphereMesh, px, underY - 2.05f, pz, 0.82f, 0.52f, 0.82f, silverR, silverG, silverB)
                        }
                        // Compact raised geodesic observatory dome collar at back corner (keeps center clear!)
                        val dx = b.centerX - b.halfW * 0.32f
                        val dz = b.minZ + 2.3f
                        drawLitMesh(cylMesh, dx, b.height + 0.32f, dz, 2.15f, 0.64f, 2.15f, hullW, hullG, hullB)
                    }
                    2 -> {
                        // VARIANT 2 (Curved Low-Slung Observatory Lab Corridor — Image 2 foreground!):
                        // Rounded cylindrical end-caps + sleek white roof cornice + twin side pressurized cryo-tanks!
                        drawLitMesh(cylMesh, b.minX, b.height * 0.5f, b.centerZ, b.halfD * 0.96f, b.height, b.halfD * 0.96f, hullW * 0.95f, hullG * 0.96f, hullB * 0.98f)
                        drawLitMesh(cylMesh, b.maxX, b.height * 0.5f, b.centerZ, b.halfD * 0.96f, b.height, b.halfD * 0.96f, hullW * 0.95f, hullG * 0.96f, hullB * 0.98f)
                        drawLitMesh(boxMesh, b.centerX, b.height - 0.14f, b.centerZ, b.halfW * 2.08f, 0.32f, b.halfD * 2.08f, hullW, hullG, hullB)
                        drawLitMesh(boxMesh, b.centerX, 0.35f, b.centerZ, b.halfW * 2.08f, 0.70f, b.halfD * 2.08f, silverR, silverG, silverB)
                        // Rooftop docking hatch
                        drawLitMesh(cylMesh, b.centerX, b.height + 0.18f, b.minZ + 1.8f, 1.35f, 0.36f, 1.35f, silverR, silverG, silverB)
                    }
                    3 -> {
                        // VARIANT 3 (Retro Cantilevered Outpost + Tall Pedestal Parabolic Radar Dish Tower — Image 1 & Image 2 right!)
                        drawLitMesh(boxMesh, b.centerX, b.height - 0.16f, b.centerZ, b.halfW * 2.12f, 0.34f, b.halfD * 2.12f, hullW, hullG, hullB)
                        drawLitMesh(boxMesh, b.centerX, b.height * 0.46f, b.centerZ, b.halfW * 2.12f, 0.32f, b.halfD * 2.12f, tealR, tealG, tealB)
                        // Tall pedestal radar dish tower at back-right corner
                        val rx = b.maxX - 1.6f
                        val rz = b.minZ + 1.6f
                        val dishYaw = t * 22f + i * 55f
                        drawLitMesh(cylMesh, rx, b.height + 2.4f, rz, 0.44f, 4.8f, 0.44f, silverR, silverG, silverB)
                        drawLitMesh(coneMesh, rx, b.height + 5.15f, rz, 2.35f, 1.15f, 2.35f, hullW, hullG, hullB, rotY = dishYaw, rotX = 32f)
                        drawLitMesh(cylMesh, rx, b.height + 5.65f, rz, 0.12f, 1.25f, 0.12f, tealR, tealG, tealB, rotY = dishYaw, rotX = 32f)
                    }
                    else -> {
                        // VARIANT 4 (Elevated Mushroom Twin-Pod Outpost — Image 2!)
                        val underY = b.height * 0.54f
                        drawLitMesh(cylMesh, b.centerX, b.height - 0.16f, b.centerZ, b.halfW * 1.15f, 0.36f, b.halfD * 1.15f, hullW, hullG, hullB)
                        for (pi in 0 until 4) {
                            val a = pi * (PI * 0.5).toFloat()
                            val px = b.centerX + cos(a) * (b.halfW * 0.88f)
                            val pz = b.centerZ + sin(a) * (b.halfD * 0.88f)
                            drawLitMesh(cylMesh, px, underY - 0.9f, pz, 0.74f, 1.9f, 0.74f, hullW, hullG, hullB)
                        }
                        // Twin silver pressurized cargo canisters along back roof edge
                        drawLitMesh(cylMesh, b.centerX - 1.4f, b.height + 0.52f, b.minZ + 1.4f, 0.55f, 2.2f, 0.55f, silverR, silverG, silverB, rotZ = 90f)
                        drawLitMesh(cylMesh, b.centerX + 1.4f, b.height + 0.52f, b.minZ + 1.4f, 0.55f, 2.2f, 0.55f, silverR, silverG, silverB, rotZ = 90f)
                    }
                }
            }
        }

        // Emissive rooftop trim + translucent Geodesic Glass Domes & Retro Planet Lamps on Lunar City!
        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until engine.world.playableBuildings.size) {
            val b = engine.world.playableBuildings[i]
            val rgb = engine.world.getAccentRgb(b.accentColorIndex)
            val isFlyBuilding = (b.id == engine.fly.buildingId)

            // On Valhalla, keep authentic wooden look and only light up the target fly hall in radiant gold!
            if (isValhalla && !isFlyBuilding) continue

            val r = if (isFlyBuilding) 1.0f else if (isMoon) 0.42f else rgb[0]
            val g = if (isFlyBuilding) 0.88f else if (isMoon) 0.92f else rgb[1]
            val bl = if (isFlyBuilding) 0.12f else if (isMoon) 1.0f else rgb[2]
            val thick = if (isFlyBuilding) 0.30f else if (isMoon) 0.12f else 0.16f
            val trimY = b.height + (if (isValhalla || isMoon) 0.14f else 0.52f)
            val a = if (isFlyBuilding) 0.96f else if (isMoon) 0.45f else if (b.accentColorIndex >= 0) 0.82f else 0.35f

            drawEmissiveBox(b.centerX, trimY, b.minZ + 0.08f, b.halfW * 2f + thick, thick * 0.65f, thick, r, g, bl, a)
            drawEmissiveBox(b.centerX, trimY, b.maxZ - 0.08f, b.halfW * 2f + thick, thick * 0.65f, thick, r, g, bl, a)
            drawEmissiveBox(b.minX + 0.08f, trimY, b.centerZ, thick, thick * 0.65f, b.halfD * 2f + thick, r, g, bl, a)
            drawEmissiveBox(b.maxX - 0.08f, trimY, b.centerZ, thick, thick * 0.65f, b.halfD * 2f + thick, r, g, bl, a)
        }

        // Geodesic glass domes (Image 2) & warm planet-bay lamps (Image 1) on Lunar City!
        if (isMoon) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            for (i in 0 until buildings.size) {
                val b = buildings[i]
                if (!b.isPlayable) {
                    // Distant dramatic geodesic glass bio-domes crowning the pedestal stations!
                    if (b.styleVariant != 3) {
                        val dr = b.halfW * 0.96f
                        drawEmissiveSphere(b.centerX, b.height + dr * 0.12f, b.centerZ, dr, 0.58f, 0.84f, 0.96f, 0.34f)
                        drawEmissiveRing(b.centerX, b.height + 0.18f, b.centerZ, dr * 1.02f, 0f, 0f, 0.86f, 0.92f, 0.98f, 0.72f)
                        drawEmissiveRing(b.centerX, b.height + dr * 0.12f, b.centerZ, dr * 1.01f, 90f, 0f, 0.86f, 0.92f, 0.98f, 0.55f)
                        drawEmissiveRing(b.centerX, b.height + dr * 0.12f, b.centerZ, dr * 1.01f, 90f, 60f, 0.86f, 0.92f, 0.98f, 0.55f)
                        drawEmissiveRing(b.centerX, b.height + dr * 0.12f, b.centerZ, dr * 1.01f, 90f, 120f, 0.86f, 0.92f, 0.98f, 0.55f)
                    }
                } else if (b.styleVariant == 1) {
                    // Playable Variant 1 corner geodesic glass dome with silver lattice rings!
                    val dx = b.centerX - b.halfW * 0.32f
                    val dz = b.minZ + 2.3f
                    val dy = b.height + 0.55f
                    drawEmissiveSphere(dx, dy, dz, 2.0f, 0.58f, 0.86f, 0.98f, 0.36f)
                    drawEmissiveRing(dx, dy, dz, 2.04f, 0f, 0f, 0.88f, 0.94f, 1.0f, 0.78f)
                    drawEmissiveRing(dx, dy, dz, 2.02f, 90f, 0f, 0.88f, 0.94f, 1.0f, 0.62f)
                    drawEmissiveRing(dx, dy, dz, 2.02f, 90f, 90f, 0.88f, 0.94f, 1.0f, 0.62f)
                } else if (b.styleVariant == 0) {
                    // Playable Variant 0 glowing retro ringed-planet orb visible in side bay (Ref Image 1!)
                    drawEmissiveSphere(b.maxX + 0.12f, b.height * 0.72f, b.centerZ, 0.86f, 1.0f, 0.76f, 0.44f, 0.90f)
                }
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun drawRooftopProps() {
        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.28f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.24f)
        GLES20.glUniform3f(litShader.uRimColor, 0.55f, 0.68f, 0.95f)
        bindLitWeather()

        val t = engine.elapsedTime
        val props = engine.world.props
        for (i in 0 until props.size) {
            val p = props[i]
            when (p.type) {
                PropType.AC_UNIT -> {
                    // Main galvanized housing
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.5f, p.z, p.w, p.h, p.d, 0.44f, 0.48f, 0.56f)
                    // Dark recessed fan shroud on top + spinning fan blades!
                    drawLitMesh(cylMesh, p.x - p.w * 0.16f, p.y + p.h + 0.04f, p.z, p.d * 0.34f, 0.08f, p.d * 0.34f, 0.10f, 0.12f, 0.16f)
                    drawLitMesh(boxMesh, p.x - p.w * 0.16f, p.y + p.h + 0.06f, p.z, p.d * 0.56f, 0.04f, 0.10f, 0.24f, 0.28f, 0.34f, t * 240f + p.x * 20f)
                    drawLitMesh(boxMesh, p.x - p.w * 0.16f, p.y + p.h + 0.06f, p.z, 0.10f, 0.04f, p.d * 0.56f, 0.24f, 0.28f, 0.34f, t * 240f + p.x * 20f)
                    // Side ventilation louver bar & duct box
                    drawLitMesh(boxMesh, p.x + p.w * 0.58f, p.y + p.h * 0.35f, p.z, 0.36f, p.h * 0.55f, p.d * 0.5f, 0.36f, 0.40f, 0.48f)
                }
                PropType.PENTHOUSE -> {
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.5f, p.z, p.w, p.h, p.d, 0.30f, 0.32f, 0.40f)
                    // Overhanging concrete coping roof + rooftop hatch box
                    drawLitMesh(boxMesh, p.x, p.y + p.h + 0.14f, p.z, p.w + 0.38f, 0.24f, p.d + 0.38f, 0.38f, 0.41f, 0.50f)
                    drawLitMesh(boxMesh, p.x + p.w * 0.2f, p.y + p.h + 0.36f, p.z - p.d * 0.2f, 0.72f, 0.28f, 0.72f, 0.24f, 0.27f, 0.34f)
                    // Recessed rooftop doorway frame
                    drawLitMesh(boxMesh, p.x, p.y + 0.92f, p.z + p.d * 0.51f, 0.92f, 1.82f, 0.10f, 0.15f, 0.17f, 0.22f)
                }
                PropType.WATER_TOWER -> {
                    val legH = p.h * 0.42f
                    val ox = p.w * 0.32f
                    // Steel stilt legs
                    drawLitMesh(cylMesh, p.x - ox, p.y + legH * 0.5f, p.z - ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x + ox, p.y + legH * 0.5f, p.z - ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x - ox, p.y + legH * 0.5f, p.z + ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x + ox, p.y + legH * 0.5f, p.z + ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    // Horizontal steel ring braces
                    drawLitMesh(boxMesh, p.x, p.y + legH * 0.55f, p.z - ox, ox * 2f, 0.08f, 0.08f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x, p.y + legH * 0.55f, p.z + ox, ox * 2f, 0.08f, 0.08f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x - ox, p.y + legH * 0.55f, p.z, 0.08f, 0.08f, ox * 2f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x + ox, p.y + legH * 0.55f, p.z, 0.08f, 0.08f, ox * 2f, 0.18f, 0.20f, 0.24f)
                    // Cedar stave tank + dark iron compression hoops
                    val tankH = p.h * 0.42f
                    val tankY = p.y + legH + tankH * 0.5f
                    drawLitMesh(cylMesh, p.x, tankY, p.z, p.w * 0.48f, tankH, p.d * 0.48f, 0.46f, 0.30f, 0.18f)
                    drawLitMesh(cylMesh, p.x, tankY - tankH * 0.30f, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    drawLitMesh(cylMesh, p.x, tankY, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    drawLitMesh(cylMesh, p.x, tankY + tankH * 0.30f, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    // Conical slate roof + lightning finial spike
                    drawLitMesh(coneMesh, p.x, p.y + legH + tankH + 0.45f, p.z, p.w * 0.55f, 0.95f, p.d * 0.55f, 0.20f, 0.23f, 0.29f)
                    drawLitMesh(cylMesh, p.x, p.y + legH + tankH + 1.18f, p.z, 0.04f, 0.65f, 0.04f, 0.42f, 0.46f, 0.56f)
                }
                PropType.ANTENNA -> {
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.5f, p.z, 0.10f, p.h, 0.10f, 0.48f, 0.54f, 0.64f)
                    // Radio dipole crossbars
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.72f, p.z, 1.45f, 0.06f, 0.06f, 0.44f, 0.50f, 0.60f)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.52f, p.z, 0.06f, 0.06f, 1.10f, 0.44f, 0.50f, 0.60f)
                }
                PropType.BILLBOARD -> {
                    // Structural steel cabinet + twin support legs to roof
                    drawLitMesh(boxMesh, p.x, p.y, p.z, p.w + 0.36f, p.h + 0.36f, p.d, 0.12f, 0.14f, 0.20f, p.rotY)
                    val legOffset = p.w * 0.34f
                    val ox = if (p.rotY == 0f) legOffset else 0f
                    val oz = if (p.rotY == 0f) 0f else legOffset
                    drawLitMesh(cylMesh, p.x - ox, p.y - p.h * 0.5f - 0.55f, p.z - oz, 0.12f, 1.3f, 0.12f, 0.20f, 0.23f, 0.30f)
                    drawLitMesh(cylMesh, p.x + ox, p.y - p.h * 0.5f - 0.55f, p.z + oz, 0.12f, 1.3f, 0.12f, 0.20f, 0.23f, 0.30f)
                }
                PropType.SKYLIGHT -> {
                    // Raised dark anodized aluminum frame
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.35f, p.z, p.w + 0.24f, p.h * 0.7f, p.d + 0.24f, 0.16f, 0.19f, 0.25f)
                    // Crossbar mullions
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, p.w + 0.18f, 0.10f, 0.10f, 0.14f, 0.17f, 0.22f)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, 0.10f, 0.10f, p.d + 0.18f, 0.14f, 0.17f, 0.22f)
                }
                PropType.HELIPAD -> {
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.5f, p.z, p.w * 0.55f, p.h, p.d * 0.55f, 0.20f, 0.22f, 0.28f)
                }
                PropType.TORII_ARCH -> {
                    // Iconic Japanese vermilion rooftop Torii gate!
                    val r = 0.88f; val g = 0.14f; val b = 0.18f
                    val spread = p.w * 0.36f
                    val offX = if (p.rotY == 0f) spread else 0f
                    val offZ = if (p.rotY == 0f) 0f else spread
                    drawLitMesh(cylMesh, p.x - offX, p.y + p.h * 0.5f, p.z - offZ, 0.24f, p.h, 0.24f, r, g, b)
                    drawLitMesh(cylMesh, p.x + offX, p.y + p.h * 0.5f, p.z + offZ, 0.24f, p.h, 0.24f, r, g, b)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, p.w * 0.92f, 0.28f, 0.34f, r, g, b, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.98f, p.z, p.w * 1.15f, 0.38f, 0.54f, r * 0.92f, g * 0.85f, b * 0.85f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 1.05f, p.z, p.w * 1.22f, 0.14f, 0.62f, 0.08f, 0.08f, 0.10f, p.rotY)
                }
                PropType.LUNAR_DOME -> {
                    // Pressurized metallic base ring + ribbed geodesic collar
                    drawLitMesh(cylMesh, p.x, p.y + 0.28f, p.z, p.w * 0.54f, 0.56f, p.d * 0.54f, 0.52f, 0.58f, 0.68f)
                    drawLitMesh(cylMesh, p.x, p.y + 0.58f, p.z, p.w * 0.50f, 0.16f, p.d * 0.50f, 0.26f, 0.32f, 0.42f)
                }
                PropType.PALM_TREE -> {
                    // Hollywood rooftop palm trunk + arching green fronds!
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.48f, p.z, 0.20f, p.h * 0.96f, 0.20f, 0.46f, 0.30f, 0.18f)
                    for (f in 0 until 5) {
                        val ang = f * 72f + p.x * 13f
                        val rad = ang * MathUtil.DEG_TO_RAD
                        drawLitMesh(
                            boxMesh,
                            p.x + sin(rad) * 1.15f, p.y + p.h * 0.96f, p.z + cos(rad) * 1.15f,
                            0.55f, 0.12f, 2.25f,
                            0.18f, 0.54f, 0.22f,
                            rotY = ang
                        )
                    }
                }
                PropType.BRAZIER -> {
                    // Valhalla carved stone & gilded bronze fire basin!
                    drawLitMesh(cylMesh, p.x, p.y + 0.65f, p.z, 0.46f, 1.3f, 0.46f, 0.24f, 0.26f, 0.30f)
                    drawLitMesh(cylMesh, p.x, p.y + 1.42f, p.z, 0.72f, 0.38f, 0.72f, 0.78f, 0.60f, 0.22f)
                }
                PropType.MOVIE_BILLBOARD -> {
                    // Giant golden-framed Hollywood cinema billboard with sturdy steel supports
                    drawLitMesh(boxMesh, p.x, p.y, p.z, p.w + 0.55f, p.h + 0.55f, p.d, 0.16f, 0.12f, 0.16f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.5f + 0.24f, p.z, p.w + 0.75f, 0.24f, p.d + 0.20f, 0.88f, 0.68f, 0.22f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y - p.h * 0.5f - 0.24f, p.z, p.w + 0.75f, 0.24f, p.d + 0.20f, 0.88f, 0.68f, 0.22f, p.rotY)
                    val legOffset = p.w * 0.34f
                    val ox = if (p.rotY == 0f) legOffset else 0f
                    val oz = if (p.rotY == 0f) 0f else legOffset
                    drawLitMesh(cylMesh, p.x - ox, p.y - p.h * 0.5f - 0.85f, p.z - oz, 0.14f, 1.8f, 0.14f, 0.24f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x + ox, p.y - p.h * 0.5f - 0.85f, p.z + oz, 0.14f, 1.8f, 0.14f, 0.24f, 0.22f, 0.26f)
                }
                PropType.SPOTLIGHT -> {
                    // Hollywood premiere brass searchlight rig
                    drawLitMesh(cylMesh, p.x, p.y + 0.35f, p.z, 0.62f, 0.7f, 0.62f, 0.20f, 0.20f, 0.24f)
                    drawLitMesh(cylMesh, p.x, p.y + 1.05f, p.z, 0.48f, 0.9f, 0.48f, 0.84f, 0.68f, 0.24f)
                }
                PropType.SOLAR_ARRAY -> {
                    // Space station truss strut + twin photovoltaic wing panels
                    drawLitMesh(boxMesh, p.x, p.y, p.z, p.w, p.h, p.d, 0.10f, 0.24f, 0.56f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + 0.10f, p.z, p.w + 0.18f, 0.08f, 0.18f, 0.74f, 0.80f, 0.88f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + 0.10f, p.z, 0.18f, 0.08f, p.d + 0.12f, 0.74f, 0.80f, 0.88f, p.rotY)
                }
                PropType.SAT_DISH -> {
                    // Orbital communications dish rotating gently
                    val dishRot = p.rotY + t * 28f
                    drawLitMesh(cylMesh, p.x, p.y + 0.8f, p.z, 0.26f, 1.6f, 0.26f, 0.56f, 0.62f, 0.70f)
                    drawLitMesh(coneMesh, p.x, p.y + 1.85f, p.z, 1.2f, 0.75f, 1.2f, 0.84f, 0.88f, 0.96f, dishRot)
                    drawLitMesh(cylMesh, p.x, p.y + 2.35f, p.z, 0.08f, 0.9f, 0.08f, 0.42f, 0.48f, 0.58f)
                }
            }
        }

        // Emissive lights, warm stairwell glow, skylights, helipad H & blinking beacon halos!
        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until props.size) {
            val p = props[i]
            when (p.type) {
                PropType.PENTHOUSE -> {
                    // Warm lit rooftop exit doorway window pane
                    drawEmissiveBox(p.x, p.y + 1.25f, p.z + p.d * 0.55f, 0.48f, 0.42f, 0.04f, 1.0f, 0.78f, 0.40f, 0.90f)
                }
                PropType.ANTENNA -> {
                    val blink = 0.42f + 0.58f * sin(t * 3.6f + p.x * 0.2f + p.z * 0.15f)
                    drawEmissiveSphere(p.x, p.y + p.h + 0.18f, p.z, 0.26f + blink * 0.14f, p.accentR, p.accentG, p.accentB, blink)
                    drawGlowHalo(p.x, p.y + p.h + 0.18f, p.z, 1.8f + blink * 0.8f, p.accentR, p.accentG, p.accentB, blink * 0.42f)
                }
                PropType.BILLBOARD -> {
                    val pulse = 0.86f + 0.14f * sin(t * 2.1f + p.x * 0.12f)
                    drawEmissiveBox(p.x, p.y, p.z, p.w, p.h, p.d + 0.08f, p.accentR * pulse, p.accentG * pulse, p.accentB * pulse, 0.94f, p.rotY)
                    // Soft neon spill glow pool on rooftop below billboard
                    drawGlowHalo(p.x, p.y - 2.04f, p.z, p.w * 1.1f, p.accentR, p.accentG, p.accentB, 0.26f * pulse)
                }
                PropType.SKYLIGHT -> {
                    drawEmissiveBox(p.x, p.y + p.h * 0.74f, p.z, p.w, 0.08f, p.d, p.accentR, p.accentG, p.accentB, 0.88f)
                }
                PropType.HELIPAD -> {
                    // Crisp golden helipad circle + H marking + perimeter amber lights
                    drawEmissiveRing(p.x, p.y + p.h + 0.03f, p.z, p.w * 0.42f, 0f, 0f, 1.0f, 0.84f, 0.16f, 0.90f)
                    drawEmissiveBox(p.x - 0.65f, p.y + p.h + 0.03f, p.z, 0.22f, 0.04f, 1.65f, 1.0f, 0.90f, 0.30f, 0.92f)
                    drawEmissiveBox(p.x + 0.65f, p.y + p.h + 0.03f, p.z, 0.22f, 0.04f, 1.65f, 1.0f, 0.90f, 0.30f, 0.92f)
                    drawEmissiveBox(p.x, p.y + p.h + 0.03f, p.z, 1.4f, 0.04f, 0.22f, 1.0f, 0.90f, 0.30f, 0.92f)
                    val pulse = 0.55f + 0.45f * sin(t * 4.2f)
                    for (c in 0 until 4) {
                        val a = c * (PI * 0.5).toFloat() + 0.785f
                        drawEmissiveSphere(
                            p.x + cos(a) * (p.w * 0.48f), p.y + p.h + 0.10f, p.z + sin(a) * (p.d * 0.48f),
                            0.14f, 1.0f, 0.72f, 0.12f, pulse
                        )
                    }
                }
                PropType.LUNAR_DOME -> {
                    drawEmissiveSphere(p.x, p.y + 0.62f, p.z, p.w * 0.46f, 0.36f, 0.88f, 1.0f, 0.38f)
                    drawEmissiveRing(p.x, p.y + 0.62f, p.z, p.w * 0.50f, 0f, t * 24f, 0.52f, 0.96f, 1.0f, 0.78f)
                }
                PropType.BRAZIER -> {
                    val flicker = 0.78f + 0.22f * sin(t * 9.5f + p.x)
                    drawEmissiveSphere(p.x, p.y + 1.85f, p.z, 0.52f * flicker, 0.28f, 1.0f, 0.72f, 0.92f)
                    drawGlowHalo(p.x, p.y + 2.0f, p.z, 3.2f * flicker, 0.22f, 0.96f, 0.68f, 0.44f)
                }
                PropType.MOVIE_BILLBOARD -> {
                    // Glowing movie poster canvas + animated marquee bulb chase!
                    drawEmissiveBox(p.x, p.y, p.z, p.w, p.h, p.d + 0.10f, p.accentR, p.accentG, p.accentB, 0.94f, p.rotY)
                    drawEmissiveBox(p.x, p.y + p.h * 0.18f, p.z, p.w * 0.82f, p.h * 0.24f, p.d + 0.16f, 1.0f, 0.96f, 0.82f, 0.92f, p.rotY)
                    drawEmissiveBox(p.x, p.y - p.h * 0.26f, p.z, p.w * 0.68f, p.h * 0.14f, p.d + 0.16f, 0.12f, 0.08f, 0.14f, 0.90f, p.rotY)
                    for (bi in -3..3) {
                        val chase = 0.45f + 0.55f * sin(t * 7.5f + bi * 0.9f)
                        val bx = p.x + if (p.rotY == 0f) bi * (p.w * 0.13f) else 0f
                        val bz = p.z + if (p.rotY == 0f) 0f else bi * (p.w * 0.13f)
                        drawEmissiveSphere(bx, p.y + p.h * 0.5f + 0.26f, bz, 0.14f, 1.0f, 0.90f, 0.42f, chase)
                        drawEmissiveSphere(bx, p.y - p.h * 0.5f - 0.26f, bz, 0.14f, 1.0f, 0.90f, 0.42f, chase)
                    }
                    drawGlowHalo(p.x, p.y - p.h * 0.5f - 1.2f, p.z, p.w * 1.25f, 1.0f, 0.78f, 0.34f, 0.32f)
                }
                PropType.SPOTLIGHT -> {
                    // Sweeping dramatic golden Hollywood premiere sky beam!
                    GLES20.glEnable(GLES20.GL_BLEND)
                    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                    GLES20.glDepthMask(false)
                    GLES20.glDisable(GLES20.GL_CULL_FACE)
                    val sweepX = sin(t * 0.85f + p.rotY) * 24f
                    val sweepZ = cos(t * 0.65f + p.rotY) * 18f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y + 1.3f, p.z)
                    Matrix.rotateM(modelMatrix, 0, sweepX, 0f, 0f, 1f)
                    Matrix.rotateM(modelMatrix, 0, sweepZ, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.45f, 52f, 1.45f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
                    GLES20.glUniform3f(emissiveShader.uColor, 1.0f, 0.92f, 0.58f)
                    GLES20.glUniform1f(emissiveShader.uAlpha, 0.16f)
                    GLES20.glUniform1f(emissiveShader.uFadeV, 1f)
                    beaconTubeMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
                    GLES20.glEnable(GLES20.GL_CULL_FACE)
                    GLES20.glDepthMask(true)
                    GLES20.glDisable(GLES20.GL_BLEND)
                }
                PropType.SOLAR_ARRAY -> {
                    drawEmissiveBox(p.x, p.y + 0.04f, p.z, p.w * 0.94f, 0.04f, p.d * 0.90f, 0.18f, 0.78f, 1.0f, 0.30f, p.rotY)
                }
                PropType.SAT_DISH -> {
                    val blink = 0.5f + 0.5f * sin(t * 4.5f + p.x)
                    drawEmissiveSphere(p.x, p.y + 2.82f, p.z, 0.16f, 0.28f, 0.96f, 1.0f, blink)
                }
                else -> Unit
            }
        }
    }

    private fun drawStreetTraffic() {
        val cars = engine.world.cars
        val theme = engine.worldTheme
        val t = engine.elapsedTime

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 0f)
        GLES20.glUniform1f(litShader.uSpecStrength, if (theme == WorldTheme.MOON) 0.65f else 0.45f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.35f)
        GLES20.glUniform3f(litShader.uRimColor, 0.65f, 0.78f, 1.0f)
        bindLitWeather()

        when (theme) {
            WorldTheme.VALHALLA -> {
                // Walking Vikings striding along the runic stone avenues!
                for (i in 0 until cars.size) {
                    val c = cars[i]
                    val yaw = if (c.dirX > 0f) 90f else if (c.dirX < 0f) -90f else if (c.dirZ > 0f) 0f else 180f
                    val step = sin(t * 5.2f + i * 1.4f)
                    val bob = abs(step) * 0.14f
                    val tunicR = if (i % 3 == 0) 0.64f else if (i % 3 == 1) 0.24f else 0.46f
                    val tunicG = if (i % 3 == 0) 0.18f else if (i % 3 == 1) 0.36f else 0.32f
                    val tunicB = if (i % 3 == 0) 0.18f else if (i % 3 == 1) 0.48f else 0.20f
                    // Legs
                    drawLitMesh(boxMesh, c.x - 0.22f, 0.65f + bob, c.z + step * 0.22f, 0.26f, 0.95f, 0.26f, 0.26f, 0.18f, 0.12f, yaw)
                    drawLitMesh(boxMesh, c.x + 0.22f, 0.65f + bob, c.z - step * 0.22f, 0.26f, 0.95f, 0.26f, 0.26f, 0.18f, 0.12f, yaw)
                    // Tunic torso + broad fur shoulders
                    drawLitMesh(boxMesh, c.x, 1.60f + bob, c.z, 0.95f, 1.15f, 0.56f, tunicR, tunicG, tunicB, yaw)
                    drawLitMesh(boxMesh, c.x, 2.08f + bob, c.z, 1.18f, 0.32f, 0.68f, 0.54f, 0.46f, 0.38f, yaw)
                    // Head + horned iron helm!
                    drawLitMesh(sphereMesh, c.x, 2.52f + bob, c.z, 0.38f, 0.38f, 0.38f, 0.88f, 0.68f, 0.52f, yaw)
                    drawLitMesh(sphereMesh, c.x, 2.66f + bob, c.z, 0.42f, 0.28f, 0.42f, 0.52f, 0.56f, 0.62f, yaw)
                    drawLitMesh(coneMesh, c.x - 0.42f, 2.86f + bob, c.z, 0.10f, 0.44f, 0.10f, 0.92f, 0.88f, 0.78f, yaw)
                    drawLitMesh(coneMesh, c.x + 0.42f, 2.86f + bob, c.z, 0.10f, 0.44f, 0.10f, 0.92f, 0.88f, 0.78f, yaw)
                    // Round painted shield on left side
                    drawLitMesh(cylMesh, c.x - 0.58f, 1.55f + bob, c.z, 0.45f, 0.16f, 0.45f, 0.82f, 0.64f, 0.22f, yaw)
                }
            }
            WorldTheme.MOON -> {
                // Chunky Lunar Moon Buggies bouncing along cyan transit tracks!
                for (i in 0 until cars.size) {
                    val c = cars[i]
                    val isX = c.dirX != 0f
                    val bounce = abs(sin(t * 6.5f + i)) * 0.10f
                    val w = if (isX) 3.1f else 1.85f
                    val d = if (isX) 1.85f else 3.1f
                    // White/titanium chassis
                    drawLitMesh(boxMesh, c.x, c.y + 0.15f + bounce, c.z, w, 0.56f, d, 0.82f, 0.86f, 0.94f)
                    // Gold foil equipment rack + tiny helmeted astro driver
                    drawLitMesh(boxMesh, c.x - c.dirX * 0.4f, c.y + 0.58f + bounce, c.z - c.dirZ * 0.4f, 0.95f, 0.42f, 0.95f, 0.86f, 0.68f, 0.22f)
                    drawLitMesh(sphereMesh, c.x + c.dirX * 0.45f, c.y + 0.88f + bounce, c.z + c.dirZ * 0.45f, 0.36f, 0.36f, 0.36f, 0.96f, 0.98f, 1.0f)
                    // 4 wide dark mesh lunar tires
                    val ox = if (isX) 1.05f else 0.96f
                    val oz = if (isX) 0.96f else 1.05f
                    drawLitMesh(cylMesh, c.x - ox, 0.40f, c.z - oz, 0.42f, 0.48f, 0.42f, 0.16f, 0.18f, 0.22f)
                    drawLitMesh(cylMesh, c.x + ox, 0.40f, c.z - oz, 0.42f, 0.48f, 0.42f, 0.16f, 0.18f, 0.22f)
                    drawLitMesh(cylMesh, c.x - ox, 0.40f, c.z + oz, 0.42f, 0.48f, 0.42f, 0.16f, 0.18f, 0.22f)
                    drawLitMesh(cylMesh, c.x + ox, 0.40f, c.z + oz, 0.42f, 0.48f, 0.42f, 0.16f, 0.18f, 0.22f)
                    // Dish mast
                    drawLitMesh(cylMesh, c.x - c.dirX * 0.9f, c.y + 1.15f + bounce, c.z - c.dirZ * 0.9f, 0.08f, 1.1f, 0.08f, 0.65f, 0.72f, 0.82f)
                }
                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                for (i in 0 until cars.size) {
                    val c = cars[i]
                    val isX = c.dirX != 0f
                    drawEmissiveBox(
                        c.x + c.dirX * 1.62f, c.y + 0.16f, c.z + c.dirZ * 1.62f,
                        if (isX) 0.18f else 1.25f, 0.22f, if (isX) 1.25f else 0.18f,
                        0.32f, 0.94f, 1.0f, 0.96f
                    )
                    drawGlowHalo(c.x + c.dirX * 3.8f, 0.14f, c.z + c.dirZ * 3.8f, 3.2f, 0.28f, 0.88f, 1.0f, 0.34f)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
            else -> {
                // Classic neon city sedans & taxis (Neo Tokyo / Hollywood)
                for (i in 0 until cars.size) {
                    val c = cars[i]
                    val rgb = carColors[c.colorIndex % carColors.size]
                    val isX = c.dirX != 0f
                    val bodyW = if (isX) 3.4f else 1.55f
                    val bodyD = if (isX) 1.55f else 3.4f
                    drawLitMesh(boxMesh, c.x, c.y, c.z, bodyW, 0.65f, bodyD, rgb[0], rgb[1], rgb[2])
                    drawLitMesh(
                        boxMesh,
                        c.x - c.dirX * 0.2f, c.y + 0.52f, c.z - c.dirZ * 0.2f,
                        bodyW * 0.56f, 0.52f, bodyD * 0.56f,
                        0.10f, 0.14f, 0.22f
                    )
                }

                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                for (i in 0 until cars.size) {
                    val c = cars[i]
                    val isX = c.dirX != 0f
                    val headX = c.x + c.dirX * 1.72f
                    val headZ = c.z + c.dirZ * 1.72f
                    val tailX = c.x - c.dirX * 1.72f
                    val tailZ = c.z - c.dirZ * 1.72f
                    drawEmissiveBox(
                        headX, c.y + 0.05f, headZ,
                        if (isX) 0.18f else 1.32f, 0.24f, if (isX) 1.32f else 0.18f,
                        1.0f, 0.96f, 0.80f, 0.96f
                    )
                    drawGlowHalo(
                        c.x + c.dirX * 4.2f, 0.12f, c.z + c.dirZ * 4.2f,
                        3.4f + engine.rainIntensity * 1.6f,
                        1.0f, 0.92f, 0.72f, 0.30f + engine.rainIntensity * 0.20f
                    )
                    drawEmissiveBox(
                        tailX, c.y + 0.06f, tailZ,
                        if (isX) 0.18f else 1.30f, 0.20f, if (isX) 1.30f else 0.18f,
                        1.0f, 0.14f, 0.18f, 0.94f
                    )
                    drawGlowHalo(
                        c.x - c.dirX * 3.0f, 0.12f, c.z - c.dirZ * 3.0f,
                        2.0f + engine.rainIntensity * 1.2f,
                        1.0f, 0.16f, 0.22f, 0.24f + engine.rainIntensity * 0.18f
                    )
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    /**
     * Soft translucent drifting twilight haze sheets floating in the skyscraper canyons
     * between ground level and mid-tower heights (intensifies in mist/rain/storm!).
     */
    private fun drawCanyonMist() {
        // High-rise skyscraper canyon mist belongs exclusively to Neo Tokyo & Hollywood!
        if (engine.worldTheme == WorldTheme.VALHALLA || engine.worldTheme == WorldTheme.MOON) return
        val baseAlpha = 0.08f + engine.fogDensity * 0.16f + engine.rainIntensity * 0.05f
        val sp = engine.citySpread
        val driftX = sin(engine.elapsedTime * 0.12f) * 8f
        val driftZ = cos(engine.elapsedTime * 0.09f) * 8f

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val heights = floatArrayOf(8.5f, 14.2f, 19.8f)
        for (i in heights.indices) {
            val s = (92f + i * 24f) * sp
            val sign = if (i % 2 == 0) 1f else -1f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.frogPos.x * 0.25f + driftX * sign, heights[i], engine.frogPos.z * 0.25f + driftZ * sign)
            Matrix.scaleM(modelMatrix, 0, s, 1f, s)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(
                emissiveShader.uColor,
                engine.fogColorR * 1.15f + 0.05f,
                engine.fogColorG * 1.15f + 0.05f,
                engine.fogColorB * 1.15f + 0.08f
            )
            GLES20.glUniform1f(emissiveShader.uAlpha, baseAlpha * (1f - i * 0.22f))
            GLES20.glUniform1f(emissiveShader.uFadeV, 2f)
            discMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawGrappleAnchors() {
        val anchors = engine.world.anchors
        val best = engine.bestAnchor
        val t = engine.elapsedTime

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.45f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.38f)
        GLES20.glUniform3f(litShader.uRimColor, 1f, 0.4f, 0.75f)
        bindLitWeather()
        for (i in 0 until anchors.size) {
            val a = anchors[i]
            drawLitMesh(cylMesh, a.x, a.y - 2.0f, a.z, 0.14f, 4.0f, 0.14f, 0.28f, 0.32f, 0.44f)
            // Anchor base flange collar
            drawLitMesh(cylMesh, a.x, a.y - 3.92f, a.z, 0.42f, 0.18f, 0.42f, 0.20f, 0.24f, 0.32f)
        }

        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until anchors.size) {
            val a = anchors[i]
            val isTarget = best != null && best.id == a.id
            val pulse = 1f + sin(t * 5f + a.id) * 0.12f
            val g = if (isTarget) 0.40f else 0.28f
            val b = if (isTarget) 0.78f else 0.60f
            drawEmissiveSphere(a.x, a.y, a.z, (if (isTarget) 0.60f else 0.40f) * pulse, 1.0f, g, b, 0.96f)
            drawEmissiveRing(
                a.x, a.y, a.z,
                scale = if (isTarget) 1.45f * pulse else 0.88f,
                rotX = 90f,
                rotY = t * (if (isTarget) 180f else 75f) + a.id * 25f,
                r = if (isTarget) 1.0f else 0.30f,
                g = if (isTarget) 0.92f else 0.90f,
                b = if (isTarget) 0.25f else 1.0f,
                alpha = if (isTarget) 0.98f else 0.55f
            )
        }

        if (best != null && best.type != AnchorType.PYLON) {
            val pulse = 1.0f + sin(t * 10f) * 0.16f
            drawEmissiveSphere(best.x, best.y, best.z, 0.44f * pulse, 0.30f, 1.0f, 0.85f, 0.96f)
            drawEmissiveRing(
                best.x, best.y, best.z,
                scale = 1.45f * pulse,
                rotX = 90f,
                rotY = t * 210f,
                r = 0.28f, g = 1.0f, b = 0.86f, alpha = 0.96f
            )
            drawEmissiveRing(
                best.x, best.y, best.z,
                scale = 1.05f * pulse,
                rotX = 0f,
                rotY = -t * 160f,
                r = 1.0f, g = 0.90f, b = 0.28f, alpha = 0.90f
            )
        }
    }

    private fun drawTargetFly() {
        val f = engine.fly
        val t = engine.elapsedTime

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, f.x, f.baseY - 2.6f, f.z)
        Matrix.scaleM(modelMatrix, 0, 1.35f + sin(t * 4.5f) * 0.18f, 38f, 1.35f + sin(t * 4.5f) * 0.18f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, 1.0f, 0.86f, 0.16f)
        GLES20.glUniform1f(emissiveShader.uAlpha, 0.28f)
        GLES20.glUniform1f(emissiveShader.uFadeV, 1f)
        beaconTubeMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)

        // Warm glowing light pool on the wet rooftop directly under the beacon!
        drawGlowHalo(f.x, f.baseY - 2.58f, f.z, 4.4f, 1.0f, 0.84f, 0.18f, 0.44f)

        val ringPulse = 1.75f + sin(t * 5.2f) * 0.35f
        drawEmissiveRing(f.x, f.baseY - 2.56f, f.z, ringPulse, 0f, t * 70f, 1.0f, 0.86f, 0.10f, 0.90f)
        drawEmissiveRing(f.x, f.y, f.z, 1.35f + sin(t * 6.5f) * 0.12f, 0f, -t * 110f, 1.0f, 0.94f, 0.35f, 0.78f)

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 2f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.92f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.95f)
        GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.90f, 0.25f)
        bindLitWeather()

        val spinYaw = t * 90f
        drawLitMesh(sphereMesh, f.x, f.y, f.z, 0.65f, 0.52f, 0.82f, 0.18f, 0.28f, 0.22f, spinYaw)
        drawLitMesh(sphereMesh, f.x, f.y + 0.05f, f.z, 0.56f, 0.44f, 0.46f, 1.0f, 0.82f, 0.10f, spinYaw)
        val rad = spinYaw * MathUtil.DEG_TO_RAD
        val fwdX = sin(rad)
        val fwdZ = cos(rad)
        val rgtX = cos(rad)
        val rgtZ = -sin(rad)
        GLES20.glUniform1f(litShader.uPatternMode, 0f)
        drawLitMesh(sphereMesh, f.x + fwdX * 0.64f + rgtX * 0.22f, f.y + 0.12f, f.z + fwdZ * 0.64f + rgtZ * 0.22f, 0.24f, 0.24f, 0.24f, 1.0f, 0.22f, 0.12f)
        drawLitMesh(sphereMesh, f.x + fwdX * 0.64f - rgtX * 0.22f, f.y + 0.12f, f.z + fwdZ * 0.64f - rgtZ * 0.22f, 0.24f, 0.24f, 0.24f, 1.0f, 0.22f, 0.12f)

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val flap = sin(t * 48f) * 32f
        for (side in -1..1 step 2) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, f.x, f.y + 0.42f, f.z)
            Matrix.rotateM(modelMatrix, 0, spinYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, side * (36f + flap), 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, side * 0.72f, 0.1f, -0.1f)
            Matrix.scaleM(modelMatrix, 0, 0.85f, 0.06f, 0.44f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, 0.82f, 0.98f, 1.0f)
            GLES20.glUniform1f(emissiveShader.uAlpha, 0.74f)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            sphereMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawTongue() {
        val startX = engine.mouthWorldPos.x
        val startY = engine.mouthWorldPos.y
        val startZ = engine.mouthWorldPos.z
        val endX = engine.tongueTipPos.x
        val endY = engine.tongueTipPos.y
        val endZ = engine.tongueTipPos.z

        val dx = endX - startX
        val dy = endY - startY
        val dz = endZ - startZ
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)

        val midX = (startX + endX) * 0.5f
        val midY = (startY + endY) * 0.5f
        val midZ = (startZ + endZ) * 0.5f

        val dirX = dx / len
        val dirY = dy / len
        val dirZ = dz / len

        val dot = MathUtil.clamp(dirY, -1f, 1f)
        val angleDeg = acos(dot) * (180.0 / PI).toFloat()
        var ax = dirZ
        var az = -dirX
        val axLen = sqrt(ax * ax + az * az)
        if (axLen < 0.001f) { ax = 1f; az = 0f }

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 2f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.96f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.85f)
        GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.72f, 0.88f)
        bindLitWeather()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, midX, midY, midZ)
        Matrix.rotateM(modelMatrix, 0, angleDeg, ax, 0f, az)
        Matrix.scaleM(modelMatrix, 0, 0.14f, len, 0.14f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, 1.0f, 0.28f, 0.56f)
        cylMesh.draw(litShader.aPos, litShader.aNormal)

        drawLitMesh(sphereMesh, endX, endY, endZ, 0.36f, 0.36f, 0.36f, 1.0f, 0.38f, 0.68f)
    }

    private fun drawPredatorBirds() {
        val birds = engine.birds
        if (birds.isEmpty()) return

        val birdMat = FloatArray(16)
        val partMat = FloatArray(16)

        for (i in 0 until birds.size) {
            val b = birds[i]
            val isDiving = b.state == BirdState.DIVING
            val isLocked = b.state == BirdState.LOCK_ON

            // Subtle crisp rooftop landing circle when bird locks on or dives!
            if (isLocked || isDiving) {
                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                GLES20.glDisable(GLES20.GL_CULL_FACE)

                val p = b.diveWarningProgress.coerceIn(0f, 1f)
                val ringScale = MathUtil.lerp(4.2f, 1.9f, p)
                val ringAlpha = if (isDiving) 0.92f else 0.45f + p * 0.48f
                drawEmissiveRing(
                    b.diveTargetX, b.diveTargetY - 0.85f, b.diveTargetZ,
                    scale = ringScale, rotX = 0f, rotY = engine.elapsedTime * 220f,
                    r = 1.0f, g = 0.14f, b = 0.22f, alpha = ringAlpha
                )
                drawEmissiveRing(
                    b.diveTargetX, b.diveTargetY - 0.85f, b.diveTargetZ,
                    scale = 1.85f, rotX = 0f, rotY = -engine.elapsedTime * 160f,
                    r = 1.0f, g = 0.38f, b = 0.12f, alpha = ringAlpha * 0.85f
                )

                GLES20.glEnable(GLES20.GL_CULL_FACE)
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            // Articulated Feathered Falcon / Hawk Raptor
            GLES20.glUseProgram(litShader.program)
            GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
            GLES20.glUniform1f(litShader.uAlpha, 1f)
            GLES20.glUniform1f(litShader.uPatternMode, 4f) // Feathered raptor sheen!
            GLES20.glUniform1f(litShader.uSpecStrength, 0.32f)
            GLES20.glUniform1f(litShader.uRimStrength, if (isDiving || isLocked) 0.90f else 0.52f)
            GLES20.glUniform3f(
                litShader.uRimColor,
                if (isDiving || isLocked) 1.0f else 0.95f,
                if (isDiving || isLocked) 0.26f else 0.56f,
                if (isDiving || isLocked) 0.24f else 0.35f
            )
            bindLitWeather()

            Matrix.setIdentityM(birdMat, 0)
            Matrix.translateM(birdMat, 0, b.x, b.y, b.z)
            Matrix.rotateM(birdMat, 0, b.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(birdMat, 0, b.pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(birdMat, 0, b.bankDeg, 0f, 0f, 1f)

            val featherR = 0.22f; val featherG = 0.14f; val featherB = 0.12f
            val chestR = 0.44f; val chestG = 0.26f; val chestB = 0.18f
            val wingTipR = 0.12f; val wingTipG = 0.08f; val wingTipB = 0.10f

            drawBirdPart(birdMat, partMat, sphereMesh, 0f, 0f, 0f, 0.58f, 0.46f, 1.32f, featherR, featherG, featherB)
            drawBirdPart(birdMat, partMat, sphereMesh, 0f, -0.18f, 0.32f, 0.42f, 0.32f, 0.72f, chestR, chestG, chestB)
            drawBirdPart(birdMat, partMat, sphereMesh, 0f, 0.16f, 1.18f, 0.34f, 0.30f, 0.44f, 0.16f, 0.11f, 0.10f)
            drawBirdPart(birdMat, partMat, coneMesh, 0f, 0.06f, 1.72f, 0.14f, 0.58f, 0.14f, 1.0f, 0.76f, 0.12f, rotX = 98f)
            drawBirdPart(birdMat, partMat, sphereMesh, -0.22f, 0.24f, 1.34f, 0.09f, 0.09f, 0.09f, 1.0f, 0.32f, 0.08f)
            drawBirdPart(birdMat, partMat, sphereMesh, 0.22f, 0.24f, 1.34f, 0.09f, 0.09f, 0.09f, 1.0f, 0.32f, 0.08f)
            drawBirdPart(birdMat, partMat, boxMesh, 0f, 0.04f, -1.62f, 1.15f, 0.08f, 1.05f, wingTipR, wingTipG, wingTipB, rotX = -6f)

            val talonZ = if (isDiving) 0.55f else -0.45f
            val talonY = if (isDiving) -0.48f else -0.35f
            drawBirdPart(birdMat, partMat, sphereMesh, -0.22f, talonY, talonZ, 0.14f, 0.16f, 0.22f, 0.96f, 0.68f, 0.10f)
            drawBirdPart(birdMat, partMat, sphereMesh, 0.22f, talonY, talonZ, 0.14f, 0.16f, 0.22f, 0.96f, 0.68f, 0.10f)

            val flap = if (isDiving) -8f else sin(b.wingPhase) * 28f
            val sweepBack = if (isDiving) -44f else -10f
            val wingSpan = if (isDiving) 1.45f else 2.25f

            for (side in -1..1 step 2) {
                val s = side.toFloat()
                val wingFrame = FloatArray(16)
                Matrix.setIdentityM(wingFrame, 0)
                Matrix.translateM(wingFrame, 0, s * 0.42f, 0.12f, 0.15f)
                Matrix.rotateM(wingFrame, 0, s * sweepBack, 0f, 1f, 0f)
                Matrix.rotateM(wingFrame, 0, s * flap, 0f, 0f, 1f)

                Matrix.multiplyMM(partMat, 0, birdMat, 0, wingFrame, 0)
                Matrix.translateM(partMat, 0, s * (wingSpan * 0.48f), 0f, -0.05f)
                Matrix.scaleM(partMat, 0, wingSpan, 0.11f, 0.92f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform3f(litShader.uColor, featherR * 1.15f, featherG * 1.15f, featherB * 1.15f)
                boxMesh.draw(litShader.aPos, litShader.aNormal)

                Matrix.translateM(wingFrame, 0, s * (wingSpan * 0.90f), 0f, -0.08f)
                Matrix.rotateM(wingFrame, 0, s * (-22f), 0f, 1f, 0f)
                Matrix.rotateM(wingFrame, 0, s * (flap * 0.35f), 0f, 0f, 1f)
                Matrix.multiplyMM(partMat, 0, birdMat, 0, wingFrame, 0)
                Matrix.translateM(partMat, 0, s * (wingSpan * 0.32f), 0f, -0.10f)
                Matrix.scaleM(partMat, 0, wingSpan * 0.68f, 0.08f, 0.56f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform3f(litShader.uColor, wingTipR, wingTipG, wingTipB)
                boxMesh.draw(litShader.aPos, litShader.aNormal)
            }
        }
    }

    private fun drawBirdPart(
        birdMat: FloatArray,
        partMat: FloatArray,
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f
    ) {
        System.arraycopy(birdMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, tx, ty, tz)
        if (rotX != 0f) Matrix.rotateM(partMat, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(partMat, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        mesh.draw(litShader.aPos, litShader.aNormal)
    }

    private fun drawLightningBolt() {
        val alpha = ((engine.lightningFlash - 0.2f) * 1.15f).coerceIn(0f, 0.95f)
        val yawRad = (engine.camYawDeg + 14f) * MathUtil.DEG_TO_RAD
        val dist = 128f
        val baseX = engine.camPos.x + sin(yawRad) * dist
        val baseZ = engine.camPos.z - cos(yawRad) * dist

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        val segs = 5
        val segH = 19f
        for (i in 0 until segs) {
            val y = 105f - i * segH
            val jitter = sin(i * 4.7f + engine.elapsedTime * 3.0f) * 6.5f
            val slant = cos(i * 3.3f) * 22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, baseX + jitter, y, baseZ)
            Matrix.rotateM(modelMatrix, 0, slant, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.85f, segH * 1.18f, 0.85f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, 0.82f, 0.92f, 1.0f)
            GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawMotesAndParticles() {
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        val motes = engine.world.motes
        for (i in 0 until motes.size) {
            val m = motes[i]
            val glow = 0.35f + 0.35f * sin(engine.elapsedTime * 2.2f + m.phase)
            when (m.colorType) {
                0 -> drawEmissiveSphere(m.x, m.y, m.z, 0.16f, 1.0f, 0.82f, 0.38f, glow)
                1 -> drawEmissiveSphere(m.x, m.y, m.z, 0.15f, 0.42f, 0.90f, 1.0f, glow)
                else -> drawEmissiveSphere(m.x, m.y, m.z, 0.14f, 1.0f, 0.50f, 0.78f, glow)
            }
        }

        val particles = engine.particles
        for (i in 0 until particles.size) {
            val p = particles[i]
            if (!p.active) continue
            val t = p.life / p.maxLife
            val alpha = (1f - t).coerceIn(0f, 1f)
            val s = p.size * (1f + t * 0.6f)
            drawEmissiveSphere(p.x, p.y, p.z, s, p.r, p.g, p.b, alpha)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun bindLitWeather() {
        GLES20.glUniform1f(litShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(litShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(litShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(litShader.uWetness, engine.rainIntensity)
    }

    private fun drawRain() {
        val intensity = engine.rainIntensity.coerceIn(0f, 1f)
        val activeCount = (rainCount * intensity).toInt().coerceAtLeast(1)
        val t = engine.elapsedTime
        val centerX = engine.frogPos.x
        val centerY = engine.frogPos.y + 12f
        val centerZ = engine.frogPos.z
        val flashBoost = engine.lightningFlash * 0.35f
        val r = (0.58f + flashBoost).coerceAtMost(1f)
        val g = (0.78f + flashBoost).coerceAtMost(1f)
        val b = (0.98f + flashBoost * 0.5f).coerceAtMost(1f)
        val alpha = 0.22f + intensity * 0.26f
        val windSlant = if (engine.weatherType == WeatherType.STORM) 13f else 7f

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        for (i in 0 until activeCount) {
            val fallSpan = 34f
            val yOffset = ((rainY[i] - t * rainSpeed[i]) % fallSpan + fallSpan) % fallSpan - fallSpan * 0.45f
            val xDrift = (rainX[i] - (t * (if (engine.weatherType == WeatherType.STORM) 5.5f else 2.2f)) % 44f + 66f) % 44f - 22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, centerX + xDrift, centerY + yOffset, centerZ + rainZ[i])
            Matrix.rotateM(modelMatrix, 0, windSlant, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.042f, rainLen[i], 0.042f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
            GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawRainSplashes() {
        val intensity = engine.rainIntensity.coerceIn(0f, 1f)
        if (engine.groundY <= CityWorld.STREET_Y + 0.5f) return
        val t = engine.elapsedTime
        val active = (splashCount * intensity).toInt().coerceAtLeast(1)

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        for (i in 0 until active) {
            val phase = (t * 2.2f + splashPhase[i]) % 1.0f
            val scale = 0.14f + phase * 0.58f
            val alpha = (1f - phase) * 0.42f * intensity
            drawEmissiveRing(
                engine.frogPos.x + splashX[i],
                engine.groundY + 0.06f,
                engine.frogPos.z + splashZ[i],
                scale = scale, rotX = 0f, rotY = 0f,
                r = 0.68f, g = 0.85f, b = 1.0f, alpha = alpha
            )
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawGlowHalo(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, size, 1f, size)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
        GLES20.glUniform1f(emissiveShader.uFadeV, 2f)
        discMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawLitMesh(
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        mesh.draw(litShader.aPos, litShader.aNormal)
    }

    private fun drawEmissiveBox(
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        rotY: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, a)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawEmissiveSphere(
        tx: Float, ty: Float, tz: Float,
        s: Float, r: Float, g: Float, b: Float, a: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, s, s, s)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, a)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        sphereMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawEmissiveRing(
        tx: Float, ty: Float, tz: Float,
        scale: Float, rotX: Float, rotY: Float,
        r: Float, g: Float, b: Float, alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        ringMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawBirdShield() {
        val t = engine.elapsedTime
        val blink = if (engine.shieldTimeLeft < 3.5f) {
            0.35f + 0.65f * abs(sin(t * 14f))
        } else {
            1.0f
        }
        val pulse = 1.0f + sin(t * 4.5f) * 0.04f
        val cx = engine.frogPos.x
        val cy = engine.frogPos.y + 1.45f
        val cz = engine.frogPos.z
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        drawEmissiveSphere(cx, cy, cz, 2.05f * pulse, 0.25f, 0.90f, 1.0f, 0.16f * blink)
        drawEmissiveRing(cx, cy, cz, 2.12f * pulse, 62f, t * 145f, 0.35f, 0.96f, 1.0f, 0.72f * blink)
        drawEmissiveRing(cx, cy, cz, 2.05f * pulse, -58f, -t * 125f, 1.0f, 0.86f, 0.26f, 0.62f * blink)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawBatterPart(
        baseMat: FloatArray,
        partMat: FloatArray,
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f,
        rotY: Float = 0f,
        rotZ: Float = 0f
    ) {
        System.arraycopy(baseMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(partMat, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(partMat, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(partMat, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(partMat, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        mesh.draw(litShader.aPos, litShader.aNormal)
    }

    private fun drawRooftopSmashers() {
        val list = engine.world.smashers
        if (list.isEmpty()) return

        val baseMat = FloatArray(16)
        val upperMat = FloatArray(16)
        val armMat = FloatArray(16)
        val partMat = FloatArray(16)
        val t = engine.elapsedTime

        for (i in 0 until list.size) {
            val s = list[i]
            // Danger sweep ring while winding up or swinging
            if (s.isWindingUp || s.isSwinging) {
                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                val rAlpha = if (s.isSwinging) 0.95f else 0.45f + s.windupProgress * 0.50f
                val rScale = if (s.isSwinging) 4.1f else 2.4f + s.windupProgress * 1.4f
                drawEmissiveRing(s.x, s.y + 0.12f, s.z, rScale, 0f, t * 320f, 1.0f, 0.36f, 0.10f, rAlpha)
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            GLES20.glUseProgram(litShader.program)
            GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
            GLES20.glUniform1f(litShader.uAlpha, 1f)
            GLES20.glUniform1f(litShader.uPatternMode, 0f)
            GLES20.glUniform1f(litShader.uSpecStrength, 0.38f)
            GLES20.glUniform1f(litShader.uRimStrength, if (s.isWindingUp) 0.85f else if (s.isChasing) 0.55f else 0.35f)
            GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.48f, 0.24f)
            bindLitWeather()

            val stride = if (s.isChasing) sin(s.runCycle) else 0f
            val bobY = if (s.isChasing) abs(sin(s.runCycle)) * 0.14f else sin(t * 3.0f + s.id) * 0.03f
            val torsoTwist = when {
                s.isWindingUp -> -78f * s.windupProgress
                s.isSwinging -> MathUtil.lerp(-78f, 108f, s.swingProgress)
                s.isChasing -> stride * 12f
                else -> -18f + sin(t * 2.5f + s.id) * 5f
            }

            // Palette matching the stylized baseball batter reference
            val jerseyR = 0.95f; val jerseyG = 0.95f; val jerseyB = 0.97f
            val navyR = 0.13f; val navyG = 0.27f; val navyB = 0.66f
            val redR = 0.78f; val redG = 0.18f; val redB = 0.22f
            val skinR = 0.95f; val skinG = 0.69f; val skinB = 0.53f
            val hairR = 0.29f; val hairG = 0.17f; val hairB = 0.10f
            val hairHiR = 0.42f; val hairHiG = 0.26f; val hairHiB = 0.15f
            val woodR = 0.68f; val woodG = 0.46f; val woodB = 0.25f
            val woodDarkR = 0.48f; val woodDarkG = 0.30f; val woodDarkB = 0.15f

            Matrix.setIdentityM(baseMat, 0)
            Matrix.translateM(baseMat, 0, s.x, s.y + bobY, s.z)
            Matrix.rotateM(baseMat, 0, s.yawDeg, 0f, 1f, 0f)

            // Crisp white baseball pants with royal-blue side stripes & cleats (animated stride when chasing!)
            val legSwing = stride * 34f
            // Left leg
            System.arraycopy(baseMat, 0, armMat, 0, 16)
            Matrix.translateM(armMat, 0, -0.28f, 1.10f, 0f)
            Matrix.rotateM(armMat, 0, legSwing, 1f, 0f, 0f)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -0.46f, 0f, 0.36f, 0.96f, 0.36f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(armMat, partMat, boxMesh, -0.18f, -0.46f, 0f, 0.06f, 0.95f, 0.12f, navyR, navyG, navyB)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -0.96f, 0.10f, 0.34f, 0.24f, 0.52f, navyR, navyG, navyB)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -1.03f, 0.12f, 0.36f, 0.09f, 0.54f, jerseyR, jerseyG, jerseyB)

            // Right leg
            System.arraycopy(baseMat, 0, armMat, 0, 16)
            Matrix.translateM(armMat, 0, 0.28f, 1.10f, 0f)
            Matrix.rotateM(armMat, 0, -legSwing, 1f, 0f, 0f)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -0.46f, 0f, 0.36f, 0.96f, 0.36f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(armMat, partMat, boxMesh, 0.18f, -0.46f, 0f, 0.06f, 0.95f, 0.12f, navyR, navyG, navyB)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -0.96f, 0.10f, 0.34f, 0.24f, 0.52f, navyR, navyG, navyB)
            drawBatterPart(armMat, partMat, boxMesh, 0f, -1.03f, 0.12f, 0.36f, 0.09f, 0.54f, jerseyR, jerseyG, jerseyB)

            // Hips & Black Leather Belt with shiny Silver Buckle
            drawBatterPart(baseMat, partMat, boxMesh, 0f, 1.14f, 0f, 0.96f, 0.32f, 0.58f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(baseMat, partMat, boxMesh, 0f, 1.24f, 0f, 1.01f, 0.15f, 0.62f, 0.09f, 0.09f, 0.11f)
            drawBatterPart(baseMat, partMat, boxMesh, 0f, 1.24f, 0.32f, 0.24f, 0.17f, 0.06f, 0.80f, 0.83f, 0.88f)

            // Upper Torso pivots cleanly at the waist for dramatic windup & follow-through!
            System.arraycopy(baseMat, 0, upperMat, 0, 16)
            Matrix.translateM(upperMat, 0, 0f, 1.28f, 0f)
            Matrix.rotateM(upperMat, 0, torsoTwist, 0f, 1f, 0f)
            if (s.isChasing) Matrix.rotateM(upperMat, 0, 12f, 1f, 0f, 0f)

            // White Baseball Jersey torso + royal blue placket/piping + collar + chest script logo!
            drawBatterPart(upperMat, partMat, boxMesh, 0f, 0.58f, 0f, 1.08f, 1.12f, 0.60f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(upperMat, partMat, boxMesh, -0.06f, 0.58f, 0.31f, 0.05f, 1.10f, 0.04f, navyR, navyG, navyB)
            drawBatterPart(upperMat, partMat, boxMesh, 0.06f, 0.58f, 0.31f, 0.05f, 1.10f, 0.04f, navyR, navyG, navyB)
            // Chest emblem (navy backing with slanted crimson wordmark bar)
            drawBatterPart(upperMat, partMat, boxMesh, 0.04f, 0.74f, 0.315f, 0.68f, 0.22f, 0.05f, navyR, navyG, navyB, rotZ = -8f)
            drawBatterPart(upperMat, partMat, boxMesh, 0.04f, 0.74f, 0.325f, 0.60f, 0.13f, 0.04f, redR, redG, redB, rotZ = -8f)
            // Royal blue collar trim & neck
            drawBatterPart(upperMat, partMat, cylMesh, 0f, 1.16f, 0f, 0.28f, 0.14f, 0.28f, navyR, navyG, navyB)
            drawBatterPart(upperMat, partMat, cylMesh, 0f, 1.24f, 0f, 0.20f, 0.28f, 0.20f, skinR, skinG, skinB)

            // Stylized Head, Ears, Nose, Fierce Angled Eyebrows & Dark Eyes
            drawBatterPart(upperMat, partMat, sphereMesh, 0f, 1.66f, 0f, 0.45f, 0.49f, 0.43f, skinR, skinG, skinB)
            drawBatterPart(upperMat, partMat, sphereMesh, -0.44f, 1.64f, -0.02f, 0.12f, 0.15f, 0.10f, skinR, skinG, skinB)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.44f, 1.64f, -0.02f, 0.12f, 0.15f, 0.10f, skinR, skinG, skinB)
            drawBatterPart(upperMat, partMat, sphereMesh, 0f, 1.61f, 0.42f, 0.09f, 0.09f, 0.12f, 0.90f, 0.61f, 0.45f)
            // Eyes (sclera + dark iris)
            drawBatterPart(upperMat, partMat, sphereMesh, -0.17f, 1.69f, 0.36f, 0.10f, 0.10f, 0.06f, 0.96f, 0.96f, 0.98f)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.17f, 1.69f, 0.36f, 0.10f, 0.10f, 0.06f, 0.96f, 0.96f, 0.98f)
            drawBatterPart(upperMat, partMat, sphereMesh, -0.16f, 1.69f, 0.41f, 0.06f, 0.07f, 0.04f, 0.18f, 0.10f, 0.07f)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.16f, 1.69f, 0.41f, 0.06f, 0.07f, 0.04f, 0.18f, 0.10f, 0.07f)
            // Determined dark-brown angled brows (fierce scowl)
            drawBatterPart(upperMat, partMat, boxMesh, -0.17f, 1.81f, 0.39f, 0.24f, 0.065f, 0.08f, hairR, hairG, hairB, rotZ = -18f)
            drawBatterPart(upperMat, partMat, boxMesh, 0.17f, 1.81f, 0.39f, 0.24f, 0.065f, 0.08f, hairR, hairG, hairB, rotZ = 18f)
            // Firm smirk/mouth line
            drawBatterPart(upperMat, partMat, boxMesh, 0f, 1.45f, 0.38f, 0.22f, 0.035f, 0.05f, 0.62f, 0.34f, 0.26f)

            // Swept Thick Chestnut-Brown Hair (pompadour swoop matching reference — no cap!)
            drawBatterPart(upperMat, partMat, sphereMesh, 0f, 1.98f, -0.06f, 0.50f, 0.34f, 0.46f, hairR, hairG, hairB)
            drawBatterPart(upperMat, partMat, sphereMesh, -0.12f, 2.09f, 0.16f, 0.36f, 0.22f, 0.34f, hairHiR, hairHiG, hairHiB, rotZ = 16f)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.22f, 2.04f, 0.10f, 0.28f, 0.20f, 0.30f, hairR, hairG, hairB, rotZ = -18f)
            drawBatterPart(upperMat, partMat, sphereMesh, -0.38f, 1.78f, -0.04f, 0.18f, 0.32f, 0.34f, hairR, hairG, hairB)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.38f, 1.78f, -0.04f, 0.18f, 0.32f, 0.34f, hairR, hairG, hairB)
            drawBatterPart(upperMat, partMat, sphereMesh, 0f, 1.72f, -0.30f, 0.46f, 0.40f, 0.24f, hairR, hairG, hairB)

            // Short-sleeve shoulders with royal-blue sleeve cuffs
            drawBatterPart(upperMat, partMat, sphereMesh, -0.62f, 0.90f, 0f, 0.26f, 0.26f, 0.24f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(upperMat, partMat, sphereMesh, 0.62f, 0.90f, 0f, 0.26f, 0.26f, 0.24f, jerseyR, jerseyG, jerseyB)
            drawBatterPart(upperMat, partMat, cylMesh, -0.68f, 0.72f, 0.12f, 0.23f, 0.10f, 0.23f, navyR, navyG, navyB, rotX = 52f)
            drawBatterPart(upperMat, partMat, cylMesh, 0.68f, 0.72f, 0.12f, 0.23f, 0.10f, 0.23f, navyR, navyG, navyB, rotX = 52f)

            // Bare Peach Forearms gripping the Wooden Bat handle together in a ready-to-swing stance!
            val batPitch = when {
                s.isWindingUp -> -35f - s.windupProgress * 35f
                s.isSwinging -> MathUtil.lerp(-70f, 10f, s.swingProgress)
                else -> -38f
            }
            val batRoll = when {
                s.isWindingUp -> -42f - s.windupProgress * 28f
                s.isSwinging -> MathUtil.lerp(-70f, 68f, s.swingProgress)
                else -> -44f
            }
            System.arraycopy(upperMat, 0, armMat, 0, 16)
            Matrix.translateM(armMat, 0, 0.36f, 0.62f, 0.56f)
            // Left & right muscular forearms meeting cleanly at the taped grip
            drawBatterPart(upperMat, partMat, cylMesh, -0.20f, 0.68f, 0.38f, 0.16f, 0.96f, 0.16f, skinR, skinG, skinB, rotX = 68f, rotZ = -34f)
            drawBatterPart(upperMat, partMat, cylMesh, 0.52f, 0.68f, 0.38f, 0.17f, 0.66f, 0.17f, skinR, skinG, skinB, rotX = 66f, rotZ = 22f)
            // Two gripping hands wrapped on the bat handle
            drawBatterPart(armMat, partMat, sphereMesh, 0f, -0.02f, -0.02f, 0.16f, 0.16f, 0.16f, skinR, skinG, skinB)
            drawBatterPart(armMat, partMat, sphereMesh, -0.06f, 0.09f, 0.06f, 0.16f, 0.16f, 0.16f, skinR, skinG, skinB)

            // Weathered Brown Wooden Baseball Bat with Black Taped Grip & Knob (bat-only!)
            Matrix.rotateM(armMat, 0, batRoll, 0f, 0f, 1f)
            Matrix.rotateM(armMat, 0, batPitch, 1f, 0f, 0f)
            // Rounded knob at base of handle
            drawBatterPart(armMat, partMat, sphereMesh, 0f, -0.34f, 0f, 0.13f, 0.09f, 0.13f, woodDarkR, woodDarkG, woodDarkB)
            // Black taped handle grip
            drawBatterPart(armMat, partMat, cylMesh, 0f, 0.14f, 0f, 0.09f, 0.92f, 0.09f, 0.11f, 0.11f, 0.13f)
            // Tapered wooden neck -> thick weathered barrel
            drawBatterPart(armMat, partMat, cylMesh, 0f, 0.90f, 0f, 0.125f, 0.72f, 0.125f, woodR, woodG, woodB)
            drawBatterPart(armMat, partMat, cylMesh, 0f, 1.72f, 0f, 0.21f, 1.18f, 0.21f, woodR, woodG, woodB)
            drawBatterPart(armMat, partMat, sphereMesh, 0f, 2.30f, 0f, 0.21f, 0.13f, 0.21f, woodDarkR, woodDarkG, woodDarkB)
            // Subtle dark wood crack/scuff marks like the reference bat
            drawBatterPart(armMat, partMat, boxMesh, 0.17f, 1.62f, 0.08f, 0.08f, 0.26f, 0.06f, 0.22f, 0.13f, 0.07f, rotZ = 24f)
            drawBatterPart(armMat, partMat, boxMesh, 0.16f, 1.98f, -0.06f, 0.10f, 0.14f, 0.08f, 0.22f, 0.13f, 0.07f, rotX = 18f)
        }
    }

    private fun drawPaparazzi() {
        val list = engine.world.paparazzi
        if (list.isEmpty()) return

        val baseMat = FloatArray(16)
        val partMat = FloatArray(16)
        val t = engine.elapsedTime

        for (i in 0 until list.size) {
            val p = list[i]
            GLES20.glUseProgram(litShader.program)
            GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
            GLES20.glUniform1f(litShader.uAlpha, 1f)
            GLES20.glUniform1f(litShader.uPatternMode, 0f)
            GLES20.glUniform1f(litShader.uSpecStrength, 0.35f)
            GLES20.glUniform1f(litShader.uRimStrength, 0.48f)
            GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.86f, 0.52f)
            bindLitWeather()

            Matrix.setIdentityM(baseMat, 0)
            Matrix.translateM(baseMat, 0, p.x, p.y, p.z)
            Matrix.rotateM(baseMat, 0, p.yawDeg, 0f, 1f, 0f)

            // Trendy dark suit / vest paparazzi body
            drawBirdPart(baseMat, partMat, boxMesh, -0.24f, 0.58f, 0f, 0.28f, 1.05f, 0.28f, 0.14f, 0.14f, 0.18f)
            drawBirdPart(baseMat, partMat, boxMesh, 0.24f, 0.58f, 0f, 0.28f, 1.05f, 0.28f, 0.14f, 0.14f, 0.18f)
            drawBirdPart(baseMat, partMat, boxMesh, 0f, 1.56f, 0f, 0.88f, 1.12f, 0.52f, 0.22f, 0.18f, 0.26f)
            drawBirdPart(baseMat, partMat, sphereMesh, 0f, 2.48f, 0f, 0.36f, 0.36f, 0.36f, 0.88f, 0.68f, 0.52f)
            // Classic fedora hat
            drawBirdPart(baseMat, partMat, boxMesh, 0f, 2.74f, 0f, 0.92f, 0.10f, 0.92f, 0.12f, 0.12f, 0.16f)
            drawBirdPart(baseMat, partMat, boxMesh, 0f, 2.94f, 0f, 0.54f, 0.34f, 0.54f, 0.18f, 0.16f, 0.22f)
            // Chunky DSLR camera & lens held out in front!
            drawBirdPart(baseMat, partMat, boxMesh, 0f, 1.98f, 0.62f, 0.52f, 0.36f, 0.36f, 0.12f, 0.12f, 0.14f)
            drawBirdPart(baseMat, partMat, cylMesh, 0f, 1.98f, 0.95f, 0.16f, 0.42f, 0.16f, 0.36f, 0.38f, 0.42f, rotX = 90f)

            // Camera charging telegraph & bright white flash burst!
            if (p.chargeProgress > 0.05f || p.flashTimer > 0f) {
                val yawR = p.yawDeg * MathUtil.DEG_TO_RAD
                val lx = p.x + sin(yawR) * 1.18f
                val ly = p.y + 2.02f
                val lz = p.z + cos(yawR) * 1.18f
                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                if (p.flashTimer > 0f) {
                    val fScale = 2.6f + p.flashTimer * 5.0f
                    drawEmissiveSphere(lx, ly, lz, fScale * 0.42f, 1.0f, 1.0f, 0.96f, 0.98f)
                    drawGlowHalo(lx, ly, lz, fScale, 1.0f, 0.98f, 0.88f, 0.85f)
                } else {
                    val blink = 0.5f + 0.5f * sin(t * 28f)
                    drawEmissiveSphere(lx, ly, lz, 0.24f + p.chargeProgress * 0.22f, 1.0f, 0.32f, 0.28f, blink * 0.9f)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    private fun drawSnow() {
        val intensity = engine.snowIntensity.coerceIn(0f, 1f)
        val activeCount = (rainCount * intensity).toInt().coerceAtLeast(1)
        val t = engine.elapsedTime
        val centerX = engine.frogPos.x
        val centerY = engine.frogPos.y + 12f
        val centerZ = engine.frogPos.z

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        for (i in 0 until activeCount) {
            val fallSpan = 32f
            val speed = 4.2f + (i % 5) * 0.9f
            val yOffset = ((rainY[i] - t * speed) % fallSpan + fallSpan) % fallSpan - fallSpan * 0.45f
            val xSway = sin(t * 1.4f + i * 0.7f) * 1.8f
            val zSway = cos(t * 1.1f + i * 0.5f) * 1.5f
            drawEmissiveSphere(
                centerX + rainX[i] + xSway,
                centerY + yOffset,
                centerZ + rainZ[i] + zSway,
                0.14f + (i % 3) * 0.05f,
                0.94f, 0.97f, 1.0f,
                0.68f * intensity
            )
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawActiveLightningStrike() {
        val ls = engine.lightningStrike
        val t = engine.elapsedTime
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        if (ls.warningTimer > 0f) {
            // Crisp crackling rooftop warning circle before the bolt slams down!
            val p = (1f - (ls.warningTimer / ls.warningDuration)).coerceIn(0f, 1f)
            val ringScale = MathUtil.lerp(5.2f, 2.5f, p)
            drawEmissiveRing(ls.x, ls.y + 0.14f, ls.z, ringScale, 0f, t * 280f, 0.52f, 0.92f, 1.0f, 0.55f + p * 0.42f)
            drawGlowHalo(ls.x, ls.y + 0.12f, ls.z, 3.6f, 0.42f, 0.86f, 1.0f, 0.30f + p * 0.35f)
        }
        if (ls.boltTimer > 0f) {
            val a = (ls.boltTimer / 0.45f).coerceIn(0f, 1f)
            for (seg in 0 until 6) {
                val y = ls.y + 6f + seg * 12f
                val jx = if (seg == 0) 0f else sin(t * 45f + seg * 3.1f) * 2.2f
                val jz = if (seg == 0) 0f else cos(t * 42f + seg * 2.7f) * 2.2f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ls.x + jx, y, ls.z + jz)
                Matrix.scaleM(modelMatrix, 0, 0.72f + a * 0.45f, 14f, 0.72f + a * 0.45f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform3f(emissiveShader.uColor, 0.76f, 0.96f, 1.0f)
                GLES20.glUniform1f(emissiveShader.uAlpha, a)
                GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
                boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
            }
            drawGlowHalo(ls.x, ls.y + 0.35f, ls.z, 6.2f * a + 2.0f, 0.65f, 0.94f, 1.0f, 0.92f * a)
        }

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }
}
