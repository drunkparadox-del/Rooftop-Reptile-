package com.example.game

import android.content.Context
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameEngine(
    context: Context,
    val soundEngine: SoundEngine,
    private val onHaptic: (strong: Boolean) -> Unit
) {
    private val prefs = context.getSharedPreferences("croak_rush_prefs", Context.MODE_PRIVATE)
    val world = CityWorld()
    val input = InputState()

    // Core state
    var phase: GamePhase = GamePhase.TITLE
        private set
    var gameOverReason: GameOverReason = GameOverReason.NONE
        private set

    var elapsedTime: Float = 0f
        private set
    var timeLeft: Float = START_TIME
        private set
    private var lastTickSecond: Int = 10
    var timeBonusFlash: Float = 0f
        private set
    var fovKick: Float = 0f
        private set
    var screenShake: Float = 0f
        private set

    // Score & Upgrades
    var fliesCaught: Int = 0
        private set
    var bestFlies: Int = prefs.getInt("best_flies", 0)
        private set
    var isNewBest: Boolean = false
        private set
    var combo: Int = 0
        private set
    var bestCombo: Int = 0
        private set
    var comboTimer: Float = 0f
        private set

    // World & Wardrobe Economy
    var worldTheme: WorldTheme = run {
        val saved = prefs.getString("world_theme", WorldTheme.JAPAN.id)
        WorldTheme.entries.firstOrNull { it.id == saved } ?: WorldTheme.JAPAN
    }
        private set
    @Volatile private var pendingWorldTheme: WorldTheme? = null

    var totalCoins: Int = prefs.getInt("total_coins", 0)
        private set
    var lastRunCoins: Int = 0
        private set
    var trickCoinsThisRun: Int = 0
        private set
    var totalFliesEver: Int = maxOf(prefs.getInt("total_flies_ever", 0), bestFlies)
        private set
    var selectedReptile: ReptileCharacter = run {
        val savedId = prefs.getString("selected_reptile", ReptileCharacter.TREE_FROG.id)
        val candidate = ReptileCharacter.entries.firstOrNull { it.id == savedId } ?: ReptileCharacter.TREE_FROG
        if (totalFliesEver >= candidate.unlockAtFlies) candidate else ReptileCharacter.TREE_FROG
    }
        private set
    var unlockedGear: Set<String> = loadUnlockedGear()
        private set
    var loadout: Loadout = Loadout(
        outfitId = prefs.getString("outfit_id", "vest_orange") ?: "vest_orange",
        shortsId = prefs.getString("shorts_id", "shorts_none") ?: "shorts_none",
        hatId = prefs.getString("hat_id", "hat_none") ?: "hat_none",
        glovesId = prefs.getString("gloves_id", "gloves_none") ?: "gloves_none",
        shoesId = prefs.getString("shoes_id", "shoes_none") ?: "shoes_none"
    )
        private set

    var jumpLevel: Int = 1
        private set
    var speedLevel: Int = 1
        private set
    var grappleLevel: Int = 1
        private set
    var wallRunLevel: Int = 1
        private set
    var rocketBootsStacks: Int = 0
        private set
    var shieldTimeLeft: Float = 0f
        private set
    var shieldCharges: Int = 0
        private set
    var airJumpsLeft: Int = 1
        private set
    var upgradeChoices: List<UpgradeType> = listOf(
        UpgradeType.STRONGER_JUMP,
        UpgradeType.FASTER_MOVEMENT,
        UpgradeType.FARTHER_GRAPPLE
    )
        private set
    @Volatile var selectedUpgradeIndex: Int = 1

    // Floating HUD toast
    private var calloutSeq = 1L
    var lastCallout: FloatingCallout? = null
        private set
    private var calloutTimer = 0f

    // Frog Transform & Physics
    val frogPos = Vec3(0f, 26f, 0f)
    val frogVel = Vec3(0f, 0f, 0f)
    var frogYawDeg: Float = 180f // faces -Z toward skyline initially
        private set
    var isGrounded: Boolean = true
        private set
    var groundY: Float = 26f
        private set
    var currentBuildingId: Int = 1
        private set
    var coyoteTimer: Float = 0f
        private set
    var jumpBufferTimer: Float = 0f
        private set
    var doubleJumpReady: Boolean = true
        private set

    // Wall Parkour state (Wall Climb, Wall Run, Wall Slide & Wall Jump!)
    var isOnWall: Boolean = false
        private set
    var wallMode: WallMode = WallMode.NONE
        private set
    var wallNormalX: Float = 0f
        private set
    var wallNormalZ: Float = 0f
        private set
    var wallBuildingId: Int = -1
        private set
    var wallGraceTimer: Float = 0f
        private set
    var wallJumpCooldown: Float = 0f
        private set
    var wallEnergy: Float = MAX_WALL_ENERGY
        private set
    private var lastWallDustTime: Float = 0f

    // Frog Procedural Animation
    var runCycle: Float = 0f
        private set
    var squashY: Float = 1f
        private set
    var bodyLean: Float = 0f
        private set
    var bodyBank: Float = 0f
        private set
    var airFlipAngle: Float = 0f
        private set
    var airFlipTotalAngle: Float = 360f
        private set
    var airFlipSpeed: Float = 920f
        private set
    var activeTrick: AirTrick = AirTrick.FRONT_FLIP
        private set
    private var trickChainCount: Int = 0
    private var lastTrickOrdinal: Int = -1
    private var pendingTrickName: String? = null
    private var pendingTrickCoins: Int = 0
    var mouthOpen: Float = 0f
        private set
    var idleBreathPhase: Float = 0f
        private set
    var landingPoseTimer: Float = 0f
        private set
    private var scarfWave: Float = 0f
    fun getScarfWave(): Float = scarfWave

    // Third-person Camera
    var camYawDeg: Float = 0f // 0 looks toward -Z
        private set
    var camPitchDeg: Float = 16f
        private set
    val camPos = Vec3(0f, 34f, 16f)
    val camTarget = Vec3(0f, 28f, 0f)
    private var titleOrbitAngle: Float = 22f

    // Single Active Fly Target
    val fly = FlyTarget()

    // Frog Ragdoll Physics (activated at Game Over)
    val ragdoll = FrogRagdoll()

    // Tongue Grapple System
    var bestAnchor: GrappleAnchor? = null
        private set
    var isTongueActive: Boolean = false
        private set
    var tongueLatched: Boolean = false
        private set
    var tongueProgress: Float = 0f // 0..1 shoot-out extension
        private set
    var tongueTimer: Float = 0f
        private set
    var activeAnchorPos = Vec3()
    var activeAnchorType: AnchorType = AnchorType.PYLON
        private set
    private var activeAnchorBuildingId: Int = -1
    var tongueTipPos = Vec3()
    val mouthWorldPos = Vec3()
    var grapplePitchDeg: Float = 0f
        private set
    private var lastDynamicLedgeAnchor = GrappleAnchor(9999, 0f, 0f, 0f, AnchorType.LEDGE, -1)

    // Progressive city spread & difficulty scaling
    var upgradeTier: Int = 0
        private set
    var citySpread: Float = 1.0f
        private set
    private var targetCitySpread: Float = 1.0f

    // Diving predator birds (frog-eating skyline obstacles!)
    val birds = ArrayList<PredatorBird>(6)
    private var nextBirdId = 1
    private var birdAttackCooldown: Float = 5.0f
    var birdDangerLevel: Float = 0f
        private set

    // Dynamic weather cycle: SUNNY -> CLOUDY -> RAIN -> SNOW -> STORM
    var weatherType: WeatherType = WeatherType.SUNNY
        private set
    private var weatherTimer: Float = 0f
    var overcast: Float = 0f
        private set
    var fogDensity: Float = 0f
        private set
    var rainIntensity: Float = 0f
        private set
    var snowIntensity: Float = 0f
        private set
    var lightningFlash: Float = 0f
        private set
    private var lightningCooldown: Float = 4.5f
    val lightningStrike = LightningStrike()
    private var lightningStrikeCooldown: Float = 6.5f
    var cameraFlashBlind: Float = 0f
        private set
    var shockFlash: Float = 0f
        private set
    private var knockbackTimer: Float = 0f
    var fogColorR: Float = 0.16f
        private set
    var fogColorG: Float = 0.14f
        private set
    var fogColorB: Float = 0.30f
        private set

    // Burst particles pool (zero GC during gameplay)
    val particles = Array(MAX_PARTICLES) { BurstParticle() }
    private var particleCursor = 0

    // Snapshot callback throttling
    private val rng = Random(991)
    @Volatile var snapshot: HudSnapshot = HudSnapshot(bestFlies = bestFlies)
        private set
    private var snapshotTimer = 0f

    init {
        world.rebuildForTheme(worldTheme)
        resetWorldPoseForTitle()
        spawnNextFly(initial = true)
        pushSnapshot()
    }

    private fun loadUnlockedGear(): Set<String> {
        val defaults = GearCatalog.defaultIds()
        val saved = prefs.getStringSet("unlocked_gear", null)
        return if (saved.isNullOrEmpty()) defaults else (saved + defaults)
    }

    private fun saveGearPrefs() {
        prefs.edit()
            .putInt("total_coins", totalCoins)
            .putStringSet("unlocked_gear", unlockedGear)
            .putString("outfit_id", loadout.outfitId)
            .putString("shorts_id", loadout.shortsId)
            .putString("hat_id", loadout.hatId)
            .putString("gloves_id", loadout.glovesId)
            .putString("shoes_id", loadout.shoesId)
            .apply()
    }

    fun selectWorld(theme: WorldTheme) {
        if (worldTheme == theme && pendingWorldTheme == null) return
        worldTheme = theme
        prefs.edit().putString("world_theme", theme.id).apply()
        pendingWorldTheme = theme
        soundEngine.playTick()
        pushSnapshot()
    }

    fun buyOrEquipGear(item: GearItem): Boolean {
        val owned = unlockedGear.contains(item.id)
        if (!owned) {
            if (totalCoins < item.cost) return false
            totalCoins -= item.cost
            unlockedGear = unlockedGear + item.id
            soundEngine.playUpgradePick()
            onHaptic(true)
        } else {
            soundEngine.playTick()
        }
        loadout = when (item.category) {
            GearCategory.OUTFIT -> loadout.copy(outfitId = item.id)
            GearCategory.SHORTS -> loadout.copy(shortsId = item.id)
            GearCategory.HAT -> loadout.copy(hatId = item.id)
            GearCategory.GLOVES -> loadout.copy(glovesId = item.id)
            GearCategory.SHOES -> loadout.copy(shoesId = item.id)
        }
        saveGearPrefs()
        pushSnapshot()
        return true
    }

    fun selectReptile(reptile: ReptileCharacter): Boolean {
        if (totalFliesEver < reptile.unlockAtFlies) return false
        if (selectedReptile == reptile) return true
        selectedReptile = reptile
        prefs.edit().putString("selected_reptile", reptile.id).apply()
        soundEngine.playUpgradePick()
        onHaptic(false)
        pushSnapshot()
        return true
    }

    companion object {
        const val START_TIME = 30.0f
        const val MAX_TIME = 60.0f
        const val GRAVITY = 38.0f
        const val FROG_RADIUS = 0.65f
        const val MAX_PARTICLES = 64
        const val WEATHER_PHASE_DURATION = 22.0f
        const val MAX_WALL_ENERGY = 2.4f
        const val MAX_SHIELD_TIME = 24.0f
    }

    fun getMaxAirJumps(): Int = 1 + rocketBootsStacks
    fun getMaxWallEnergy(): Float = MAX_WALL_ENERGY + (wallRunLevel - 1) * 0.65f
    fun getMoveSpeed(): Float = 14.2f * (1f + 0.18f * (speedLevel - 1))
    fun getJumpImpulse(): Float = 16.0f * (1f + 0.18f * (jumpLevel - 1))
    fun getDoubleJumpImpulse(): Float = 14.8f * (1f + 0.18f * (jumpLevel - 1))
    fun getGrappleRange(): Float = 31.0f * (1f + 0.25f * (grappleLevel - 1))
    fun getGrapplePullSpeed(): Float = 35.0f * (1f + 0.15f * (grappleLevel - 1))
    private fun getEffectiveGravity(): Float = GRAVITY * worldTheme.gravityScale

    private fun resetWorldPoseForTitle() {
        val startB = world.playableBuildings.firstOrNull { it.centerX == 0f && it.centerZ == 0f }
            ?: world.playableBuildings.first()
        currentBuildingId = startB.id
        frogPos.set(startB.centerX, startB.height, startB.centerZ)
        groundY = startB.height
        frogVel.set(0f, 0f, 0f)
        frogYawDeg = 165f
        camYawDeg = 0f
        camPitchDeg = 16f
        isGrounded = true
        isOnWall = false
        wallMode = WallMode.NONE
        wallGraceTimer = 0f
        wallJumpCooldown = 0f
        wallEnergy = getMaxWallEnergy()
        doubleJumpReady = true
        isTongueActive = false
        tongueLatched = false
        mouthOpen = 0f
        squashY = 1f
        bodyLean = 0f
        bodyBank = 0f
        airFlipAngle = 0f
        airFlipTotalAngle = 360f
        airFlipSpeed = 920f
        activeTrick = AirTrick.FRONT_FLIP
        trickChainCount = 0
        pendingTrickName = null
        pendingTrickCoins = 0
        grapplePitchDeg = 0f
        cameraFlashBlind = 0f
        shockFlash = 0f
        knockbackTimer = 0f
        landingPoseTimer = 0f
        lightningStrike.active = false
        mouthWorldPos.set(frogPos.x, frogPos.y + 2.38f, frogPos.z + 0.55f)
        ragdoll.reset()
    }

    fun startNewRun() {
        val pending = pendingWorldTheme
        if (pending != null) {
            pendingWorldTheme = null
            world.rebuildForTheme(pending)
        }
        upgradeTier = 0
        citySpread = 1.0f
        targetCitySpread = 1.0f
        world.applyCitySpread(1.0f)
        birds.clear()
        birdDangerLevel = 0f
        birdAttackCooldown = 4.8f
        lightningStrike.active = false
        lightningStrikeCooldown = 6.5f
        cameraFlashBlind = 0f
        shockFlash = 0f
        wallRunLevel = 1

        resetWorldPoseForTitle()
        fliesCaught = 0
        combo = 0
        bestCombo = 0
        comboTimer = 0f
        trickCoinsThisRun = 0
        lastRunCoins = 0
        isNewBest = false
        jumpLevel = 1
        speedLevel = 1
        grappleLevel = 1
        rocketBootsStacks = 0
        shieldTimeLeft = 0f
        shieldCharges = 0
        airJumpsLeft = 1
        upgradeChoices = listOf(
            UpgradeType.STRONGER_JUMP,
            UpgradeType.FASTER_MOVEMENT,
            UpgradeType.FARTHER_GRAPPLE
        )
        selectedUpgradeIndex = 1
        timeLeft = START_TIME
        lastTickSecond = 10
        timeBonusFlash = 0f
        fovKick = 0f
        screenShake = 0f
        gameOverReason = GameOverReason.NONE
        lastCallout = null
        calloutTimer = 0f
        for (p in particles) p.active = false
        input.clearQueued()
        spawnNextFly(initial = true)
        // Spawn 1 circling scout hawk at the start (gives a short grace period before diving!)
        spawnBird(initialGrace = 6.5f)
        // Orient camera smoothly toward the first fly so player immediately sees the objective
        val dx = fly.x - frogPos.x
        val dz = fly.z - frogPos.z
        val yawToFly = atan2(dx, -dz) * MathUtil.RAD_TO_DEG
        camYawDeg = yawToFly
        frogYawDeg = atan2(dx, dz) * MathUtil.RAD_TO_DEG
        phase = GamePhase.PLAYING
        soundEngine.playJump()
        onHaptic(false)
        pushSnapshot()
    }

    fun togglePause() {
        when (phase) {
            GamePhase.PLAYING -> {
                phase = GamePhase.PAUSED
                pushSnapshot()
            }
            GamePhase.PAUSED -> {
                phase = GamePhase.PLAYING
                input.clearQueued()
                pushSnapshot()
            }
            else -> Unit
        }
    }

    fun toggleMute() {
        soundEngine.muted = !soundEngine.muted
        pushSnapshot()
    }

    fun returnToTitle() {
        birds.clear()
        birdDangerLevel = 0f
        lightningStrike.active = false
        cameraFlashBlind = 0f
        shockFlash = 0f
        knockbackTimer = 0f
        wallRunLevel = 1
        citySpread = 1.0f
        targetCitySpread = 1.0f
        world.applyCitySpread(1.0f)
        for (i in 0 until world.smashers.size) {
            val s = world.smashers[i]
            s.isWindingUp = false
            s.isSwinging = false
            s.isChasing = false
            s.windupProgress = 0f
            s.swingProgress = 0f
            s.cooldown = 0f
            s.hitThisSwing = false
        }
        for (i in 0 until world.paparazzi.size) {
            val p = world.paparazzi[i]
            p.chargeProgress = 0f
            p.flashTimer = 0f
            p.cooldown = 2.0f
        }
        lastCallout = null
        calloutTimer = 0f
        input.clearAll()
        resetWorldPoseForTitle()
        spawnNextFly(initial = true)
        phase = GamePhase.TITLE
        soundEngine.playTick()
        pushSnapshot()
    }

    fun moveUpgradeSelection(delta: Int) {
        if (phase != GamePhase.UPGRADE_CHOICE) return
        selectedUpgradeIndex = (selectedUpgradeIndex + delta + 3) % 3
        soundEngine.playTick()
        pushSnapshot()
    }

    fun applyUpgradeByIndex(index: Int) {
        val idx = index.coerceIn(0, (upgradeChoices.size - 1).coerceAtLeast(0))
        val type = upgradeChoices.getOrElse(idx) { UpgradeType.STRONGER_JUMP }
        applyUpgrade(type)
    }

    fun applyUpgrade(type: UpgradeType) {
        if (phase != GamePhase.UPGRADE_CHOICE) return
        upgradeTier++
        // Slowed city gap expansion by >30% (0.075f per tier vs 0.11f, capped at 1.65f vs 1.88f)
        targetCitySpread = (1.0f + upgradeTier * 0.075f).coerceAtMost(1.65f)
        // Add another predator bird gradually up to 5 hawks
        if (birds.size < 5) {
            spawnBird(initialGrace = 4.2f + birds.size * 1.8f)
        }
        val spreadPct = ((targetCitySpread - 1f) * 100f).toInt()
        when (type) {
            UpgradeType.STRONGER_JUMP -> {
                jumpLevel++
                showCallout("MEGA LEAP LV.$jumpLevel • GAPS +$spreadPct%", 2)
                spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 20, 0.25f, 1.0f, 0.45f)
            }
            UpgradeType.FASTER_MOVEMENT -> {
                speedLevel++
                showCallout("TURBO HOP LV.$speedLevel • GAPS +$spreadPct%", 0)
                spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 20, 1.0f, 0.85f, 0.15f)
            }
            UpgradeType.FARTHER_GRAPPLE -> {
                grappleLevel++
                showCallout("LONG TONGUE LV.$grappleLevel • GAPS +$spreadPct%", 1)
                spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 20, 1.0f, 0.30f, 0.56f)
            }
            UpgradeType.WALL_RUNNER -> {
                wallRunLevel++
                wallEnergy = getMaxWallEnergy()
                showCallout("WALL RUNNER LV.$wallRunLevel • GAPS +$spreadPct%", 3)
                spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 22, 0.28f, 0.96f, 0.85f)
            }
            UpgradeType.ROCKET_BOOTS -> {
                rocketBootsStacks++
                airJumpsLeft = getMaxAirJumps()
                doubleJumpReady = true
                showCallout("ROCKET BOOTS x$rocketBootsStacks • +1 AIR JUMP!", 3)
                spawnBurst(frogPos.x, frogPos.y + 0.5f, frogPos.z, 24, 1.0f, 0.55f, 0.16f)
            }
            UpgradeType.BIRD_SHIELD -> {
                shieldTimeLeft = (shieldTimeLeft + 18f).coerceAtMost(MAX_SHIELD_TIME)
                shieldCharges = (shieldCharges + 1).coerceAtMost(3)
                showCallout("HAWK SHIELD ACTIVE ($shieldCharges HIT)!", 3)
                spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 24, 0.28f, 0.90f, 1.0f)
            }
        }
        soundEngine.playUpgradePick()
        soundEngine.playCityShift()
        onHaptic(true)
        screenShake = 0.7f
        fovKick = 9f
        input.clearQueued()
        // Spawn next fly now after upgrade selection
        spawnNextFly(initial = false)
        phase = GamePhase.PLAYING
        pushSnapshot()
    }

    private fun spawnNextFly(initial: Boolean) {
        val targetB = if (initial) {
            // Always place the very first fly on a dramatic nearby rooftop in front of the frog
            world.playableBuildings.firstOrNull {
                it.id != currentBuildingId &&
                    it.centerZ < -12f && it.centerZ > -34f &&
                    abs(it.centerX) < 18f
            } ?: world.pickNextFlyBuilding(currentBuildingId, frogPos.x, frogPos.z, 0)
        } else {
            world.pickNextFlyBuilding(currentBuildingId, frogPos.x, frogPos.z, fliesCaught)
        }
        val offsetX = if (initial) 0f else (rng.nextFloat() - 0.5f) * (targetB.halfW * 0.7f)
        val offsetZ = if (initial) 0f else (rng.nextFloat() - 0.5f) * (targetB.halfD * 0.7f)
        fly.buildingId = targetB.id
        fly.x = targetB.centerX + offsetX
        fly.z = targetB.centerZ + offsetZ
        fly.baseY = targetB.height + 2.8f + (if (initial) 0.4f else rng.nextFloat() * 2.2f)
        fly.y = fly.baseY
        fly.spawnTime = elapsedTime
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.045f)
        elapsedTime += dt
        idleBreathPhase += dt * 3.1f
        scarfWave += dt * 8.5f

        // Apply any queued world change safely on the GL thread
        val nextTheme = pendingWorldTheme
        if (nextTheme != null) {
            pendingWorldTheme = null
            world.rebuildForTheme(nextTheme)
            resetWorldPoseForTitle()
            spawnNextFly(initial = true)
            pushSnapshot()
        }

        // City & weather stay alive even on Title / Upgrade / GameOver screens!
        world.updateTrafficAndMotes(dt, elapsedTime)
        updateWeather(dt)
        updateParticles(dt)

        // Fly gently hovers and orbits slightly
        fly.hoverTime += dt
        fly.y = fly.baseY + sin(fly.hoverTime * 4.2f) * 0.55f

        if (timeBonusFlash > 0f) timeBonusFlash = (timeBonusFlash - dt * 1.8f).coerceAtLeast(0f)
        if (cameraFlashBlind > 0f) cameraFlashBlind = (cameraFlashBlind - dt * 0.42f).coerceAtLeast(0f)
        if (shockFlash > 0f) shockFlash = (shockFlash - dt * 1.9f).coerceAtLeast(0f)
        if (calloutTimer > 0f) {
            calloutTimer -= dt
            if (calloutTimer <= 0f) lastCallout = null
        }
        fovKick = MathUtil.smoothDamp(fovKick, 0f, 6.5f, dt)
        screenShake = MathUtil.smoothDamp(screenShake, 0f, 10f, dt)

        when (phase) {
            GamePhase.TITLE -> {
                titleOrbitAngle += dt * 11.5f
                val rad = titleOrbitAngle * MathUtil.DEG_TO_RAD
                camPos.set(
                    frogPos.x + sin(rad) * 14.5f,
                    frogPos.y + 7.2f + sin(elapsedTime * 0.5f) * 0.9f,
                    frogPos.z + cos(rad) * 14.5f
                )
                camTarget.set(frogPos.x, frogPos.y + 2.3f, frogPos.z)
                squashY = 1f + sin(idleBreathPhase) * 0.035f
                input.clearQueued()
            }
            GamePhase.PAUSED, GamePhase.UPGRADE_CHOICE -> {
                // Keep frog breathing & camera gentle
                squashY = 1f + sin(idleBreathPhase) * 0.03f
                input.clearQueued()
            }
            GamePhase.GAME_OVER -> {
                // Simulate articulated ragdoll tumbling, bouncing & flopping onto roof/street!
                ragdoll.update(dt, world)
                if (ragdoll.active) {
                    frogPos.set(
                        ragdoll.comPos.x,
                        (ragdoll.comPos.y - FrogRagdoll.COM_OFFSET_Y).coerceAtLeast(ragdoll.groundY - 1.0f),
                        ragdoll.comPos.z
                    )
                    groundY = ragdoll.groundY
                    if (ragdoll.lastImpactSpeed > 5.5f) {
                        val bCount = (ragdoll.lastImpactSpeed * 0.6f).toInt().coerceIn(5, 16)
                        spawnBurst(ragdoll.lastImpactX, ragdoll.lastImpactY, ragdoll.lastImpactZ, bCount, 0.78f, 0.86f, 0.96f)
                        screenShake = maxOf(screenShake, (ragdoll.lastImpactSpeed * 0.03f).coerceAtMost(0.55f))
                        if (ragdoll.lastImpactSpeed > 12f) {
                            onHaptic(false)
                        }
                    }
                }
                titleOrbitAngle += dt * 18f
                val rad = titleOrbitAngle * MathUtil.DEG_TO_RAD
                val focusX = if (ragdoll.active) ragdoll.comPos.x else frogPos.x
                val focusY = if (ragdoll.active) ragdoll.comPos.y else (frogPos.y + 2f)
                val focusZ = if (ragdoll.active) ragdoll.comPos.z else frogPos.z
                camPos.set(
                    focusX + sin(rad) * 11.5f,
                    (focusY + 5.2f).coerceAtLeast(ragdoll.groundY + 4.0f),
                    focusZ + cos(rad) * 11.5f
                )
                camTarget.set(focusX, (focusY + 0.25f).coerceAtLeast(ragdoll.groundY + 0.75f), focusZ)
                input.clearQueued()
            }
            GamePhase.PLAYING -> {
                updatePlaying(dt)
            }
        }

        snapshotTimer += dt
        if (snapshotTimer >= 0.032f) {
            snapshotTimer = 0f
            pushSnapshot()
        }
    }

    private fun updatePlaying(dt: Float) {
        // Countdown timer (Crazy Taxi rush!)
        timeLeft -= dt
        if (timeLeft <= 7.0f && timeLeft > 0f) {
            val sec = timeLeft.toInt()
            if (sec < lastTickSecond) {
                lastTickSecond = sec
                soundEngine.playTick()
            }
        } else if (timeLeft > 7.0f) {
            lastTickSecond = 8
        }
        if (timeLeft <= 0f) {
            timeLeft = 0f
            triggerGameOver(GameOverReason.TIME_UP)
            return
        }

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) combo = 0
        }
        if (shieldTimeLeft > 0f) {
            shieldTimeLeft = (shieldTimeLeft - dt).coerceAtLeast(0f)
            if (shieldTimeLeft <= 0f) shieldCharges = 0
        }

        // Smoothly widen city building gaps after each upgrade (gentler pace!)
        if (abs(citySpread - targetCitySpread) > 0.001f) {
            val curB = world.getBuildingById(currentBuildingId)
            val prevCurX = curB?.centerX ?: 0f
            val prevCurZ = curB?.centerZ ?: 0f
            val flyB = world.getBuildingById(fly.buildingId)
            val prevFlyX = flyB?.centerX ?: 0f
            val prevFlyZ = flyB?.centerZ ?: 0f

            citySpread = MathUtil.smoothDamp(citySpread, targetCitySpread, 1.25f, dt)
            world.applyCitySpread(citySpread)

            // Carry frog & active fly smoothly with their parent rooftops
            if (isGrounded && curB != null) {
                frogPos.x += (curB.centerX - prevCurX)
                frogPos.z += (curB.centerZ - prevCurZ)
            }
            if (flyB != null) {
                fly.x += (flyB.centerX - prevFlyX)
                fly.z += (flyB.centerZ - prevFlyZ)
            }
        }

        // Update diving predator birds, rooftop smashers, Hollywood paparazzi & storm lightning!
        if (updateBirds(dt)) return
        updateSmashers(dt)
        updatePaparazzi(dt)
        updateLightningStrike(dt)

        // Camera orbit input (Touch drag + Right analog stick + Keyboard J/L)
        val lookYawDelta = input.touchCamDeltaYaw +
            input.padLookX * 155f * dt +
            (if (input.keyCamRight) 125f * dt else 0f) -
            (if (input.keyCamLeft) 125f * dt else 0f)
        val lookPitchDelta = input.touchCamDeltaPitch + input.padLookY * 85f * dt
        camYawDeg = MathUtil.normalizeAngleDeg(camYawDeg + lookYawDelta)
        camPitchDeg = MathUtil.clamp(camPitchDeg + lookPitchDelta, -18f, 52f)

        // Merged move input (Touch stick + Gamepad left stick / D-pad + Keyboard WASD)
        var moveX = input.touchMoveX + input.padMoveX
        var moveY = input.touchMoveY + input.padMoveY
        if (input.keyA) moveX -= 1f
        if (input.keyD) moveX += 1f
        if (input.keyW) moveY -= 1f
        if (input.keyS) moveY += 1f
        val moveLen = sqrt(moveX * moveX + moveY * moveY)
        if (moveLen > 1f) {
            moveX /= moveLen
            moveY /= moveLen
        }

        // Camera-relative horizontal movement directions
        val yawRad = camYawDeg * MathUtil.DEG_TO_RAD
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)
        val wishX = fwdX * (-moveY) + rightX * moveX
        val wishZ = fwdZ * (-moveY) + rightZ * moveX
        val wishMag = sqrt(wishX * wishX + wishZ * wishZ)

        // Queue jump/grapple actions and clear one-shot triggers
        if (input.touchJumpQueued || input.padJumpQueued) {
            jumpBufferTimer = 0.14f
        }
        val grapplePressed = input.touchGrappleQueued || input.padGrappleQueued
        input.clearQueued()

        // Find best grapple target in front of frog/camera
        bestAnchor = findBestGrappleAnchor(fwdX, fwdZ)

        // Fire tongue grapple!
        if (grapplePressed && !isTongueActive) {
            val target = bestAnchor
            if (target != null) {
                isTongueActive = true
                tongueLatched = false
                tongueProgress = 0.08f
                tongueTimer = 0f
                activeAnchorPos.set(target.x, target.y, target.z)
                activeAnchorType = target.type
                activeAnchorBuildingId = target.buildingId
                soundEngine.playTongue()
                onHaptic(false)
                mouthOpen = 1f
                fovKick = 5.5f
            }
        }

        // Update active tongue grapple
        if (isTongueActive) {
            updateTongueGrapple(dt, jumpBufferTimer > 0f)
        } else {
            grapplePitchDeg = MathUtil.smoothDamp(grapplePitchDeg, 0f, 10f, dt)
            // Tick wall timers
            if (wallJumpCooldown > 0f) wallJumpCooldown = (wallJumpCooldown - dt).coerceAtLeast(0f)
            if (isOnWall) {
                wallGraceTimer = 0.16f
                airJumpsLeft = getMaxAirJumps()
                doubleJumpReady = true
            } else {
                wallGraceTimer = (wallGraceTimer - dt).coerceAtLeast(0f)
            }

            if (knockbackTimer > 0f) {
                knockbackTimer = (knockbackTimer - dt).coerceAtLeast(0f)
                if (isGrounded) knockbackTimer = 0f
            }

            // Normal responsive parkour movement (preserve huge bat knockback arc while flying!)
            if (!isOnWall) {
                val targetSpeed = getMoveSpeed() * wishMag
                val targetVx = if (wishMag > 0.05f) (wishX / wishMag) * targetSpeed else 0f
                val targetVz = if (wishMag > 0.05f) (wishZ / wishMag) * targetSpeed else 0f
                val accel = when {
                    knockbackTimer > 0f -> 0.16f
                    isGrounded -> 14.5f
                    wallJumpCooldown > 0f -> 4.0f
                    else -> 7.2f + (speedLevel - 1) * 1.1f
                }
                frogVel.x = MathUtil.smoothDamp(frogVel.x, targetVx, accel, dt)
                frogVel.z = MathUtil.smoothDamp(frogVel.z, targetVz, accel, dt)
            }

            // Jump buffering & Coyote time
            if (isGrounded) {
                coyoteTimer = 0.13f
                airJumpsLeft = getMaxAirJumps()
                doubleJumpReady = true
                wallEnergy = getMaxWallEnergy()
                isOnWall = false
                wallMode = WallMode.NONE
            } else {
                coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)
            }

            if (jumpBufferTimer > 0f) {
                jumpBufferTimer -= dt
                if (coyoteTimer > 0f) {
                    frogVel.y = getJumpImpulse() * (if (worldTheme == WorldTheme.MOON) 0.92f else 1f)
                    isGrounded = false
                    coyoteTimer = 0f
                    jumpBufferTimer = 0f
                    squashY = 1.32f
                    // High chance to pull off an expressive parkour flip or stunt right off a rooftop!
                    if (rng.nextFloat() < 0.68f && wishMag > 0.12f) {
                        triggerTrickFlip()
                    }
                    soundEngine.playJump()
                    onHaptic(false)
                    spawnBurst(frogPos.x, frogPos.y + 0.1f, frogPos.z, 8, 0.72f, 0.96f, 0.78f)
                } else if (isOnWall || wallGraceTimer > 0f) {
                    // Explosive PARKOUR WALL JUMP! Kicks frog off the building face & up!
                    val tx = -wallNormalZ
                    val tz = wallNormalX
                    val alongWish = wishX * tx + wishZ * tz
                    val kickOut = 15.2f * (1f + 0.08f * (speedLevel - 1))
                    val tangSpeed = alongWish * (10.5f + speedLevel * 0.8f)
                    frogVel.x = wallNormalX * kickOut + tx * tangSpeed
                    frogVel.z = wallNormalZ * kickOut + tz * tangSpeed
                    frogVel.y = getJumpImpulse() * 1.12f
                    isOnWall = false
                    wallMode = WallMode.NONE
                    wallGraceTimer = 0f
                    wallJumpCooldown = 0.15f
                    airJumpsLeft = getMaxAirJumps()
                    doubleJumpReady = true
                    wallEnergy = (wallEnergy + 0.85f).coerceAtMost(getMaxWallEnergy())
                    jumpBufferTimer = 0f
                    triggerTrickFlip(bonusCoins = 14)
                    squashY = 1.30f
                    fovKick = 4.5f
                    soundEngine.playJump()
                    onHaptic(false)
                    spawnBurst(frogPos.x + wallNormalX * 0.3f, frogPos.y + 1.0f, frogPos.z + wallNormalZ * 0.3f, 12, 0.52f, 0.92f, 1.0f)
                } else if (airJumpsLeft > 0) {
                    val isRocketJump = airJumpsLeft < getMaxAirJumps() || rocketBootsStacks > 0
                    frogVel.y = getDoubleJumpImpulse() * (if (isRocketJump) 1.06f else 1f)
                    // Slight directional burst on double/rocket jump so parkour gaps feel heroic
                    if (wishMag > 0.1f) {
                        val boost = getMoveSpeed() * 1.08f
                        frogVel.x = (wishX / wishMag) * boost
                        frogVel.z = (wishZ / wishMag) * boost
                    }
                    airJumpsLeft--
                    doubleJumpReady = airJumpsLeft > 0
                    jumpBufferTimer = 0f
                    triggerTrickFlip(bonusCoins = if (isRocketJump) 16 else null)
                    squashY = 1.28f
                    soundEngine.playDoubleJump()
                    onHaptic(false)
                    if (isRocketJump) {
                        spawnBurst(frogPos.x, frogPos.y + 0.25f, frogPos.z, 14, 1.0f, 0.58f, 0.14f)
                        spawnBurst(frogPos.x, frogPos.y + 0.18f, frogPos.z, 8, 0.35f, 0.95f, 1.0f)
                    } else {
                        spawnBurst(frogPos.x, frogPos.y + 0.25f, frogPos.z, 10, 0.35f, 1.0f, 0.55f)
                    }
                }
            }

            // Variable jump height gravity
            val jumpHeld = input.touchJumpHeld || input.padJumpHeld || input.keyJumpHeld
            if (!isOnWall) {
                val effGrav = getEffectiveGravity()
                val effectiveGravity = if (frogVel.y > 0f && !jumpHeld) effGrav * 1.48f else effGrav
                frogVel.y -= effectiveGravity * dt
                if (frogVel.y < -48f) frogVel.y = -48f
            }

            mouthOpen = MathUtil.smoothDamp(mouthOpen, 0f, 10f, dt)
        }

        // Integrate position + resolve building collisions, wall run/climb/slide & auto ledge mantle
        integrateAndCollide(dt, wishX, wishZ, wishMag)

        // Update frog animation pose
        val hSpeed = sqrt(frogVel.x * frogVel.x + frogVel.z * frogVel.z)
        when {
            isOnWall && wallMode == WallMode.WALL_CLIMB -> {
                val faceWallYaw = atan2(-wallNormalX, -wallNormalZ) * MathUtil.RAD_TO_DEG
                frogYawDeg = MathUtil.lerpAngleDeg(frogYawDeg, faceWallYaw, (16f * dt).coerceAtMost(1f))
                bodyLean = MathUtil.smoothDamp(bodyLean, -14f, 12f, dt)
                bodyBank = MathUtil.smoothDamp(bodyBank, 0f, 12f, dt)
                runCycle += dt * 16f
            }
            isOnWall && wallMode == WallMode.WALL_RUN -> {
                val tx = -wallNormalZ
                val tz = wallNormalX
                val signAlong = if (frogVel.x * tx + frogVel.z * tz >= 0f) 1f else -1f
                val runYaw = atan2(tx * signAlong, tz * signAlong) * MathUtil.RAD_TO_DEG
                frogYawDeg = MathUtil.lerpAngleDeg(frogYawDeg, runYaw, (15f * dt).coerceAtMost(1f))
                bodyLean = MathUtil.smoothDamp(bodyLean, 18f, 12f, dt)
                // Bank heroically away from the glass facade like Mirror's Edge!
                bodyBank = MathUtil.smoothDamp(bodyBank, -signAlong * 34f, 12f, dt)
                runCycle += dt * 14f
            }
            isOnWall && wallMode == WallMode.WALL_SLIDE -> {
                val slideYaw = atan2(wallNormalX, wallNormalZ) * MathUtil.RAD_TO_DEG
                frogYawDeg = MathUtil.lerpAngleDeg(frogYawDeg, slideYaw, (10f * dt).coerceAtMost(1f))
                bodyLean = MathUtil.smoothDamp(bodyLean, -10f, 10f, dt)
                bodyBank = MathUtil.smoothDamp(bodyBank, 0f, 10f, dt)
            }
            hSpeed > 0.9f -> {
                val desiredYaw = atan2(frogVel.x, frogVel.z) * MathUtil.RAD_TO_DEG
                val prevYaw = frogYawDeg
                frogYawDeg = MathUtil.lerpAngleDeg(frogYawDeg, desiredYaw, (12f * dt).coerceAtMost(1f))
                val turnRate = MathUtil.normalizeAngleDeg(frogYawDeg - prevYaw) / dt
                bodyBank = MathUtil.smoothDamp(bodyBank, MathUtil.clamp(-turnRate * 0.08f, -18f, 18f), 10f, dt)
            }
            else -> {
                bodyBank = MathUtil.smoothDamp(bodyBank, 0f, 10f, dt)
            }
        }

        if (!isOnWall) {
            if (isGrounded && hSpeed > 0.8f) {
                runCycle += dt * (4.5f + hSpeed * 0.52f)
                bodyLean = MathUtil.smoothDamp(bodyLean, MathUtil.clamp(hSpeed * 1.35f, 0f, 22f), 10f, dt)
            } else if (!isGrounded) {
                bodyLean = MathUtil.smoothDamp(bodyLean, if (isTongueActive) 34f else 12f, 8f, dt)
            } else {
                bodyLean = MathUtil.smoothDamp(bodyLean, 0f, 10f, dt)
            }
        }

        if (airFlipAngle > 0f) {
            airFlipAngle = (airFlipAngle - dt * airFlipSpeed).coerceAtLeast(0f)
        }
        if (landingPoseTimer > 0f) {
            landingPoseTimer = (landingPoseTimer - dt).coerceAtLeast(0f)
        }
        squashY = MathUtil.smoothDamp(squashY, 1f + (if (isGrounded && hSpeed < 0.5f) sin(idleBreathPhase) * 0.03f else 0f), 11f, dt)

        // Check Fly Catch!
        val distToFly = frogPos.distTo(Vec3(fly.x, fly.y - 0.7f, fly.z))
        if (distToFly < 3.4f) {
            onFlyCaught()
            return
        }

        // Check Fall to Street -> Game Over!
        if (frogPos.y <= CityWorld.KILL_Y) {
            triggerGameOver(GameOverReason.FELL_TO_STREET)
            return
        }

        // Update 3rd-person spring-follow camera
        val camDist = 11.2f + (hSpeed * 0.14f).coerceAtMost(2.8f)
        val pitchRad = camPitchDeg * MathUtil.DEG_TO_RAD
        val desiredCamX = frogPos.x - sin(yawRad) * cos(pitchRad) * camDist
        val desiredCamY = frogPos.y + 3.1f + sin(pitchRad) * camDist
        val desiredCamZ = frogPos.z + cos(yawRad) * cos(pitchRad) * camDist

        camPos.x = MathUtil.smoothDamp(camPos.x, desiredCamX, 9.5f, dt)
        camPos.y = MathUtil.smoothDamp(camPos.y, desiredCamY, 7.5f, dt)
        camPos.z = MathUtil.smoothDamp(camPos.z, desiredCamZ, 9.5f, dt)

        val shakeOffX = if (screenShake > 0.01f) (rng.nextFloat() - 0.5f) * screenShake else 0f
        val shakeOffY = if (screenShake > 0.01f) (rng.nextFloat() - 0.5f) * screenShake else 0f
        camTarget.set(
            frogPos.x + fwdX * 2.2f + shakeOffX,
            frogPos.y + 2.25f + shakeOffY,
            frogPos.z + fwdZ * 2.2f
        )
    }

    private fun triggerTrickFlip(bonusCoins: Int? = null, labelOverride: String? = null) {
        val allTricks = AirTrick.entries
        var idx = rng.nextInt(allTricks.size)
        if (idx == lastTrickOrdinal && allTricks.size > 1) {
            idx = (idx + 1 + rng.nextInt(allTricks.size - 1)) % allTricks.size
        }
        lastTrickOrdinal = idx
        val trick = allTricks[idx]
        activeTrick = trick
        airFlipTotalAngle = trick.totalDeg
        airFlipAngle = trick.totalDeg
        airFlipSpeed = trick.spinSpeed
        val baseCoins = bonusCoins ?: trick.bonusCoins
        if (baseCoins > 0) {
            trickChainCount++
            val chainBonus = if (trickChainCount >= 2) (trickChainCount - 1) * 5 else 0
            pendingTrickName = labelOverride ?: trick.label
            pendingTrickCoins += baseCoins + chainBonus
            if (trickChainCount >= 2) {
                showCallout("${trick.label} x$trickChainCount!", 3)
            }
        } else {
            pendingTrickName = labelOverride
        }
    }

    private fun updateTongueGrapple(dt: Float, jumpCancel: Boolean) {
        tongueTimer += dt

        val mouthX = frogPos.x + sin(frogYawDeg * MathUtil.DEG_TO_RAD) * 0.60f
        val mouthY = frogPos.y + 2.38f
        val mouthZ = frogPos.z + cos(frogYawDeg * MathUtil.DEG_TO_RAD) * 0.60f
        mouthWorldPos.set(mouthX, mouthY, mouthZ)

        if (!tongueLatched) {
            tongueProgress += dt * 11.5f
            if (tongueProgress >= 1f) {
                tongueProgress = 1f
                tongueLatched = true
                soundEngine.playLatch()
                onHaptic(false)
                spawnBurst(activeAnchorPos.x, activeAnchorPos.y, activeAnchorPos.z, 10, 1.0f, 0.38f, 0.65f)
            }
            tongueTipPos.set(
                MathUtil.lerp(mouthX, activeAnchorPos.x, tongueProgress),
                MathUtil.lerp(mouthY, activeAnchorPos.y, tongueProgress),
                MathUtil.lerp(mouthZ, activeAnchorPos.z, tongueProgress)
            )
            // Keep gentle gravity while tongue shoots out
            frogVel.y -= getEffectiveGravity() * 0.35f * dt
            return
        }

        // Latched! Pull frog headfirst / lead-by-mouth straight toward anchor!
        tongueTipPos.set(activeAnchorPos)
        var pullTargetX = activeAnchorPos.x
        var pullTargetY = activeAnchorPos.y
        var pullTargetZ = activeAnchorPos.z
        if (activeAnchorType == AnchorType.LEDGE) {
            val targetB = world.getBuildingById(activeAnchorBuildingId)
            if (targetB != null) {
                val toCenterX = targetB.centerX - activeAnchorPos.x
                val toCenterZ = targetB.centerZ - activeAnchorPos.z
                val cLen = sqrt(toCenterX * toCenterX + toCenterZ * toCenterZ).coerceAtLeast(0.01f)
                pullTargetX += (toCenterX / cLen) * 1.1f
                pullTargetZ += (toCenterZ / cLen) * 1.1f
            }
            pullTargetY += 1.6f
        }
        val dx = pullTargetX - frogPos.x
        val dy = pullTargetY - (frogPos.y + 1.4f)
        val dz = pullTargetZ - frogPos.z
        val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        val hDist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        // Tilt frog headfirst along the tongue vector (90 deg = horizontal Superman, 5 deg = straight up)
        val targetPitch = (90f - atan2(dy, hDist) * MathUtil.RAD_TO_DEG).coerceIn(5f, 118f)
        grapplePitchDeg = MathUtil.smoothDamp(grapplePitchDeg, targetPitch, 18f, dt)

        val pullSpeed = getGrapplePullSpeed()
        frogVel.x = (dx / dist) * pullSpeed
        frogVel.y = (dy / dist) * pullSpeed + (if (activeAnchorType == AnchorType.LEDGE) 4.4f else 2.8f)
        frogVel.z = (dz / dist) * pullSpeed
        isGrounded = false
        isOnWall = false
        wallMode = WallMode.NONE
        wallEnergy = getMaxWallEnergy()
        airJumpsLeft = getMaxAirJumps()
        doubleJumpReady = true
        mouthOpen = 1f
        frogYawDeg = atan2(dx, dz) * MathUtil.RAD_TO_DEG

        // Release when close, jump-canceled, or timed out
        val releaseDist = if (activeAnchorType == AnchorType.LEDGE) 2.8f else 3.2f
        if (dist < releaseDist || jumpCancel || tongueTimer > 0.85f) {
            isTongueActive = false
            tongueLatched = false
            jumpBufferTimer = 0f
            // Crisp vault pop over the rooftop ledge when releasing a ledge grapple!
            val minPopVy = when {
                jumpCancel -> getJumpImpulse() * 1.05f
                activeAnchorType == AnchorType.LEDGE -> 15.2f
                else -> 13.8f
            }
            frogVel.y = maxOf(frogVel.y, minPopVy)
            squashY = 1.24f
            if (jumpCancel || activeAnchorType == AnchorType.LEDGE || rng.nextFloat() < 0.78f) {
                triggerTrickFlip(bonusCoins = 14)
            }
        }
    }

    private fun integrateAndCollide(dt: Float, wishX: Float, wishZ: Float, wishMag: Float) {
        val prevY = frogPos.y
        val nextX = frogPos.x + frogVel.x * dt
        val nextZ = frogPos.z + frogVel.z * dt
        val nextY = frogPos.y + frogVel.y * dt

        // Horizontal side wall collision, hero auto-mantle, AND Wall Climb / Run / Slide!
        var resolvedX = nextX
        var resolvedZ = nextZ
        var mantled = false
        var touchedWall = false
        var touchNx = 0f
        var touchNz = 0f
        var touchBuildingId = -1

        for (i in 0 until world.playableBuildings.size) {
            val b = world.playableBuildings[i]
            val expandX = b.halfW + FROG_RADIUS
            val expandZ = b.halfD + FROG_RADIUS
            val wallProbe = 0.28f
            val insideX = resolvedX > b.centerX - expandX && resolvedX < b.centerX + expandX
            val insideZ = resolvedZ > b.centerZ - expandZ && resolvedZ < b.centerZ + expandZ
            val nearX = resolvedX > b.centerX - (expandX + wallProbe) && resolvedX < b.centerX + (expandX + wallProbe)
            val nearZ = resolvedZ > b.centerZ - (expandZ + wallProbe) && resolvedZ < b.centerZ + (expandZ + wallProbe)

            if (insideX && insideZ && frogPos.y < b.height - 0.1f) {
                // Hero auto-mantle forgiveness when skimming near the rooftop edge!
                if (frogPos.y >= b.height - 2.65f && frogVel.y > -12f) {
                    frogPos.y = b.height
                    frogVel.y = 7.4f // Crisp rooftop vault pop!
                    doubleJumpReady = true
                    wallEnergy = getMaxWallEnergy()
                    isOnWall = false
                    wallMode = WallMode.NONE
                    mantled = true
                    currentBuildingId = b.id
                    groundY = b.height
                    squashY = 1.2f
                    break
                }

                val penLeft = resolvedX - (b.centerX - expandX)
                val penRight = (b.centerX + expandX) - resolvedX
                val penBack = resolvedZ - (b.centerZ - expandZ)
                val penFront = (b.centerZ + expandZ) - resolvedZ
                val minPen = minOf(penLeft, penRight, penBack, penFront)
                when (minPen) {
                    penLeft -> { resolvedX = b.centerX - expandX; touchNx = -1f; touchNz = 0f; if (frogVel.x > 0f) frogVel.x = 0f }
                    penRight -> { resolvedX = b.centerX + expandX; touchNx = 1f; touchNz = 0f; if (frogVel.x < 0f) frogVel.x = 0f }
                    penBack -> { resolvedZ = b.centerZ - expandZ; touchNx = 0f; touchNz = -1f; if (frogVel.z > 0f) frogVel.z = 0f }
                    else -> { resolvedZ = b.centerZ + expandZ; touchNx = 0f; touchNz = 1f; if (frogVel.z < 0f) frogVel.z = 0f }
                }
                touchedWall = true
                touchBuildingId = b.id
            } else if (!isGrounded && !isTongueActive && wallJumpCooldown <= 0f && nearX && nearZ && frogPos.y < b.height - 0.15f && frogPos.y > CityWorld.KILL_Y) {
                // Soft proximity cling check so wall-running/climbing feels buttery smooth!
                val dLeft = abs(resolvedX - (b.centerX - expandX))
                val dRight = abs(resolvedX - (b.centerX + expandX))
                val dBack = abs(resolvedZ - (b.centerZ - expandZ))
                val dFront = abs(resolvedZ - (b.centerZ + expandZ))
                val minD = minOf(dLeft, dRight, dBack, dFront)
                if (minD <= wallProbe + 0.18f) {
                    when (minD) {
                        dLeft -> { touchNx = -1f; touchNz = 0f }
                        dRight -> { touchNx = 1f; touchNz = 0f }
                        dBack -> { touchNx = 0f; touchNz = -1f }
                        else -> { touchNx = 0f; touchNz = 1f }
                    }
                    touchedWall = true
                    touchBuildingId = b.id
                }
            }
        }

        val boundLimit = 86f * citySpread
        frogPos.x = MathUtil.clamp(resolvedX, -boundLimit, boundLimit)
        frogPos.z = MathUtil.clamp(resolvedZ, -boundLimit, boundLimit)

        if (mantled) return

        // Check building directly underneath frog for landing & contact shadow
        val under = world.findBuildingUnder(frogPos.x, frogPos.z, pad = 0.35f)
        if (under != null) {
            groundY = under.height
            if (prevY >= under.height - 0.55f && nextY <= under.height && frogVel.y <= 0f) {
                if (!isGrounded && frogVel.y < -5f) {
                    landingPoseTimer = if (frogVel.y < -14f) 0.30f else 0.22f
                    squashY = 0.68f // Juicy landing squash!
                    spawnBurst(frogPos.x, under.height + 0.08f, frogPos.z, 7, 0.85f, 0.90f, 1.0f)
                }
                if (!isGrounded && pendingTrickCoins > 0) {
                    val earned = pendingTrickCoins
                    val trickLabel = pendingTrickName ?: "STUNT"
                    val chainSuffix = if (trickChainCount >= 2) " x$trickChainCount" else ""
                    trickCoinsThisRun += earned
                    totalCoins += earned
                    showCallout("$trickLabel$chainSuffix! +$earned¢", 0)
                    spawnBurst(frogPos.x, under.height + 0.5f, frogPos.z, 16, 1.0f, 0.86f, 0.22f)
                    pendingTrickCoins = 0
                    pendingTrickName = null
                }
                trickChainCount = 0
                frogPos.y = under.height
                frogVel.y = 0f
                isGrounded = true
                isOnWall = false
                wallMode = WallMode.NONE
                wallEnergy = getMaxWallEnergy()
                currentBuildingId = under.id
                return
            }
        } else {
            groundY = CityWorld.STREET_Y
        }

        // Apply sticky gecko Wall Climb, Wall Run, or controlled Wall Slide!
        if (touchedWall && !isTongueActive && wallJumpCooldown <= 0f && nextY > CityWorld.KILL_Y) {
            isOnWall = true
            wallNormalX = touchNx
            wallNormalZ = touchNz
            wallBuildingId = touchBuildingId
            isGrounded = false

            val intoWall = -(wishX * touchNx + wishZ * touchNz)
            val tx = -touchNz
            val tz = touchNx
            val alongWall = wishX * tx + wishZ * tz

            when {
                // Strafe along facade -> Mirror's Edge WALL RUN!
                abs(alongWall) >= 0.42f && wallEnergy > 0f -> {
                    wallMode = WallMode.WALL_RUN
                    wallEnergy = (wallEnergy - dt).coerceAtLeast(0f)
                    val runSpeed = 16.0f * (1f + 0.14f * (speedLevel - 1) + 0.22f * (wallRunLevel - 1))
                    frogVel.x = tx * (if (alongWall > 0f) runSpeed else -runSpeed) - touchNx * 1.2f
                    frogVel.z = tz * (if (alongWall > 0f) runSpeed else -runSpeed) - touchNz * 1.2f
                    // Gentle upward arc fading to slight drop near end of stamina
                    val targetVy = if (wallEnergy > getMaxWallEnergy() * 0.45f) 2.4f else -1.6f
                    frogVel.y = MathUtil.smoothDamp(frogVel.y, targetVy, 10f, dt)
                    if (elapsedTime - lastWallDustTime > 0.10f) {
                        lastWallDustTime = elapsedTime
                        spawnBurst(frogPos.x + touchNx * 0.25f, frogPos.y + 0.35f, frogPos.z + touchNz * 0.25f, 2, 0.72f, 0.88f, 1.0f)
                    }
                }
                // Push directly into building -> gecko WALL CLIMB straight up skyscrapers!
                intoWall > 0.28f && wallEnergy > 0f -> {
                    wallMode = WallMode.WALL_CLIMB
                    wallEnergy = (wallEnergy - dt * 0.82f).coerceAtLeast(0f)
                    val climbSpeed = 11.8f * (1f + 0.12f * (speedLevel - 1) + 0.20f * (wallRunLevel - 1))
                    frogVel.y = MathUtil.smoothDamp(frogVel.y, climbSpeed, 12f, dt)
                    frogVel.x = tx * alongWall * 4.2f - touchNx * 0.8f
                    frogVel.z = tz * alongWall * 4.2f - touchNz * 0.8f
                    if (elapsedTime - lastWallDustTime > 0.12f) {
                        lastWallDustTime = elapsedTime
                        spawnBurst(frogPos.x + touchNx * 0.25f, frogPos.y + 0.6f, frogPos.z + touchNz * 0.25f, 2, 0.45f, 1.0f, 0.65f)
                    }
                }
                // Controlled slow wall slide (ready to wall-jump anytime!)
                else -> {
                    wallMode = WallMode.WALL_SLIDE
                    if (frogVel.y < -6.2f) frogVel.y = -6.2f
                    frogVel.y -= GRAVITY * 0.22f * dt
                    if (frogVel.y < -6.2f) frogVel.y = -6.2f
                    if (elapsedTime - lastWallDustTime > 0.16f) {
                        lastWallDustTime = elapsedTime
                        spawnBurst(frogPos.x + touchNx * 0.25f, frogPos.y + 0.5f, frogPos.z + touchNz * 0.25f, 1, 0.80f, 0.86f, 0.96f)
                    }
                }
            }
            frogPos.y += frogVel.y * dt
            return
        }

        isOnWall = false
        wallMode = WallMode.NONE
        frogPos.y = nextY
        isGrounded = false
    }

    private fun onFlyCaught() {
        fliesCaught++
        totalFliesEver++
        combo++
        comboTimer = 9.5f
        if (combo > bestCombo) bestCombo = combo
        val editor = prefs.edit().putInt("total_flies_ever", totalFliesEver)
        if (fliesCaught > bestFlies) {
            bestFlies = fliesCaught
            isNewBest = true
            editor.putInt("best_flies", bestFlies)
        }
        editor.apply()

        val newlyUnlockedReptile = ReptileCharacter.entries.firstOrNull {
            it.unlockAtFlies > 0 && it.unlockAtFlies == totalFliesEver
        }

        // Generous Crazy-Taxi style time bonus scaled lightly with combo
        val bonus = (9.0f + (combo.coerceAtMost(5) * 0.6f))
        val bonusInt = bonus.toInt()
        timeLeft = (timeLeft + bonus).coerceAtMost(MAX_TIME)
        timeBonusFlash = 1f
        screenShake = 0.55f
        fovKick = 10f
        isTongueActive = false
        tongueLatched = false

        spawnBurst(fly.x, fly.y, fly.z, 26, 1.0f, 0.88f, 0.14f)
        spawnBurst(fly.x, fly.y, fly.z, 12, 0.25f, 1.0f, 0.45f)
        if (newlyUnlockedReptile != null) {
            spawnBurst(frogPos.x, frogPos.y + 1.8f, frogPos.z, 30, 0.28f, 1.0f, 0.72f)
        }
        soundEngine.playFlyCatch()
        onHaptic(true)

        // Every 3rd fly triggers a randomized 3-card Upgrade Choice!
        if (fliesCaught % 3 == 0) {
            upgradeChoices = rollUpgradeChoices()
            selectedUpgradeIndex = 1
            if (newlyUnlockedReptile != null) {
                showCallout("UNLOCKED ${newlyUnlockedReptile.displayName}!", 2)
            } else {
                showCallout("+$bonusInt" + "s • POWER UP!", 2)
            }
            soundEngine.playUpgradeOpen()
            phase = GamePhase.UPGRADE_CHOICE
        } else {
            if (newlyUnlockedReptile != null) {
                showCallout("UNLOCKED ${newlyUnlockedReptile.displayName}!", 2)
            } else {
                val comboText = if (combo >= 2) " • x$combo" else ""
                showCallout("+$bonusInt" + "s!$comboText", 0)
            }
            spawnNextFly(initial = false)
        }
        pushSnapshot()
    }

    private fun rollUpgradeChoices(): List<UpgradeType> {
        val core = listOf(
            UpgradeType.STRONGER_JUMP,
            UpgradeType.FASTER_MOVEMENT,
            UpgradeType.FARTHER_GRAPPLE,
            UpgradeType.WALL_RUNNER
        ).shuffled(rng)
        val specials = listOf(
            UpgradeType.ROCKET_BOOTS,
            UpgradeType.BIRD_SHIELD
        ).shuffled(rng)
        // Always offer 1–2 special gadgets alongside core mobility upgrades!
        val pick = mutableListOf<UpgradeType>()
        pick.add(specials[0])
        pick.add(core[0])
        pick.add(if (rng.nextFloat() < 0.50f) specials[1] else core[1])
        return pick.shuffled(rng)
    }

    private fun triggerGameOver(reason: GameOverReason) {
        phase = GamePhase.GAME_OVER
        gameOverReason = reason
        isTongueActive = false
        tongueLatched = false
        screenShake = 0.9f

        // Compute run coin reward based on performance & persist immediately!
        val runCoins = (fliesCaught * 15) +
            (bestCombo * 10) +
            (upgradeTier * 25) +
            (if (isNewBest) 35 else 0) +
            trickCoinsThisRun
        lastRunCoins = runCoins
        // trickCoinsThisRun were already added live on landing; add the rest now
        val endBonus = (runCoins - trickCoinsThisRun).coerceAtLeast(0)
        totalCoins += endBonus
        saveGearPrefs()

        var strikeVx = 0f
        var strikeVz = 0f
        when (reason) {
            GameOverReason.FELL_TO_STREET -> soundEngine.playFall()
            GameOverReason.EATEN_BY_BIRD -> {
                soundEngine.playBirdSnap()
                spawnBurst(frogPos.x, frogPos.y + 1.4f, frogPos.z, 24, 0.95f, 0.22f, 0.28f)
                spawnBurst(frogPos.x, frogPos.y + 1.4f, frogPos.z, 14, 0.24f, 0.16f, 0.12f)
                val striker = birds.minByOrNull { b ->
                    (b.x - frogPos.x) * (b.x - frogPos.x) + (b.z - frogPos.z) * (b.z - frogPos.z)
                }
                if (striker != null) {
                    strikeVx = striker.vx
                    strikeVz = striker.vz
                }
            }
            else -> soundEngine.playTimeUp()
        }

        ragdoll.trigger(frogPos, frogVel, frogYawDeg, groundY, reason, strikeVx, strikeVz)
        onHaptic(true)
        pushSnapshot()
    }

    private fun spawnBird(initialGrace: Float) {
        val angle = rng.nextFloat() * (PI * 2.0).toFloat()
        val radius = 21f + rng.nextFloat() * 13f
        val bird = PredatorBird(
            id = nextBirdId++,
            x = frogPos.x + cos(angle) * radius,
            y = frogPos.y + 20f + rng.nextFloat() * 8f,
            z = frogPos.z + sin(angle) * radius,
            orbitAngle = angle,
            orbitRadius = radius,
            orbitSpeed = 0.58f + rng.nextFloat() * 0.35f,
            orbitHeightOffset = 18f + rng.nextFloat() * 7f,
            state = BirdState.CIRCLING,
            stateTimer = initialGrace + rng.nextFloat() * 2.5f
        )
        birds.add(bird)
    }

    /**
     * Updates predator hawk AI. Returns true if a diving bird caught the frog (game over).
     */
    private fun updateBirds(dt: Float): Boolean {
        var maxDanger = 0f
        val speedScale = 1f + upgradeTier * 0.09f

        // Randomized global attack pacing: at most 1 bird attacks at a time, chosen randomly!
        var anyAttacking = false
        for (i in 0 until birds.size) {
            if (birds[i].state == BirdState.LOCK_ON || birds[i].state == BirdState.DIVING) {
                anyAttacking = true
                break
            }
        }
        if (!anyAttacking) {
            birdAttackCooldown -= dt
            if (birdAttackCooldown <= 0f) {
                val eligible = birds.filter { b ->
                    if (b.state != BirdState.CIRCLING) return@filter false
                    val hd = sqrt((b.x - frogPos.x) * (b.x - frogPos.x) + (b.z - frogPos.z) * (b.z - frogPos.z))
                    hd < 46f
                }
                if (eligible.isNotEmpty()) {
                    val chosen = eligible[rng.nextInt(eligible.size)]
                    chosen.state = BirdState.LOCK_ON
                    chosen.stateTimer = (1.30f - upgradeTier * 0.05f).coerceAtLeast(0.84f)
                    chosen.diveTargetX = frogPos.x + frogVel.x * 0.25f
                    chosen.diveTargetY = frogPos.y + 1.0f
                    chosen.diveTargetZ = frogPos.z + frogVel.z * 0.25f
                    chosen.awardedDodge = false
                    soundEngine.playHawkScreech()
                    birdAttackCooldown = (3.4f + rng.nextFloat() * 4.5f - upgradeTier * 0.16f).coerceAtLeast(1.8f)
                } else {
                    birdAttackCooldown = 0.6f
                }
            }
        }

        for (i in 0 until birds.size) {
            val b = birds[i]
            val prevX = b.x
            val prevY = b.y
            val prevZ = b.z

            when (b.state) {
                BirdState.CIRCLING -> {
                    b.wingPhase += dt * 5.2f
                    b.diveWarningProgress = 0f
                    b.orbitAngle += dt * b.orbitSpeed * (if (b.id % 2 == 0) 1f else -1f)
                    val targetX = frogPos.x + cos(b.orbitAngle) * b.orbitRadius
                    val targetZ = frogPos.z + sin(b.orbitAngle) * b.orbitRadius
                    val targetY = frogPos.y + b.orbitHeightOffset + sin(elapsedTime * 1.4f + b.id) * 2.2f
                    b.x = MathUtil.smoothDamp(b.x, targetX, 2.6f, dt)
                    b.y = MathUtil.smoothDamp(b.y, targetY, 2.2f, dt)
                    b.z = MathUtil.smoothDamp(b.z, targetZ, 2.6f, dt)
                    b.pitchDeg = MathUtil.smoothDamp(b.pitchDeg, 0f, 5f, dt)
                    b.bankDeg = MathUtil.smoothDamp(b.bankDeg, if (b.id % 2 == 0) -24f else 24f, 4f, dt)
                }

                BirdState.LOCK_ON -> {
                    b.wingPhase += dt * 11.5f
                    // Hover menacingly while warning ring shrinks on target spot!
                    b.stateTimer -= dt
                    val dur = (1.28f - upgradeTier * 0.06f).coerceAtLeast(0.82f)
                    val progress = (1f - b.stateTimer / dur).coerceIn(0f, 1f)
                    b.diveWarningProgress = progress
                    maxDanger = maxOf(maxDanger, 0.4f + progress * 0.35f)

                    // Gently track frog during first half of lock-on so jumping right before dive works!
                    if (progress < 0.55f) {
                        b.diveTargetX = MathUtil.smoothDamp(b.diveTargetX, frogPos.x, 4.5f, dt)
                        b.diveTargetY = MathUtil.smoothDamp(b.diveTargetY, frogPos.y + 1.0f, 4.5f, dt)
                        b.diveTargetZ = MathUtil.smoothDamp(b.diveTargetZ, frogPos.z, 4.5f, dt)
                    }
                    b.y = MathUtil.smoothDamp(b.y, frogPos.y + 20f, 3.0f, dt)
                    b.pitchDeg = MathUtil.smoothDamp(b.pitchDeg, 22f, 5f, dt)
                    b.bankDeg = MathUtil.smoothDamp(b.bankDeg, 0f, 6f, dt)

                    if (b.stateTimer <= 0f) {
                        b.state = BirdState.DIVING
                        b.stateTimer = 0f
                        b.diveStartX = b.x
                        b.diveStartY = b.y
                        b.diveStartZ = b.z
                        val dx = b.diveTargetX - b.x
                        val dy = b.diveTargetY - b.y
                        val dz = b.diveTargetZ - b.z
                        val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.5f)
                        val diveSpeed = (34f * speedScale).coerceAtMost(54f)
                        b.vx = (dx / dist) * diveSpeed
                        b.vy = (dy / dist) * diveSpeed
                        b.vz = (dz / dist) * diveSpeed
                    }
                }

                BirdState.DIVING -> {
                    b.wingPhase += dt * 2.2f // Wings swept sharp back in a dramatic falcon dive!
                    b.stateTimer += dt
                    b.diveWarningProgress = 1f
                    maxDanger = 1f
                    b.x += b.vx * dt
                    b.y += b.vy * dt
                    b.z += b.vz * dt
                    b.pitchDeg = MathUtil.smoothDamp(b.pitchDeg, 52f, 10f, dt)
                    b.bankDeg = MathUtil.smoothDamp(b.bankDeg, 0f, 8f, dt)

                    // Check collision with the frog!
                    val distToFrog = sqrt(
                        (b.x - frogPos.x) * (b.x - frogPos.x) +
                            (b.y - (frogPos.y + 1.35f)) * (b.y - (frogPos.y + 1.35f)) +
                            (b.z - frogPos.z) * (b.z - frogPos.z)
                    )
                    if (distToFrog < 2.35f) {
                        if (shieldTimeLeft > 0f && shieldCharges > 0) {
                            shieldCharges--
                            if (shieldCharges <= 0) shieldTimeLeft = 0f
                            b.state = BirdState.PULL_UP
                            b.stateTimer = 0f
                            b.vy = 24f * speedScale
                            b.vx = -b.vx * 0.8f
                            b.vz = -b.vz * 0.8f
                            trickCoinsThisRun += 8
                            totalCoins += 8
                            showCallout("BLOCKED! +8¢", 3)
                            spawnBurst(frogPos.x, frogPos.y + 1.6f, frogPos.z, 26, 0.28f, 0.92f, 1.0f)
                            spawnBurst(frogPos.x, frogPos.y + 1.6f, frogPos.z, 12, 1.0f, 0.88f, 0.26f)
                            soundEngine.playLatch()
                            onHaptic(true)
                            screenShake = 0.65f
                        } else {
                            triggerGameOver(GameOverReason.EATEN_BY_BIRD)
                            return true
                        }
                    }

                    // Pull up cleanly after reaching strike height or timing out
                    if (b.y <= b.diveTargetY + 0.5f || b.stateTimer > 1.25f) {
                        if (!b.awardedDodge && distToFrog < 8.5f) {
                            b.awardedDodge = true
                            timeLeft = (timeLeft + 1.5f).coerceAtMost(MAX_TIME)
                            showCallout("DODGED! +1s", 2)
                            soundEngine.playDodge()
                        }
                        b.state = BirdState.PULL_UP
                        b.stateTimer = 0f
                        b.vy = 18f * speedScale
                    }
                }

                BirdState.PULL_UP -> {
                    b.wingPhase += dt * 10.5f
                    b.stateTimer += dt
                    b.diveWarningProgress = (1f - b.stateTimer * 2.5f).coerceAtLeast(0f)
                    b.x += b.vx * 0.65f * dt
                    b.z += b.vz * 0.65f * dt
                    b.y += b.vy * dt
                    b.pitchDeg = MathUtil.smoothDamp(b.pitchDeg, -30f, 8f, dt)
                    if (b.stateTimer > 1.35f || b.y > frogPos.y + b.orbitHeightOffset) {
                        b.state = BirdState.CIRCLING
                        b.stateTimer = (5.0f - upgradeTier * 0.35f).coerceAtLeast(2.3f) + rng.nextFloat() * 2.6f
                    }
                }
            }

            // Compute facing yaw from velocity
            val mvX = b.x - prevX
            val mvZ = b.z - prevZ
            if (mvX * mvX + mvZ * mvZ > 0.0004f) {
                val targetYaw = atan2(mvX, mvZ) * MathUtil.RAD_TO_DEG
                b.yawDeg = MathUtil.lerpAngleDeg(b.yawDeg, targetYaw, (10f * dt).coerceAtMost(1f))
            } else if (b.state == BirdState.LOCK_ON) {
                val targetYaw = atan2(b.diveTargetX - b.x, b.diveTargetZ - b.z) * MathUtil.RAD_TO_DEG
                b.yawDeg = MathUtil.lerpAngleDeg(b.yawDeg, targetYaw, (8f * dt).coerceAtMost(1f))
            }
        }
        birdDangerLevel = maxDanger
        return false
    }

    private fun findBestGrappleAnchor(camFwdX: Float, camFwdZ: Float): GrappleAnchor? {
        val range = getGrappleRange()
        val frogEyeY = frogPos.y + 1.8f

        var bestScore = Float.NEGATIVE_INFINITY
        var best: GrappleAnchor? = null

        // 1. Check glowing rooftop grapple pylons (no direct fly grappling!)
        for (i in 0 until world.anchors.size) {
            val a = world.anchors[i]
            val dx = a.x - frogPos.x
            val dy = a.y - frogEyeY
            val dz = a.z - frogPos.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 4.5f || dist > range) continue
            val hDist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val dot = (dx / hDist) * camFwdX + (dz / hDist) * camFwdZ
            if (dot < 0.30f) continue
            val score = dot * 32f - dist * 0.52f + (if (dy > 0f) 5f else 0f) + 3.0f
            if (score > bestScore) {
                bestScore = score
                best = a
            }
        }

        // 2. Check ALL nearby rooftop ledges directly so the frog can grapple straight onto any building edge!
        val ledgeRange = range * 1.02f
        for (i in 0 until world.playableBuildings.size) {
            val b = world.playableBuildings[i]
            if (b.id == currentBuildingId && isGrounded) continue
            // If airborne right beside a taller building (or falling past one), allow grappling right up to its lip!
            val cx = MathUtil.clamp(frogPos.x, b.minX + 0.25f, b.maxX - 0.25f)
            val cz = MathUtil.clamp(frogPos.z, b.minZ + 0.25f, b.maxZ - 0.25f)
            val cy = b.height + 0.35f
            val dx = cx - frogPos.x
            val dy = cy - frogEyeY
            val dz = cz - frogPos.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 4.0f || dist > ledgeRange) continue
            val hDist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val dot = (dx / hDist) * camFwdX + (dz / hDist) * camFwdZ
            // Allow saving grabs onto tall ledges directly above you even when close to the wall!
            val isSaveLedgeAbove = !isGrounded && dy > 2.5f && hDist < 10.5f && dot > -0.15f
            if (!isSaveLedgeAbove && dot < 0.34f) continue
            val effectiveDot = if (isSaveLedgeAbove) maxOf(dot, 0.55f) else dot
            val heightBonus = when {
                isSaveLedgeAbove -> 9.0f
                dy in 0.5f..18f -> 5.5f
                else -> 0f
            }
            val score = effectiveDot * 31f - dist * 0.50f + heightBonus + (if (b.id == fly.buildingId) 4.0f else 0f)
            if (score > bestScore) {
                bestScore = score
                lastDynamicLedgeAnchor = GrappleAnchor(9999 + b.id, cx, cy, cz, AnchorType.LEDGE, b.id)
                best = lastDynamicLedgeAnchor
            }
        }
        return best
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float) {
        for (i in 0 until count) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % MAX_PARTICLES
            val theta = rng.nextFloat() * (PI * 2.0).toFloat()
            val speed = 3.5f + rng.nextFloat() * 8.5f
            p.active = true
            p.x = x
            p.y = y
            p.z = z
            p.vx = cos(theta) * speed
            p.vy = 2.5f + rng.nextFloat() * 9.5f
            p.vz = sin(theta) * speed
            p.life = 0f
            p.maxLife = 0.35f + rng.nextFloat() * 0.35f
            p.size = 0.16f + rng.nextFloat() * 0.24f
            p.r = r
            p.g = g
            p.b = b
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in 0 until MAX_PARTICLES) {
            val p = particles[i]
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
                continue
            }
            p.vy -= 18f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }
    }

    private fun updateSmashers(dt: Float) {
        for (i in 0 until world.smashers.size) {
            val s = world.smashers[i]
            if (s.cooldown > 0f) s.cooldown = (s.cooldown - dt).coerceAtLeast(0f)

            val dx = frogPos.x - s.x
            val dz = frogPos.z - s.z
            val hDist = sqrt(dx * dx + dz * dz)
            val dy = abs(frogPos.y - s.y)
            val onSameRoof = dy < 4.5f
            s.isChasing = false

            // Turn aggressively to track the frog
            if (hDist < 22.0f && onSameRoof) {
                val targetYaw = atan2(dx, dz) * MathUtil.RAD_TO_DEG
                s.yawDeg = MathUtil.lerpAngleDeg(s.yawDeg, targetYaw, (16f * dt).coerceAtMost(1f))
            }

            if (s.isWindingUp) {
                s.windupProgress += dt / 0.30f
                if (s.windupProgress >= 1f) {
                    s.isWindingUp = false
                    s.windupProgress = 0f
                    s.isSwinging = true
                    s.swingProgress = 0f
                    s.hitThisSwing = false
                }
            } else if (s.isSwinging) {
                s.swingProgress += dt / 0.18f
                if (!s.hitThisSwing && s.swingProgress in 0.20f..0.90f && hDist < 5.4f && dy < 4.0f) {
                    s.hitThisSwing = true
                    if (shieldTimeLeft > 0f && shieldCharges > 0) {
                        shieldCharges--
                        if (shieldCharges <= 0) shieldTimeLeft = 0f
                        showCallout("PARRIED!", 3)
                        spawnBurst(frogPos.x, frogPos.y + 1.4f, frogPos.z, 18, 0.28f, 0.92f, 1.0f)
                        soundEngine.playLatch()
                        onHaptic(true)
                        screenShake = 0.5f
                    } else {
                        val safeLen = hDist.coerceAtLeast(0.01f)
                        // Massive HOME RUN launch that sends the frog soaring across the map!
                        val knockSpeed = 78.0f
                        frogVel.x = (dx / safeLen) * knockSpeed
                        frogVel.z = (dz / safeLen) * knockSpeed
                        frogVel.y = maxOf(frogVel.y, 30.0f)
                        knockbackTimer = 1.35f
                        isGrounded = false
                        isOnWall = false
                        wallMode = WallMode.NONE
                        isTongueActive = false
                        tongueLatched = false
                        triggerTrickFlip(bonusCoins = 0, labelOverride = "HOME RUN!")
                        pendingTrickCoins = 0
                        showCallout("HOME RUN! SENT FLYING!", 1)
                        spawnBurst(frogPos.x, frogPos.y + 1.3f, frogPos.z, 28, 1.0f, 0.58f, 0.20f)
                        spawnBurst(frogPos.x, frogPos.y + 1.3f, frogPos.z, 16, 1.0f, 0.92f, 0.50f)
                        soundEngine.playBatHit()
                        onHaptic(true)
                        screenShake = 1.1f
                        fovKick = 15f
                    }
                }
                if (s.swingProgress >= 1f) {
                    s.isSwinging = false
                    s.swingProgress = 0f
                    s.cooldown = 0.85f
                }
            } else if (hDist < 5.0f && dy < 4.0f && s.cooldown <= 0f) {
                s.isWindingUp = true
                s.windupProgress = 0f
            } else if (hDist in 4.6f..22.0f && onSameRoof) {
                // Sprint aggressively toward the player across the rooftop!
                val b = world.getBuildingById(s.buildingId)
                if (b != null) {
                    val safeLen = hDist.coerceAtLeast(0.01f)
                    val chaseSpeed = 12.8f
                    val nx = MathUtil.clamp(s.x + (dx / safeLen) * chaseSpeed * dt, b.minX + 1.4f, b.maxX - 1.4f)
                    val nz = MathUtil.clamp(s.z + (dz / safeLen) * chaseSpeed * dt, b.minZ + 1.4f, b.maxZ - 1.4f)
                    if (abs(nx - s.x) > 0.001f || abs(nz - s.z) > 0.001f) {
                        s.x = nx
                        s.z = nz
                        s.offsetX = nx - b.centerX
                        s.offsetZ = nz - b.centerZ
                        s.isChasing = true
                        s.runCycle += dt * 15f
                    }
                }
            }
        }
    }

    private fun updatePaparazzi(dt: Float) {
        if (worldTheme != WorldTheme.HOLLYWOOD) return
        for (i in 0 until world.paparazzi.size) {
            val p = world.paparazzi[i]
            if (p.flashTimer > 0f) p.flashTimer = (p.flashTimer - dt).coerceAtLeast(0f)
            if (p.cooldown > 0f) p.cooldown = (p.cooldown - dt).coerceAtLeast(0f)

            val dx = frogPos.x - p.x
            val dz = frogPos.z - p.z
            val hDist = sqrt(dx * dx + dz * dz)
            val dy = abs(frogPos.y - p.y)

            if (hDist < 28f) {
                val targetYaw = atan2(dx, dz) * MathUtil.RAD_TO_DEG
                p.yawDeg = MathUtil.lerpAngleDeg(p.yawDeg, targetYaw, (8f * dt).coerceAtMost(1f))
            }

            if (p.chargeProgress > 0f) {
                p.chargeProgress += dt / 0.65f
                if (p.chargeProgress >= 1f) {
                    p.chargeProgress = 0f
                    p.flashTimer = 0.28f
                    p.cooldown = 3.8f + rng.nextFloat() * 3.0f
                    if (hDist < 28f && dy < 14f) {
                        soundEngine.playCameraFlash()
                        cameraFlashBlind = maxOf(cameraFlashBlind, 0.92f)
                        showCallout("PAPARAZZI FLASH!", 0)
                        onHaptic(false)
                    }
                }
            } else if (p.cooldown <= 0f && hDist < 24f && dy < 12f) {
                p.chargeProgress = 0.01f
            }
        }
    }

    private fun updateLightningStrike(dt: Float) {
        if (worldTheme == WorldTheme.MOON || weatherType != WeatherType.STORM) {
            lightningStrike.active = false
            return
        }

        if (lightningStrike.active) {
            if (lightningStrike.warningTimer > 0f) {
                lightningStrike.warningTimer = (lightningStrike.warningTimer - dt).coerceAtLeast(0f)
                if (lightningStrike.warningTimer <= 0f) {
                    // Strike!
                    lightningStrike.boltTimer = 0.45f
                    lightningStrike.struckPlayer = false
                    lightningFlash = 1.0f
                    soundEngine.playLightningZap()
                    screenShake = maxOf(screenShake, 0.85f)
                    spawnBurst(lightningStrike.x, lightningStrike.y + 0.5f, lightningStrike.z, 24, 0.52f, 0.92f, 1.0f)

                    val hDist = sqrt(
                        (frogPos.x - lightningStrike.x) * (frogPos.x - lightningStrike.x) +
                            (frogPos.z - lightningStrike.z) * (frogPos.z - lightningStrike.z)
                    )
                    val dy = abs(frogPos.y - lightningStrike.y)
                    if (hDist < 3.8f && dy < 8.0f) {
                        lightningStrike.struckPlayer = true
                        if (shieldTimeLeft > 0f && shieldCharges > 0) {
                            shieldCharges--
                            if (shieldCharges <= 0) shieldTimeLeft = 0f
                            showCallout("SHIELDED!", 3)
                            spawnBurst(frogPos.x, frogPos.y + 1.5f, frogPos.z, 22, 0.28f, 0.92f, 1.0f)
                            onHaptic(true)
                        } else {
                            shockFlash = 0.90f
                            val ang = rng.nextFloat() * (PI * 2.0).toFloat()
                            frogVel.x = cos(ang) * 16f
                            frogVel.z = sin(ang) * 16f
                            frogVel.y = maxOf(frogVel.y, 20f)
                            isGrounded = false
                            isOnWall = false
                            wallMode = WallMode.NONE
                            timeLeft = (timeLeft - 5f).coerceAtLeast(0.5f)
                            showCallout("ZAPPED! -5s", 3)
                            spawnBurst(frogPos.x, frogPos.y + 1.4f, frogPos.z, 26, 0.60f, 0.96f, 1.0f)
                            onHaptic(true)
                        }
                    }
                }
            } else {
                lightningStrike.boltTimer = (lightningStrike.boltTimer - dt).coerceAtLeast(0f)
                if (lightningStrike.boltTimer <= 0f) {
                    lightningStrike.active = false
                    lightningStrikeCooldown = 5.5f + rng.nextFloat() * 5.0f
                }
            }
        } else {
            lightningStrikeCooldown -= dt
            if (lightningStrikeCooldown <= 0f) {
                val curB = world.getBuildingById(currentBuildingId) ?: world.playableBuildings.first()
                val offX = (rng.nextFloat() - 0.5f) * 9.0f
                val offZ = (rng.nextFloat() - 0.5f) * 9.0f
                val tx = MathUtil.clamp(frogPos.x + offX, curB.minX + 1.5f, curB.maxX - 1.5f)
                val tz = MathUtil.clamp(frogPos.z + offZ, curB.minZ + 1.5f, curB.maxZ - 1.5f)
                lightningStrike.active = true
                lightningStrike.x = tx
                lightningStrike.y = curB.height
                lightningStrike.z = tz
                lightningStrike.warningDuration = 1.25f
                lightningStrike.warningTimer = 1.25f
                lightningStrike.boltTimer = 0f
                lightningStrike.struckPlayer = false
            }
        }
    }

    private fun updateWeather(dt: Float) {
        weatherTimer += dt
        if (weatherTimer >= WEATHER_PHASE_DURATION) {
            weatherTimer -= WEATHER_PHASE_DURATION
            val values = WeatherType.entries
            weatherType = values[(weatherType.ordinal + 1) % values.size]
            if (weatherType == WeatherType.STORM) {
                lightningCooldown = 1.6f + rng.nextFloat() * 2.4f
                lightningStrikeCooldown = 3.2f + rng.nextFloat() * 2.8f
            }
        }

        val targetOvercast: Float
        val targetFog: Float
        val targetRain: Float
        val targetSnow: Float
        val targetR: Float
        val targetG: Float
        val targetB: Float

        when (worldTheme) {
            WorldTheme.MOON -> {
                targetOvercast = 0.0f
                targetFog = 0.06f
                targetRain = 0.0f
                targetSnow = 0.0f
                targetR = 0.04f; targetG = 0.06f; targetB = 0.13f
            }
            WorldTheme.HOLLYWOOD -> {
                when (weatherType) {
                    WeatherType.SUNNY -> { targetOvercast = 0.04f; targetFog = 0.10f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.44f; targetG = 0.25f; targetB = 0.29f }
                    WeatherType.CLOUDY -> { targetOvercast = 0.38f; targetFog = 0.42f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.34f; targetG = 0.26f; targetB = 0.32f }
                    WeatherType.RAIN -> { targetOvercast = 0.72f; targetFog = 0.50f; targetRain = 0.68f; targetSnow = 0.0f; targetR = 0.22f; targetG = 0.18f; targetB = 0.28f }
                    WeatherType.SNOW -> { targetOvercast = 0.64f; targetFog = 0.56f; targetRain = 0.0f; targetSnow = 0.85f; targetR = 0.36f; targetG = 0.35f; targetB = 0.44f }
                    WeatherType.STORM -> { targetOvercast = 0.94f; targetFog = 0.74f; targetRain = 0.96f; targetSnow = 0.0f; targetR = 0.14f; targetG = 0.12f; targetB = 0.22f }
                }
            }
            WorldTheme.VALHALLA -> {
                when (weatherType) {
                    WeatherType.SUNNY -> { targetOvercast = 0.05f; targetFog = 0.10f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.07f; targetG = 0.18f; targetB = 0.20f }
                    WeatherType.CLOUDY -> { targetOvercast = 0.38f; targetFog = 0.52f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.12f; targetG = 0.24f; targetB = 0.28f }
                    WeatherType.RAIN -> { targetOvercast = 0.68f; targetFog = 0.48f; targetRain = 0.64f; targetSnow = 0.0f; targetR = 0.06f; targetG = 0.15f; targetB = 0.22f }
                    WeatherType.SNOW -> { targetOvercast = 0.58f; targetFog = 0.54f; targetRain = 0.0f; targetSnow = 0.92f; targetR = 0.22f; targetG = 0.30f; targetB = 0.38f }
                    WeatherType.STORM -> { targetOvercast = 0.90f; targetFog = 0.68f; targetRain = 0.90f; targetSnow = 0.0f; targetR = 0.05f; targetG = 0.10f; targetB = 0.18f }
                }
            }
            WorldTheme.JAPAN -> {
                when (weatherType) {
                    WeatherType.SUNNY -> { targetOvercast = 0.0f; targetFog = 0.0f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.16f; targetG = 0.14f; targetB = 0.30f }
                    WeatherType.CLOUDY -> { targetOvercast = 0.42f; targetFog = 0.62f; targetRain = 0.0f; targetSnow = 0.0f; targetR = 0.24f; targetG = 0.27f; targetB = 0.38f }
                    WeatherType.RAIN -> { targetOvercast = 0.78f; targetFog = 0.52f; targetRain = 0.74f; targetSnow = 0.0f; targetR = 0.12f; targetG = 0.16f; targetB = 0.25f }
                    WeatherType.SNOW -> { targetOvercast = 0.62f; targetFog = 0.58f; targetRain = 0.0f; targetSnow = 0.88f; targetR = 0.28f; targetG = 0.32f; targetB = 0.44f }
                    WeatherType.STORM -> { targetOvercast = 0.96f; targetFog = 0.78f; targetRain = 1.0f; targetSnow = 0.0f; targetR = 0.09f; targetG = 0.12f; targetB = 0.20f }
                }
            }
        }

        overcast = MathUtil.smoothDamp(overcast, targetOvercast, 0.55f, dt)
        fogDensity = MathUtil.smoothDamp(fogDensity, targetFog, 0.55f, dt)
        rainIntensity = MathUtil.smoothDamp(rainIntensity, targetRain, 0.70f, dt)
        snowIntensity = MathUtil.smoothDamp(snowIntensity, targetSnow, 0.70f, dt)
        fogColorR = MathUtil.smoothDamp(fogColorR, targetR, 0.55f, dt)
        fogColorG = MathUtil.smoothDamp(fogColorG, targetG, 0.55f, dt)
        fogColorB = MathUtil.smoothDamp(fogColorB, targetB, 0.55f, dt)

        // Occasional ambient lightning flash + distant thunder during STORM (all non-lunar worlds)
        if (lightningFlash > 0f) {
            lightningFlash = (lightningFlash - dt * 2.9f).coerceAtLeast(0f)
        }
        if (worldTheme != WorldTheme.MOON && weatherType == WeatherType.STORM) {
            lightningCooldown -= dt
            if (lightningCooldown <= 0f) {
                lightningFlash = 0.78f + rng.nextFloat() * 0.22f
                lightningCooldown = 4.2f + rng.nextFloat() * 5.0f
                if (phase == GamePhase.PLAYING) {
                    soundEngine.playThunder()
                }
            }
        }
    }

    private fun showCallout(text: String, accentType: Int) {
        lastCallout = FloatingCallout(calloutSeq++, text, accentType)
        calloutTimer = 1.45f
    }

    private fun pushSnapshot() {
        val dx = fly.x - frogPos.x
        val dz = fly.z - frogPos.z
        val distM = sqrt(dx * dx + dz * dz).toInt()
        val worldAngleToFly = atan2(dx, -dz) * MathUtil.RAD_TO_DEG
        val relativeArrowDeg = MathUtil.normalizeAngleDeg(worldAngleToFly - camYawDeg)

        snapshot = HudSnapshot(
            phase = phase,
            worldTheme = worldTheme,
            timeLeft = timeLeft,
            maxTimeDisplay = MAX_TIME,
            fliesCaught = fliesCaught,
            bestFlies = bestFlies,
            combo = combo,
            bestCombo = bestCombo,
            totalCoins = totalCoins,
            lastRunCoins = lastRunCoins,
            trickCoinsThisRun = trickCoinsThisRun,
            totalFliesEver = totalFliesEver,
            selectedReptile = selectedReptile,
            unlockedGear = unlockedGear,
            loadout = loadout,
            jumpLevel = jumpLevel,
            speedLevel = speedLevel,
            grappleLevel = grappleLevel,
            wallRunLevel = wallRunLevel,
            rocketBootsStacks = rocketBootsStacks,
            shieldTimeLeft = shieldTimeLeft,
            shieldCharges = shieldCharges,
            airJumpsLeft = airJumpsLeft,
            maxAirJumps = getMaxAirJumps(),
            fliesTowardUpgrade = fliesCaught % 3,
            upgradeChoices = upgradeChoices,
            flyArrowAngleDeg = relativeArrowDeg,
            flyDistanceMeters = distM,
            flyHeightDiff = (fly.y - frogPos.y).toInt(),
            hasGrappleTarget = bestAnchor != null,
            isGrappling = isTongueActive,
            isGrounded = isGrounded,
            isOnWall = isOnWall,
            doubleJumpReady = airJumpsLeft > 0,
            citySpread = citySpread,
            activeBirdCount = birds.size,
            birdDangerLevel = birdDangerLevel,
            cameraFlashBlind = cameraFlashBlind,
            shockFlash = shockFlash,
            gameOverReason = gameOverReason,
            selectedUpgradeIndex = selectedUpgradeIndex,
            lastCallout = lastCallout,
            timeBonusFlash = timeBonusFlash,
            usingController = input.usingController,
            muted = soundEngine.muted,
            isNewBest = isNewBest,
            weatherType = weatherType
        )
    }
}
