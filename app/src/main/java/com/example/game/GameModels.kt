package com.example.game

enum class GamePhase {
    TITLE,
    PLAYING,
    UPGRADE_CHOICE,
    PAUSED,
    GAME_OVER
}

enum class WorldTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val gravityScale: Float,
    val accentHex: Long,
    val hasRain: Boolean
) {
    JAPAN("japan", "NEO TOKYO", "Neon Skyline", 1.0f, 0xFFFF3DA8, true),
    MOON("moon", "LUNAR CITY", "Low-Gravity", 0.58f, 0xFF4CE8FF, false),
    HOLLYWOOD("hollywood", "HOLLYWOOD", "Sunset Blvd", 0.96f, 0xFFFFB648, false),
    VALHALLA("valhalla", "VALHALLA", "Aurora Keep", 0.90f, 0xFF39FFAD, true)
}

enum class UpgradeType {
    STRONGER_JUMP,
    FASTER_MOVEMENT,
    FARTHER_GRAPPLE,
    WALL_RUNNER,
    ROCKET_BOOTS,
    BIRD_SHIELD
}

enum class ReptileCharacter(
    val id: String,
    val displayName: String,
    val tagline: String,
    val unlockAtFlies: Int,
    val swatchHex: Long
) {
    TREE_FROG("tree_frog", "TREE FROG", "Parkour Original", 0, 0xFF8BE024),
    CHAMELEON("chameleon", "CHAMELEON", "Crest & Spiral Tail", 5, 0xFF18D6B4),
    IGUANA("iguana", "IGUANA", "Spiky Crest & Dewlap", 12, 0xFF28B852),
    GATOR("gator", "GATOR", "Armored Jaw & Tail", 20, 0xFF4D7A32),
    KOMODO("komodo", "KOMODO", "Obsidian Monitor", 30, 0xFF5A6578),
    FRILLED_DRAGON("dragon", "DRAGON", "Crimson Frill & Horns", 45, 0xFFE83424)
}

enum class AirTrick(
    val label: String,
    val totalDeg: Float,
    val spinSpeed: Float,
    val bonusCoins: Int
) {
    FRONT_FLIP("FRONT FLIP", 360f, 920f, 8),
    BACKFLIP("BACKFLIP", 360f, 900f, 10),
    SPIN_360("360 WHIRLWIND", 360f, 980f, 9),
    BARREL_ROLL("BARREL ROLL", 360f, 940f, 10),
    CORKSCREW_720("CORKSCREW 720", 720f, 1280f, 16),
    SUPERMAN_DIVE("SUPERMAN DIVE", 360f, 520f, 12),
    STARFISH_FLIP("STARFISH FLIP", 360f, 800f, 14),
    CANNONBALL("CANNONBALL", 720f, 1340f, 15),
    AERIAL_SPLITS("AERIAL SPLITS", 360f, 600f, 13),
    MOONSAULT("MOONSAULT", 360f, 760f, 14),
    SIDE_FLIP("SIDE FLIP", 360f, 920f, 11),
    DOUBLE_FRONT("DOUBLE FRONT", 720f, 1360f, 18),
    HELIX_TWIST("HELIX TWIST", 720f, 1260f, 16),
    NINJA_KICK("NINJA KICK", 360f, 560f, 14)
}

enum class GearCategory(val label: String) {
    OUTFIT("OUTFIT"),
    SHORTS("SHORTS"),
    HAT("HAT"),
    GLOVES("GLOVES"),
    SHOES("SHOES")
}

data class GearItem(
    val id: String,
    val category: GearCategory,
    val name: String,
    val cost: Int,
    val swatchHex: Long
)

object GearCatalog {
    val items: List<GearItem> = listOf(
        // Outfits / Clothes
        GearItem("vest_orange", GearCategory.OUTFIT, "Surfer Vest", 0, 0xFFF04D1A),
        GearItem("vest_tokyo", GearCategory.OUTFIT, "Cyber Jacket", 150, 0xFF1CE2FF),
        GearItem("vest_lunar", GearCategory.OUTFIT, "Astro Suit", 240, 0xFFEAEFF8),
        GearItem("vest_holly", GearCategory.OUTFIT, "Gold Tux", 300, 0xFFFFC93C),
        GearItem("vest_valkyrie", GearCategory.OUTFIT, "Valkyrie Plate", 380, 0xFF2EDB96),

        // Shorts
        GearItem("shorts_none", GearCategory.SHORTS, "Board Trunks", 0, 0xFF2F6BD8),
        GearItem("shorts_tokyo", GearCategory.SHORTS, "Neon Cargo", 110, 0xFF1CE2FF),
        GearItem("shorts_denim", GearCategory.SHORTS, "Street Denim", 140, 0xFF3E6BA8),
        GearItem("shorts_lunar", GearCategory.SHORTS, "Astro Shorts", 170, 0xFFEAEFF8),
        GearItem("shorts_holly", GearCategory.SHORTS, "Gold Trunks", 230, 0xFFD82F48),
        GearItem("shorts_valk", GearCategory.SHORTS, "Norse Kilt", 280, 0xFF2EDB96),

        // Hats
        GearItem("hat_none", GearCategory.HAT, "No Hat", 0, 0xFF6B778D),
        GearItem("hat_bandana", GearCategory.HAT, "Ninja Band", 90, 0xFFE82848),
        GearItem("hat_shades", GearCategory.HAT, "Star Shades", 150, 0xFFFFC847),
        GearItem("hat_straw", GearCategory.HAT, "Ronin Kasa", 190, 0xFFD9B266),
        GearItem("hat_helmet", GearCategory.HAT, "Moon Dome", 240, 0xFF8BE7FF),
        GearItem("hat_viking", GearCategory.HAT, "Horned Helm", 320, 0xFFB8C4D4),

        // Gloves
        GearItem("gloves_none", GearCategory.GLOVES, "Bare Hands", 0, 0xFFFF7A18),
        GearItem("gloves_cyber", GearCategory.GLOVES, "Neon Mitts", 110, 0xFF28E0FF),
        GearItem("gloves_astro", GearCategory.GLOVES, "Lunar Gloves", 180, 0xFFEDF2FA),
        GearItem("gloves_gold", GearCategory.GLOVES, "Gold Brass", 240, 0xFFFFC938),
        GearItem("gloves_runic", GearCategory.GLOVES, "Frost Rune", 300, 0xFF32F2C0),

        // Shoes
        GearItem("shoes_none", GearCategory.SHOES, "Bare Feet", 0, 0xFFFF7A18),
        GearItem("shoes_sneaks", GearCategory.SHOES, "Street Kicks", 120, 0xFFEC3848),
        GearItem("shoes_tokyo", GearCategory.SHOES, "Neon Runners", 210, 0xFFFF40A8),
        GearItem("shoes_lunar", GearCategory.SHOES, "Moon Boots", 260, 0xFFDCE6F4),
        GearItem("shoes_valk", GearCategory.SHOES, "Wing Greaves", 340, 0xFFDAA438)
    )

    fun byCategory(category: GearCategory): List<GearItem> = items.filter { it.category == category }
    fun defaultIds(): Set<String> = items.filter { it.cost == 0 }.map { it.id }.toSet()
}

data class Loadout(
    val outfitId: String = "vest_orange",
    val shortsId: String = "shorts_none",
    val hatId: String = "hat_none",
    val glovesId: String = "gloves_none",
    val shoesId: String = "shoes_none"
)

enum class GameOverReason {
    NONE,
    FELL_TO_STREET,
    TIME_UP,
    EATEN_BY_BIRD
}

enum class BirdState {
    CIRCLING,
    LOCK_ON,
    DIVING,
    PULL_UP
}

enum class WeatherType {
    SUNNY,
    CLOUDY,
    RAIN,
    SNOW,
    STORM
}

enum class WallMode {
    NONE,
    WALL_SLIDE,
    WALL_RUN,
    WALL_CLIMB
}

data class Building(
    val id: Int,
    var centerX: Float,
    var centerZ: Float,
    val baseCenterX: Float,
    val baseCenterZ: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float,
    val roofColorR: Float,
    val roofColorG: Float,
    val roofColorB: Float,
    val windowSeed: Float,
    val accentColorIndex: Int, // -1 none, 0..3 theme accent
    val isPlayable: Boolean = true,
    val styleVariant: Int = 0
) {
    val minX: Float get() = centerX - halfW
    val maxX: Float get() = centerX + halfW
    val minZ: Float get() = centerZ - halfD
    val maxZ: Float get() = centerZ + halfD
}

enum class PropType {
    AC_UNIT,
    PENTHOUSE,
    WATER_TOWER,
    ANTENNA,
    BILLBOARD,
    SKYLIGHT,
    HELIPAD,
    TORII_ARCH,
    LUNAR_DOME,
    PALM_TREE,
    BRAZIER,
    MOVIE_BILLBOARD,
    SPOTLIGHT,
    SOLAR_ARRAY,
    SAT_DISH
}

data class RooftopProp(
    val type: PropType,
    var x: Float,
    val y: Float,
    var z: Float,
    val w: Float,
    val h: Float,
    val d: Float,
    val rotY: Float = 0f,
    val accentR: Float = 0.25f,
    val accentG: Float = 0.85f,
    val accentB: Float = 1.0f,
    val buildingId: Int = -1,
    val offsetX: Float = 0f,
    val offsetZ: Float = 0f
)

enum class AnchorType {
    PYLON,
    LEDGE
}

data class GrappleAnchor(
    val id: Int,
    var x: Float,
    val y: Float,
    var z: Float,
    val type: AnchorType = AnchorType.PYLON,
    val buildingId: Int = -1,
    val offsetX: Float = 0f,
    val offsetZ: Float = 0f
)

data class PredatorBird(
    val id: Int,
    var x: Float = 0f,
    var y: Float = 45f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var bankDeg: Float = 0f,
    var wingPhase: Float = 0f,
    var state: BirdState = BirdState.CIRCLING,
    var stateTimer: Float = 0f,
    var orbitAngle: Float = 0f,
    var orbitRadius: Float = 24f,
    var orbitSpeed: Float = 0.7f,
    var orbitHeightOffset: Float = 19f,
    var diveStartX: Float = 0f,
    var diveStartY: Float = 45f,
    var diveStartZ: Float = 0f,
    var diveTargetX: Float = 0f,
    var diveTargetY: Float = 26f,
    var diveTargetZ: Float = 0f,
    var diveWarningProgress: Float = 0f, // 0..1 while LOCK_ON or DIVING
    var awardedDodge: Boolean = false
)

data class RooftopSmasher(
    val id: Int,
    var x: Float,
    val y: Float,
    var z: Float,
    val buildingId: Int,
    var offsetX: Float,
    var offsetZ: Float,
    var yawDeg: Float = 0f,
    var windupProgress: Float = 0f, // 0..1 telegraph before swing
    var swingProgress: Float = 0f,  // 0..1 follow-through animation
    var cooldown: Float = 0f,
    var isWindingUp: Boolean = false,
    var isSwinging: Boolean = false,
    var hitThisSwing: Boolean = false,
    var isChasing: Boolean = false,
    var runCycle: Float = 0f
)

data class PaparazziNpc(
    val id: Int,
    var x: Float,
    val y: Float,
    var z: Float,
    val buildingId: Int,
    val offsetX: Float,
    val offsetZ: Float,
    var yawDeg: Float = 0f,
    var cooldown: Float = 1.5f,
    var chargeProgress: Float = 0f, // 0..1 brief red/white lens charge before flash
    var flashTimer: Float = 0f
)

data class LightningStrike(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 26f,
    var z: Float = 0f,
    var warningTimer: Float = 0f,
    var warningDuration: Float = 1.25f,
    var boltTimer: Float = 0f,
    var struckPlayer: Boolean = false
)

data class TrafficCar(
    var x: Float,
    var z: Float,
    val y: Float,
    val dirX: Float,
    val dirZ: Float,
    val speed: Float,
    val limit: Float,
    val colorIndex: Int = 0
)

data class CityMote(
    var x: Float,
    var y: Float,
    var z: Float,
    val phase: Float,
    val speed: Float,
    val colorType: Int
)

data class BurstParticle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.5f,
    var size: Float = 0.25f,
    var r: Float = 1f,
    var g: Float = 0.9f,
    var b: Float = 0.2f
)

data class FlyTarget(
    var x: Float = 0f,
    var y: Float = 26f,
    var z: Float = 0f,
    var baseY: Float = 26f,
    var buildingId: Int = 0,
    var hoverTime: Float = 0f,
    var spawnTime: Float = 0f
)

data class FloatingCallout(
    val id: Long,
    val text: String,
    val accentType: Int // 0 gold time, 1 pink grapple, 2 emerald combo/upgrade, 3 cyan tech
)

class InputState {
    // Touch virtual joystick (-1..1)
    @Volatile var touchMoveX: Float = 0f
    @Volatile var touchMoveY: Float = 0f
    @Volatile var touchJumpHeld: Boolean = false
    @Volatile var touchJumpQueued: Boolean = false
    @Volatile var touchGrappleQueued: Boolean = false
    @Volatile var touchCamDeltaYaw: Float = 0f
    @Volatile var touchCamDeltaPitch: Float = 0f

    // Gamepad state
    @Volatile var padMoveX: Float = 0f
    @Volatile var padMoveY: Float = 0f
    @Volatile var padLookX: Float = 0f
    @Volatile var padLookY: Float = 0f
    @Volatile var padJumpHeld: Boolean = false
    @Volatile var padJumpQueued: Boolean = false
    @Volatile var padGrappleQueued: Boolean = false

    // Keyboard state
    @Volatile var keyW: Boolean = false
    @Volatile var keyS: Boolean = false
    @Volatile var keyA: Boolean = false
    @Volatile var keyD: Boolean = false
    @Volatile var keyCamLeft: Boolean = false
    @Volatile var keyCamRight: Boolean = false
    @Volatile var keyJumpHeld: Boolean = false

    @Volatile var usingController: Boolean = false
    @Volatile var controllerName: String = ""

    fun clearQueued() {
        touchJumpQueued = false
        touchGrappleQueued = false
        padJumpQueued = false
        padGrappleQueued = false
        touchCamDeltaYaw = 0f
        touchCamDeltaPitch = 0f
    }

    fun clearAll() {
        touchMoveX = 0f
        touchMoveY = 0f
        touchJumpHeld = false
        padMoveX = 0f
        padMoveY = 0f
        padLookX = 0f
        padLookY = 0f
        padJumpHeld = false
        keyW = false
        keyS = false
        keyA = false
        keyD = false
        keyCamLeft = false
        keyCamRight = false
        keyJumpHeld = false
        clearQueued()
    }
}

data class HudSnapshot(
    val phase: GamePhase = GamePhase.TITLE,
    val worldTheme: WorldTheme = WorldTheme.JAPAN,
    val timeLeft: Float = 30f,
    val maxTimeDisplay: Float = 30f,
    val fliesCaught: Int = 0,
    val bestFlies: Int = 0,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val totalCoins: Int = 0,
    val lastRunCoins: Int = 0,
    val trickCoinsThisRun: Int = 0,
    val totalFliesEver: Int = 0,
    val selectedReptile: ReptileCharacter = ReptileCharacter.TREE_FROG,
    val unlockedGear: Set<String> = GearCatalog.defaultIds(),
    val loadout: Loadout = Loadout(),
    val jumpLevel: Int = 1,
    val speedLevel: Int = 1,
    val grappleLevel: Int = 1,
    val wallRunLevel: Int = 1,
    val rocketBootsStacks: Int = 0,
    val shieldTimeLeft: Float = 0f,
    val shieldCharges: Int = 0,
    val airJumpsLeft: Int = 1,
    val maxAirJumps: Int = 1,
    val fliesTowardUpgrade: Int = 0,
    val upgradeChoices: List<UpgradeType> = listOf(
        UpgradeType.STRONGER_JUMP,
        UpgradeType.FASTER_MOVEMENT,
        UpgradeType.FARTHER_GRAPPLE
    ),
    val flyArrowAngleDeg: Float = 0f,
    val flyDistanceMeters: Int = 0,
    val flyHeightDiff: Int = 0,
    val hasGrappleTarget: Boolean = false,
    val isGrappling: Boolean = false,
    val isGrounded: Boolean = true,
    val isOnWall: Boolean = false,
    val doubleJumpReady: Boolean = true,
    val citySpread: Float = 1.0f,
    val activeBirdCount: Int = 0,
    val birdDangerLevel: Float = 0f,
    val cameraFlashBlind: Float = 0f,
    val shockFlash: Float = 0f,
    val gameOverReason: GameOverReason = GameOverReason.NONE,
    val selectedUpgradeIndex: Int = 1,
    val lastCallout: FloatingCallout? = null,
    val timeBonusFlash: Float = 0f,
    val usingController: Boolean = false,
    val muted: Boolean = false,
    val isNewBest: Boolean = false,
    val weatherType: WeatherType = WeatherType.SUNNY
)
