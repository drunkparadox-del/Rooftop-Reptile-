package com.example.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class CityWorld {
    companion object {
        const val STREET_Y = 0f
        const val KILL_Y = 1.6f
        const val GRID_HALF = 3 // 7x7 playable city blocks = 49 buildings
        const val CELL_SPACING = 23.5f
    }

    val buildings = ArrayList<Building>(96)
    val playableBuildings = ArrayList<Building>(49)
    val props = ArrayList<RooftopProp>(180)
    val anchors = ArrayList<GrappleAnchor>(90)
    val cars = ArrayList<TrafficCar>(44)
    val motes = ArrayList<CityMote>(64)
    private val buildingMap = HashMap<Int, Building>(96)
    var currentSpread: Float = 1.0f
        private set
    var theme: WorldTheme = WorldTheme.JAPAN
        private set

    init {
        buildCity(WorldTheme.JAPAN)
    }

    fun rebuildForTheme(newTheme: WorldTheme) {
        if (theme == newTheme && buildings.isNotEmpty()) return
        theme = newTheme
        buildings.clear()
        playableBuildings.clear()
        props.clear()
        anchors.clear()
        cars.clear()
        motes.clear()
        buildingMap.clear()
        currentSpread = 1.0f
        buildCity(newTheme)
    }

    private fun buildCity(worldTheme: WorldTheme) {
        val rng = Random(4207 + worldTheme.ordinal * 313)
        var nextBuildingId = 1
        var nextAnchorId = 1

        // Bespoke architectural palettes per world (baseRGB, roofRGB)
        val palettes = when (worldTheme) {
            WorldTheme.JAPAN -> arrayOf(
                floatArrayOf(0.14f, 0.16f, 0.28f, 0.20f, 0.22f, 0.34f), // Midnight steel
                floatArrayOf(0.24f, 0.15f, 0.26f, 0.30f, 0.20f, 0.32f), // Neon plum concrete
                floatArrayOf(0.12f, 0.18f, 0.26f, 0.18f, 0.26f, 0.34f), // Shinjuku glass
                floatArrayOf(0.28f, 0.16f, 0.18f, 0.34f, 0.22f, 0.24f), // Crimson lacquer trim
                floatArrayOf(0.16f, 0.16f, 0.22f, 0.24f, 0.24f, 0.30f)  // Rain slate
            )
            WorldTheme.MOON -> arrayOf(
                floatArrayOf(0.42f, 0.45f, 0.52f, 0.52f, 0.56f, 0.64f), // Titanium hull
                floatArrayOf(0.56f, 0.58f, 0.64f, 0.68f, 0.70f, 0.76f), // Pearl lunar ceramic
                floatArrayOf(0.28f, 0.34f, 0.44f, 0.36f, 0.44f, 0.56f), // Orbital slate
                floatArrayOf(0.36f, 0.40f, 0.48f, 0.46f, 0.50f, 0.60f), // Brushed alloy
                floatArrayOf(0.48f, 0.46f, 0.42f, 0.58f, 0.56f, 0.52f)  // Gold foil module
            )
            WorldTheme.HOLLYWOOD -> arrayOf(
                floatArrayOf(0.44f, 0.28f, 0.24f, 0.50f, 0.34f, 0.28f), // Terracotta stucco
                floatArrayOf(0.48f, 0.38f, 0.30f, 0.56f, 0.46f, 0.38f), // Sunset sandstone
                floatArrayOf(0.34f, 0.26f, 0.34f, 0.42f, 0.32f, 0.42f), // Dusk art-deco plum
                floatArrayOf(0.52f, 0.42f, 0.34f, 0.60f, 0.50f, 0.42f), // Palm cream condo
                floatArrayOf(0.26f, 0.30f, 0.38f, 0.34f, 0.38f, 0.46f)  // Century glass
            )
            WorldTheme.VALHALLA -> arrayOf(
                floatArrayOf(0.16f, 0.19f, 0.25f, 0.26f, 0.30f, 0.34f), // Obsidian fjord stone
                floatArrayOf(0.24f, 0.22f, 0.20f, 0.36f, 0.32f, 0.26f), // Gilded basalt
                floatArrayOf(0.14f, 0.22f, 0.26f, 0.22f, 0.32f, 0.36f), // Glacial granite
                floatArrayOf(0.28f, 0.24f, 0.18f, 0.40f, 0.34f, 0.24f), // Bronze keep
                floatArrayOf(0.20f, 0.20f, 0.28f, 0.30f, 0.30f, 0.40f)  // Storm marble
            )
        }

        // 7x7 playable rooftop parkour district
        for (gx in -GRID_HALF..GRID_HALF) {
            for (gz in -GRID_HALF..GRID_HALF) {
                val isStart = (gx == 0 && gz == 0)
                val distFromCenter = kotlin.math.sqrt((gx * gx + gz * gz).toFloat())

                val halfW = if (isStart) 8.4f else 5.8f + rng.nextFloat() * 2.8f
                val halfD = if (isStart) 8.4f else 5.8f + rng.nextFloat() * 2.8f
                val cx = gx * CELL_SPACING + (if (isStart) 0f else (rng.nextFloat() - 0.5f) * 2.6f)
                val cz = gz * CELL_SPACING + (if (isStart) 0f else (rng.nextFloat() - 0.5f) * 2.6f)

                val height = when {
                    isStart -> 26f
                    // Create dramatic hero contrast right around the starting block!
                    gx == 0 && gz == -1 -> 46f
                    gx == 1 && gz == -1 -> 17f
                    gx == -1 && gz == -1 -> 58f
                    gx == 1 && gz == 0 -> 34f
                    gx == -1 && gz == 0 -> 15f
                    gx == 0 && gz == 1 -> 52f
                    else -> {
                        val roll = rng.nextFloat()
                        when {
                            roll < 0.24f -> 14f + rng.nextFloat() * 9f   // Low-rise rooftops (canyon dips!)
                            roll < 0.56f -> 24f + rng.nextFloat() * 14f  // Standard mid-rises
                            roll < 0.84f -> 40f + rng.nextFloat() * 18f  // Tall skyscrapers (wall-climb playgrounds!)
                            else -> 60f + rng.nextFloat() * 16f          // Mega landmark supertalls!
                        }
                    }
                }

                val pal = palettes[rng.nextInt(palettes.size)]
                val accent = when {
                    isStart -> 0 // Cyan neon trim around hero start rooftop
                    rng.nextFloat() < 0.58f -> rng.nextInt(4)
                    else -> -1
                }

                val b = Building(
                    id = nextBuildingId++,
                    centerX = cx,
                    centerZ = cz,
                    baseCenterX = cx,
                    baseCenterZ = cz,
                    halfW = halfW,
                    halfD = halfD,
                    height = height,
                    colorR = pal[0],
                    colorG = pal[1],
                    colorB = pal[2],
                    roofColorR = pal[3],
                    roofColorG = pal[4],
                    roofColorB = pal[5],
                    windowSeed = rng.nextFloat() * 100f,
                    accentColorIndex = accent,
                    isPlayable = true
                )
                buildings.add(b)
                playableBuildings.add(b)
                buildingMap[b.id] = b

                // Rooftop details (keep center of start building clear)
                populateRooftopProps(b, isStart, rng)

                // Place glowing grapple anchor pylons on most rooftops for fluid traversal
                val anchorCount = if (isStart) 2 else if (rng.nextFloat() < 0.85f) 1 else 0
                for (a in 0 until anchorCount) {
                    val cornerSignX = if (rng.nextBoolean()) 1f else -1f
                    val cornerSignZ = if (rng.nextBoolean()) 1f else -1f
                    val offX = cornerSignX * (b.halfW - 1.3f)
                    val offZ = cornerSignZ * (b.halfD - 1.3f)
                    val ax = b.centerX + offX
                    val az = b.centerZ + offZ
                    val poleHeight = 3.8f + rng.nextFloat() * 2.0f
                    anchors.add(
                        GrappleAnchor(
                            id = nextAnchorId++,
                            x = ax,
                            y = b.height + poleHeight,
                            z = az,
                            type = AnchorType.PYLON,
                            buildingId = b.id,
                            offsetX = offX,
                            offsetZ = offZ
                        )
                    )
                }
            }
        }

        // Distant silhouette skyline ring so the city stretches dramatically to the horizon
        val ringCount = 34
        for (i in 0 until ringCount) {
            val angle = (i.toFloat() / ringCount) * (Math.PI * 2.0).toFloat()
            val radius = 108f + rng.nextFloat() * 44f
            val cx = cos(angle) * radius
            val cz = sin(angle) * radius
            val hw = 7f + rng.nextFloat() * 8f
            val hd = 7f + rng.nextFloat() * 8f
            val h = when (i % 5) {
                0 -> 78f + rng.nextFloat() * 34f  // Dramatic distant mega-spires
                1 -> 26f + rng.nextFloat() * 16f  // Deep skyline gaps
                else -> 40f + rng.nextFloat() * 36f
            }
            val pal = palettes[rng.nextInt(palettes.size)]
            val distantB = Building(
                id = nextBuildingId++,
                centerX = cx,
                centerZ = cz,
                baseCenterX = cx,
                baseCenterZ = cz,
                halfW = hw,
                halfD = hd,
                height = h,
                colorR = pal[0] * 0.78f,
                colorG = pal[1] * 0.78f,
                colorB = pal[2] * 0.88f,
                roofColorR = pal[3] * 0.78f,
                roofColorG = pal[4] * 0.78f,
                roofColorB = pal[5] * 0.88f,
                windowSeed = rng.nextFloat() * 100f,
                accentColorIndex = if (rng.nextFloat() < 0.3f) rng.nextInt(3) else -1,
                isPlayable = false
            )
            buildings.add(distantB)
            buildingMap[distantB.id] = distantB
            // Tall aviation beacons on distant spires
            if (h > 64f) {
                props.add(
                    RooftopProp(
                        type = PropType.ANTENNA,
                        x = cx,
                        y = h,
                        z = cz,
                        w = 0.45f,
                        h = 10f + rng.nextFloat() * 6f,
                        d = 0.45f,
                        accentR = 1f,
                        accentG = 0.16f,
                        accentB = 0.2f,
                        buildingId = distantB.id,
                        offsetX = 0f,
                        offsetZ = 0f
                    )
                )
            }
        }

        // Moving street traffic far below along the dark canyon avenues between blocks
        val avenueOffsets = floatArrayOf(-58.75f, -35.25f, -11.75f, 11.75f, 35.25f, 58.75f)
        for (av in avenueOffsets) {
            // North-South cars
            for (c in 0 until 3) {
                val forward = (c % 2 == 0)
                val lane = if (forward) 1.8f else -1.8f
                cars.add(
                    TrafficCar(
                        x = av + lane,
                        z = -90f + rng.nextFloat() * 180f,
                        y = 0.65f,
                        dirX = 0f,
                        dirZ = if (forward) 1f else -1f,
                        speed = 14f + rng.nextFloat() * 16f,
                        limit = 96f,
                        colorIndex = rng.nextInt(5)
                    )
                )
            }
            // East-West cars
            for (c in 0 until 3) {
                val forward = (c % 2 == 0)
                val lane = if (forward) 1.8f else -1.8f
                cars.add(
                    TrafficCar(
                        x = -90f + rng.nextFloat() * 180f,
                        z = av + lane,
                        y = 0.65f,
                        dirX = if (forward) 1f else -1f,
                        dirZ = 0f,
                        speed = 14f + rng.nextFloat() * 16f,
                        limit = 96f,
                        colorIndex = rng.nextInt(5)
                    )
                )
            }
        }

        // Ambient warm floating city fireflies / dusk motes
        for (i in 0 until 58) {
            motes.add(
                CityMote(
                    x = (rng.nextFloat() - 0.5f) * 140f,
                    y = 14f + rng.nextFloat() * 44f,
                    z = (rng.nextFloat() - 0.5f) * 140f,
                    phase = rng.nextFloat() * 6.28f,
                    speed = 0.45f + rng.nextFloat() * 0.7f,
                    colorType = rng.nextInt(3)
                )
            )
        }
    }

    private fun populateRooftopProps(b: Building, isStart: Boolean, rng: Random) {
        if (isStart) {
            val ox1 = -b.halfW + 2.0f
            val oz1 = -b.halfD + 2.0f
            props.add(
                RooftopProp(
                    type = PropType.AC_UNIT,
                    x = b.centerX + ox1,
                    y = b.height,
                    z = b.centerZ + oz1,
                    w = 2.0f, h = 1.2f, d = 1.5f,
                    buildingId = b.id, offsetX = ox1, offsetZ = oz1
                )
            )
            val ox2 = b.halfW - 1.4f
            val oz2 = -b.halfD + 1.4f
            props.add(
                RooftopProp(
                    type = PropType.ANTENNA,
                    x = b.centerX + ox2,
                    y = b.height,
                    z = b.centerZ + oz2,
                    w = 0.25f, h = 6.5f, d = 0.25f,
                    accentR = 1f, accentG = 0.18f, accentB = 0.25f,
                    buildingId = b.id, offsetX = ox2, offsetZ = oz2
                )
            )
            return
        }

        // Stairwell penthouse on many roofs
        if (rng.nextFloat() < 0.56f && b.halfW > 6.2f) {
            val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.75f)
            val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.75f)
            props.add(
                RooftopProp(
                    type = PropType.PENTHOUSE,
                    x = b.centerX + ox,
                    y = b.height,
                    z = b.centerZ + oz,
                    w = 2.8f + rng.nextFloat() * 1.4f,
                    h = 2.2f + rng.nextFloat() * 1.1f,
                    d = 2.6f + rng.nextFloat() * 1.2f,
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // Classic wooden water tower on varied low/mid roofs
        if (rng.nextFloat() < 0.36f && b.height < 48f) {
            val sx = if (rng.nextBoolean()) 1f else -1f
            val sz = if (rng.nextBoolean()) 1f else -1f
            val ox = sx * (b.halfW * 0.45f)
            val oz = sz * (b.halfD * 0.45f)
            props.add(
                RooftopProp(
                    type = PropType.WATER_TOWER,
                    x = b.centerX + ox,
                    y = b.height,
                    z = b.centerZ + oz,
                    w = 2.6f, h = 4.6f, d = 2.6f,
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // AC boxes
        val acCount = rng.nextInt(3)
        for (i in 0 until acCount) {
            val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 1.15f)
            val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 1.15f)
            props.add(
                RooftopProp(
                    type = PropType.AC_UNIT,
                    x = b.centerX + ox,
                    y = b.height,
                    z = b.centerZ + oz,
                    w = 1.6f + rng.nextFloat() * 0.9f,
                    h = 0.9f + rng.nextFloat() * 0.5f,
                    d = 1.4f + rng.nextFloat() * 0.7f,
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // Radio spire with blinking red beacon
        if (rng.nextFloat() < 0.45f) {
            val sx = if (rng.nextBoolean()) 1f else -1f
            val sz = if (rng.nextBoolean()) 1f else -1f
            val ox = sx * (b.halfW - 1.5f)
            val oz = sz * (b.halfD - 1.5f)
            props.add(
                RooftopProp(
                    type = PropType.ANTENNA,
                    x = b.centerX + ox,
                    y = b.height,
                    z = b.centerZ + oz,
                    w = 0.25f, h = 5.5f + rng.nextFloat() * 4.5f, d = 0.25f,
                    accentR = 1f, accentG = 0.16f, accentB = 0.22f,
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // Glowing rooftop neon billboard sign for urban life
        if (rng.nextFloat() < 0.28f) {
            val accentRGB = when (rng.nextInt(4)) {
                0 -> floatArrayOf(0.20f, 0.92f, 1.0f)   // Cyan
                1 -> floatArrayOf(1.0f, 0.28f, 0.65f)   // Hot magenta
                2 -> floatArrayOf(1.0f, 0.84f, 0.18f)   // Taxi gold
                else -> floatArrayOf(0.22f, 0.98f, 0.50f) // Neon lime
            }
            val side = rng.nextInt(2)
            val rotY = if (side == 0) 0f else 90f
            val ox = if (side == 0) 0f else (if (rng.nextBoolean()) 1f else -1f) * (b.halfW - 0.8f)
            val oz = if (side == 0) (if (rng.nextBoolean()) 1f else -1f) * (b.halfD - 0.8f) else 0f
            props.add(
                RooftopProp(
                    type = PropType.BILLBOARD,
                    x = b.centerX + ox,
                    y = b.height + 2.1f,
                    z = b.centerZ + oz,
                    w = 4.8f, h = 2.1f, d = 0.35f,
                    rotY = rotY,
                    accentR = accentRGB[0],
                    accentG = accentRGB[1],
                    accentB = accentRGB[2],
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // Lit glass atrium skylights for realistic rooftop depth
        if (rng.nextFloat() < 0.36f && b.halfW > 6.1f) {
            val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.6f)
            val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.6f)
            props.add(
                RooftopProp(
                    type = PropType.SKYLIGHT,
                    x = b.centerX + ox,
                    y = b.height,
                    z = b.centerZ + oz,
                    w = 2.6f + rng.nextFloat() * 1.4f,
                    h = 0.72f,
                    d = 2.0f + rng.nextFloat() * 1.2f,
                    accentR = if (rng.nextBoolean()) 1.0f else 0.48f,
                    accentG = if (rng.nextBoolean()) 0.80f else 0.86f,
                    accentB = if (rng.nextBoolean()) 0.46f else 1.0f,
                    buildingId = b.id, offsetX = ox, offsetZ = oz
                )
            )
        }

        // Signature landmark rooftop prop per world!
        when (theme) {
            WorldTheme.JAPAN -> if (rng.nextFloat() < 0.42f && b.halfW > 6.2f) {
                val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.45f)
                val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.45f)
                props.add(
                    RooftopProp(
                        type = PropType.TORII_ARCH,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 4.2f, h = 4.0f, d = 0.8f,
                        rotY = if (rng.nextBoolean()) 0f else 90f,
                        accentR = 0.94f, accentG = 0.16f, accentB = 0.22f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            WorldTheme.MOON -> if (rng.nextFloat() < 0.46f && b.halfW > 6.0f) {
                val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.35f)
                val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.35f)
                props.add(
                    RooftopProp(
                        type = PropType.LUNAR_DOME,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 3.2f + rng.nextFloat() * 1.4f, h = 2.6f, d = 3.2f + rng.nextFloat() * 1.4f,
                        accentR = 0.35f, accentG = 0.90f, accentB = 1.0f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            WorldTheme.HOLLYWOOD -> if (rng.nextFloat() < 0.55f) {
                val sx = if (rng.nextBoolean()) 1f else -1f
                val sz = if (rng.nextBoolean()) 1f else -1f
                val ox = sx * (b.halfW - 1.8f)
                val oz = sz * (b.halfD - 1.8f)
                props.add(
                    RooftopProp(
                        type = PropType.PALM_TREE,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 2.8f, h = 5.4f + rng.nextFloat() * 1.8f, d = 2.8f,
                        accentR = 0.22f, accentG = 0.68f, accentB = 0.26f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            WorldTheme.VALHALLA -> if (rng.nextFloat() < 0.58f) {
                val sx = if (rng.nextBoolean()) 1f else -1f
                val sz = if (rng.nextBoolean()) 1f else -1f
                val ox = sx * (b.halfW - 2.0f)
                val oz = sz * (b.halfD - 2.0f)
                props.add(
                    RooftopProp(
                        type = PropType.BRAZIER,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 1.5f, h = 2.2f, d = 1.5f,
                        accentR = 0.25f, accentG = 1.0f, accentB = 0.72f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
        }

        // Iconic skyscraper helipads on broad tall towers
        if (b.halfW >= 7.2f && b.halfD >= 7.2f && b.height >= 42f && rng.nextFloat() < 0.55f) {
            props.add(
                RooftopProp(
                    type = PropType.HELIPAD,
                    x = b.centerX,
                    y = b.height + 0.08f,
                    z = b.centerZ,
                    w = 4.6f,
                    h = 0.14f,
                    d = 4.6f,
                    accentR = 1.0f,
                    accentG = 0.84f,
                    accentB = 0.18f,
                    buildingId = b.id, offsetX = 0f, offsetZ = 0f
                )
            )
        }
    }

    /**
     * Smoothly spreads all buildings outward relative to their base grid positions,
     * keeping every rooftop prop and grapple anchor attached.
     */
    fun applyCitySpread(spread: Float) {
        if (abs(spread - currentSpread) < 0.0005f) return
        currentSpread = spread
        for (i in 0 until buildings.size) {
            val b = buildings[i]
            b.centerX = b.baseCenterX * spread
            b.centerZ = b.baseCenterZ * spread
        }
        for (i in 0 until props.size) {
            val p = props[i]
            val b = buildingMap[p.buildingId] ?: continue
            p.x = b.centerX + p.offsetX
            p.z = b.centerZ + p.offsetZ
        }
        for (i in 0 until anchors.size) {
            val a = anchors[i]
            val b = buildingMap[a.buildingId] ?: continue
            a.x = b.centerX + a.offsetX
            a.z = b.centerZ + a.offsetZ
        }
    }

    fun getBuildingById(id: Int): Building? = buildingMap[id]

    fun updateTrafficAndMotes(dt: Float, elapsedTime: Float) {
        for (i in 0 until cars.size) {
            val car = cars[i]
            car.x += car.dirX * car.speed * dt
            car.z += car.dirZ * car.speed * dt
            if (car.dirX > 0f && car.x > car.limit) car.x = -car.limit
            if (car.dirX < 0f && car.x < -car.limit) car.x = car.limit
            if (car.dirZ > 0f && car.z > car.limit) car.z = -car.limit
            if (car.dirZ < 0f && car.z < -car.limit) car.z = car.limit
        }
        for (i in 0 until motes.size) {
            val m = motes[i]
            m.y += sin(elapsedTime * m.speed + m.phase) * 0.45f * dt
        }
    }

    /**
     * Finds the rooftop height directly underneath XZ if inside a building footprint.
     */
    fun findBuildingUnder(x: Float, z: Float, pad: Float = 0.25f): Building? {
        var best: Building? = null
        var bestH = -1f
        for (i in 0 until playableBuildings.size) {
            val b = playableBuildings[i]
            if (x >= b.minX - pad && x <= b.maxX + pad &&
                z >= b.minZ - pad && z <= b.maxZ + pad
            ) {
                if (b.height > bestH) {
                    bestH = b.height
                    best = b
                }
            }
        }
        return best
    }

    /**
     * Finds a fair target building for the next single fly spawn.
     */
    fun pickNextFlyBuilding(currentBuildingId: Int, frogX: Float, frogZ: Float, fliesCaught: Int): Building {
        val minDist = 18f
        val maxDist = (38f + fliesCaught * 2.2f).coerceAtMost(66f)
        val candidates = playableBuildings.filter { b ->
            if (b.id == currentBuildingId) return@filter false
            val dx = b.centerX - frogX
            val dz = b.centerZ - frogZ
            val d = kotlin.math.sqrt(dx * dx + dz * dz)
            d in minDist..maxDist
        }
        val pool = if (candidates.isNotEmpty()) candidates else playableBuildings.filter { it.id != currentBuildingId }
        return pool.random()
    }

    fun getAccentRgb(index: Int): FloatArray = when (theme) {
        WorldTheme.JAPAN -> when (index) {
            0 -> floatArrayOf(1.0f, 0.24f, 0.66f)   // Sakura Neon Pink
            1 -> floatArrayOf(0.18f, 0.92f, 1.0f)   // Electric Cyan
            2 -> floatArrayOf(1.0f, 0.80f, 0.22f)   // Lantern Gold
            else -> floatArrayOf(0.95f, 0.26f, 0.30f) // Torii Red
        }
        WorldTheme.MOON -> when (index) {
            0 -> floatArrayOf(0.28f, 0.92f, 1.0f)
            1 -> floatArrayOf(0.86f, 0.94f, 1.0f)
            2 -> floatArrayOf(0.38f, 0.64f, 1.0f)
            else -> floatArrayOf(1.0f, 0.82f, 0.28f)
        }
        WorldTheme.HOLLYWOOD -> when (index) {
            0 -> floatArrayOf(1.0f, 0.72f, 0.22f)   // Studio Gold
            1 -> floatArrayOf(1.0f, 0.42f, 0.38f)   // Sunset Coral
            2 -> floatArrayOf(0.96f, 0.88f, 0.56f)  // Champagne
            else -> floatArrayOf(1.0f, 0.36f, 0.64f) // Neon Sign Pink
        }
        WorldTheme.VALHALLA -> when (index) {
            0 -> floatArrayOf(0.22f, 1.0f, 0.68f)   // Aurora Emerald
            1 -> floatArrayOf(0.96f, 0.78f, 0.24f)  // Odin Gold
            2 -> floatArrayOf(0.32f, 0.84f, 1.0f)   // Bifrost Ice
            else -> floatArrayOf(0.72f, 0.46f, 1.0f) // Rune Violet
        }
    }

    fun distanceToBuildingEdgeXZ(x: Float, z: Float, b: Building): Float {
        val dx = abs(x - b.centerX) - b.halfW
        val dz = abs(z - b.centerZ) - b.halfD
        return maxOf(dx, dz)
    }
}
