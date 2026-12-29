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
    val smashers = ArrayList<RooftopSmasher>(24)
    val paparazzi = ArrayList<PaparazziNpc>(24)
    private val buildingMap = HashMap<Int, Building>(96)
    var currentSpread: Float = 1.0f
        private set
    var cellSpacing: Float = CELL_SPACING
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
        smashers.clear()
        paparazzi.clear()
        buildingMap.clear()
        currentSpread = 1.0f
        buildCity(newTheme)
    }

    private fun buildCity(worldTheme: WorldTheme) {
        val rng = Random(4207 + worldTheme.ordinal * 313)
        var nextBuildingId = 1
        var nextAnchorId = 1
        var nextSmasherId = 1
        var nextPaparazziId = 1

        // Only Neo Tokyo and Hollywood tower high up in the sky; Valhalla and Lunar focus on horizontal building spacing near ground level!
        val isGroundLevelWorld = (worldTheme == WorldTheme.VALHALLA || worldTheme == WorldTheme.MOON)
        cellSpacing = if (isGroundLevelWorld) 26.2f else CELL_SPACING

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
                floatArrayOf(0.84f, 0.87f, 0.84f, 0.90f, 0.93f, 0.90f), // Cream-mint retro outpost hull
                floatArrayOf(0.80f, 0.85f, 0.90f, 0.88f, 0.92f, 0.96f), // Crisp lunar white ceramic
                floatArrayOf(0.70f, 0.82f, 0.84f, 0.80f, 0.89f, 0.91f), // Pale teal colony composite
                floatArrayOf(0.68f, 0.72f, 0.78f, 0.78f, 0.82f, 0.88f), // Brushed silver-titanium hull
                floatArrayOf(0.86f, 0.85f, 0.77f, 0.92f, 0.91f, 0.83f)  // Warm ivory habitat pod
            )
            WorldTheme.HOLLYWOOD -> arrayOf(
                floatArrayOf(0.44f, 0.28f, 0.24f, 0.50f, 0.34f, 0.28f), // Terracotta stucco
                floatArrayOf(0.48f, 0.38f, 0.30f, 0.56f, 0.46f, 0.38f), // Sunset sandstone
                floatArrayOf(0.34f, 0.26f, 0.34f, 0.42f, 0.32f, 0.42f), // Dusk art-deco plum
                floatArrayOf(0.52f, 0.42f, 0.34f, 0.60f, 0.50f, 0.42f), // Palm cream condo
                floatArrayOf(0.26f, 0.30f, 0.38f, 0.34f, 0.38f, 0.46f)  // Century glass
            )
            WorldTheme.VALHALLA -> arrayOf(
                floatArrayOf(0.13f, 0.14f, 0.17f, 0.17f, 0.19f, 0.22f), // Charcoal stave timber + dark slate
                floatArrayOf(0.14f, 0.15f, 0.18f, 0.28f, 0.44f, 0.17f), // Black timber + mossy green-gold turf roof
                floatArrayOf(0.16f, 0.17f, 0.20f, 0.20f, 0.22f, 0.26f), // Weathered fjord timber + charcoal roof
                floatArrayOf(0.14f, 0.14f, 0.16f, 0.36f, 0.42f, 0.19f), // Black timber + olive-gold sod roof
                floatArrayOf(0.12f, 0.13f, 0.16f, 0.16f, 0.18f, 0.21f)  // Deep ironwood timber + dark roof
            )
        }

        // 7x7 playable rooftop parkour district
        for (gx in -GRID_HALF..GRID_HALF) {
            for (gz in -GRID_HALF..GRID_HALF) {
                val isStart = (gx == 0 && gz == 0)

                val halfW = if (isGroundLevelWorld) {
                    if (isStart) 7.6f else 5.2f + rng.nextFloat() * 2.2f
                } else {
                    if (isStart) 8.4f else 5.8f + rng.nextFloat() * 2.8f
                }
                val halfD = if (isGroundLevelWorld) {
                    if (isStart) 7.6f else 5.2f + rng.nextFloat() * 2.2f
                } else {
                    if (isStart) 8.4f else 5.8f + rng.nextFloat() * 2.8f
                }
                val jitter = if (isGroundLevelWorld) 3.0f else 2.6f
                val cx = gx * cellSpacing + (if (isStart) 0f else (rng.nextFloat() - 0.5f) * jitter)
                val cz = gz * cellSpacing + (if (isStart) 0f else (rng.nextFloat() - 0.5f) * jitter)

                val height = if (isGroundLevelWorld) {
                    // Low ground-level village halls / lunar outpost modules: height stays modest, horizontal spacing is the challenge!
                    when {
                        isStart -> 8.2f
                        else -> 6.8f + rng.nextFloat() * 3.8f
                    }
                } else {
                    // Skyscraper high-rise metropolis (Neo Tokyo & Hollywood): towering elevation contrast!
                    when {
                        isStart -> 26f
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
                }

                val styleVariant = if (isStart) 0 else rng.nextInt(5)
                val palIndex = if (worldTheme == WorldTheme.VALHALLA && styleVariant == 1) {
                    1 // Turf-roof longhouse always gets lush green-gold turf roof palette!
                } else {
                    rng.nextInt(palettes.size)
                }
                val pal = palettes[palIndex]
                val accent = when {
                    isStart -> 0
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
                    isPlayable = true,
                    styleVariant = styleVariant
                )
                buildings.add(b)
                playableBuildings.add(b)
                buildingMap[b.id] = b

                // Rooftop details (keep center of start building clear)
                populateRooftopProps(b, isStart, rng)

                // Spawn baseball batter enemies (bats only!) on ~32% of non-start rooftops
                if (!isStart && rng.nextFloat() < 0.32f && b.halfW >= 5.2f) {
                    val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.72f)
                    val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.72f)
                    smashers.add(
                        RooftopSmasher(
                            id = nextSmasherId++,
                            x = b.centerX + ox,
                            y = b.height,
                            z = b.centerZ + oz,
                            buildingId = b.id,
                            offsetX = ox,
                            offsetZ = oz,
                            yawDeg = rng.nextFloat() * 360f,
                            cooldown = rng.nextFloat() * 0.4f
                        )
                    )
                }

                // Spawn Hollywood Paparazzi NPCs on rooftops to flash cameras and temporarily blind the frog!
                if (!isStart && worldTheme == WorldTheme.HOLLYWOOD && rng.nextFloat() < 0.44f && b.halfW >= 5.8f) {
                    val sx = if (rng.nextBoolean()) 1f else -1f
                    val sz = if (rng.nextBoolean()) 1f else -1f
                    val ox = sx * (b.halfW - 2.3f)
                    val oz = sz * (b.halfD - 2.3f)
                    paparazzi.add(
                        PaparazziNpc(
                            id = nextPaparazziId++,
                            x = b.centerX + ox,
                            y = b.height,
                            z = b.centerZ + oz,
                            buildingId = b.id,
                            offsetX = ox,
                            offsetZ = oz,
                            yawDeg = rng.nextFloat() * 360f,
                            cooldown = 1.4f + rng.nextFloat() * 2.2f
                        )
                    )
                }

                // Place glowing grapple anchor pylons on most rooftops for fluid traversal
                val anchorCount = if (isStart) 2 else if (rng.nextFloat() < 0.86f) 1 else 0
                for (a in 0 until anchorCount) {
                    val cornerSignX = if (rng.nextBoolean()) 1f else -1f
                    val cornerSignZ = if (rng.nextBoolean()) 1f else -1f
                    val offX = cornerSignX * (b.halfW - 1.2f)
                    val offZ = cornerSignZ * (b.halfD - 1.2f)
                    val ax = b.centerX + offX
                    val az = b.centerZ + offZ
                    val poleHeight = if (isGroundLevelWorld) 3.4f + rng.nextFloat() * 1.4f else 3.8f + rng.nextFloat() * 2.0f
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

        // Distant silhouette horizon ring matched to each world's scale
        val ringCount = 34
        for (i in 0 until ringCount) {
            val angle = (i.toFloat() / ringCount) * (Math.PI * 2.0).toFloat()
            val radius = (if (isGroundLevelWorld) 118f else 108f) + rng.nextFloat() * 44f
            val cx = cos(angle) * radius
            val cz = sin(angle) * radius
            val hw = if (isGroundLevelWorld) 6.5f + rng.nextFloat() * 5.5f else 7f + rng.nextFloat() * 8f
            val hd = if (isGroundLevelWorld) 6.5f + rng.nextFloat() * 5.5f else 7f + rng.nextFloat() * 8f
            val h = if (isGroundLevelWorld) {
                // Distant low village halls / pedestal lunar bio-domes (no towering skyscrapers!)
                when (i % 4) {
                    0 -> 13f + rng.nextFloat() * 5f
                    1 -> 7.5f + rng.nextFloat() * 3.5f
                    else -> 9.5f + rng.nextFloat() * 4.5f
                }
            } else {
                when (i % 5) {
                    0 -> 78f + rng.nextFloat() * 34f  // Dramatic distant mega-spires
                    1 -> 26f + rng.nextFloat() * 16f  // Deep skyline gaps
                    else -> 40f + rng.nextFloat() * 36f
                }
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
                colorR = pal[0] * (if (isGroundLevelWorld) 0.88f else 0.78f),
                colorG = pal[1] * (if (isGroundLevelWorld) 0.88f else 0.78f),
                colorB = pal[2] * (if (isGroundLevelWorld) 0.92f else 0.88f),
                roofColorR = pal[3] * (if (isGroundLevelWorld) 0.88f else 0.78f),
                roofColorG = pal[4] * (if (isGroundLevelWorld) 0.88f else 0.78f),
                roofColorB = pal[5] * (if (isGroundLevelWorld) 0.92f else 0.88f),
                windowSeed = rng.nextFloat() * 100f,
                accentColorIndex = if (rng.nextFloat() < 0.3f) rng.nextInt(3) else -1,
                isPlayable = false,
                styleVariant = i % 5
            )
            buildings.add(distantB)
            buildingMap[distantB.id] = distantB
            // Tall aviation beacons on distant skyscraper spires only
            if (!isGroundLevelWorld && h > 64f) {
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

        // Ground movers: cars (Japan/Hollywood), moon buggies (Moon), walking Vikings (Valhalla)
        val avenueOffsets = floatArrayOf(
            -2.5f * cellSpacing, -1.5f * cellSpacing, -0.5f * cellSpacing,
            0.5f * cellSpacing, 1.5f * cellSpacing, 2.5f * cellSpacing
        )
        val trafficLimit = cellSpacing * 4.2f
        val groundSpeedBase = when (worldTheme) {
            WorldTheme.VALHALLA -> 3.0f
            WorldTheme.MOON -> 8.5f
            else -> 14.0f
        }
        val groundSpeedSpan = when (worldTheme) {
            WorldTheme.VALHALLA -> 2.4f
            WorldTheme.MOON -> 6.5f
            else -> 16.0f
        }
        for (av in avenueOffsets) {
            // North-South movers
            for (c in 0 until 3) {
                val forward = (c % 2 == 0)
                val lane = if (forward) 1.8f else -1.8f
                cars.add(
                    TrafficCar(
                        x = av + lane,
                        z = -trafficLimit + rng.nextFloat() * (trafficLimit * 2f),
                        y = 0.65f,
                        dirX = 0f,
                        dirZ = if (forward) 1f else -1f,
                        speed = groundSpeedBase + rng.nextFloat() * groundSpeedSpan,
                        limit = trafficLimit,
                        colorIndex = rng.nextInt(5)
                    )
                )
            }
            // East-West movers
            for (c in 0 until 3) {
                val forward = (c % 2 == 0)
                val lane = if (forward) 1.8f else -1.8f
                cars.add(
                    TrafficCar(
                        x = -trafficLimit + rng.nextFloat() * (trafficLimit * 2f),
                        z = av + lane,
                        y = 0.65f,
                        dirX = if (forward) 1f else -1f,
                        dirZ = 0f,
                        speed = groundSpeedBase + rng.nextFloat() * groundSpeedSpan,
                        limit = trafficLimit,
                        colorIndex = rng.nextInt(5)
                    )
                )
            }
        }

        // Ambient floating fireflies / motes scaled to world height
        val moteBaseY = if (isGroundLevelWorld) 3.5f else 14f
        val moteSpanY = if (isGroundLevelWorld) 16f else 44f
        for (i in 0 until 58) {
            motes.add(
                CityMote(
                    x = (rng.nextFloat() - 0.5f) * 140f,
                    y = moteBaseY + rng.nextFloat() * moteSpanY,
                    z = (rng.nextFloat() - 0.5f) * 140f,
                    phase = rng.nextFloat() * 6.28f,
                    speed = 0.45f + rng.nextFloat() * 0.7f,
                    colorType = rng.nextInt(3)
                )
            )
        }
    }

    private fun populateRooftopProps(b: Building, isStart: Boolean, rng: Random) {
        // Valhalla & Lunar City have bespoke non-urban architecture — skip city AC units, water towers, and penthouses!
        if (theme == WorldTheme.VALHALLA) {
            if (isStart) {
                val ox = b.halfW - 1.8f
                val oz = -b.halfD + 1.8f
                props.add(
                    RooftopProp(
                        type = PropType.BRAZIER,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 1.4f, h = 2.0f, d = 1.4f,
                        accentR = 0.98f, accentG = 0.56f, accentB = 0.18f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
                return
            }
            if (rng.nextFloat() < 0.68f) {
                val sx = if (rng.nextBoolean()) 1f else -1f
                val sz = if (rng.nextBoolean()) 1f else -1f
                val ox = sx * (b.halfW - 1.7f)
                val oz = sz * (b.halfD - 1.7f)
                props.add(
                    RooftopProp(
                        type = PropType.BRAZIER,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 1.4f, h = 2.0f, d = 1.4f,
                        accentR = 0.25f, accentG = 1.0f, accentB = 0.72f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            return
        }

        if (theme == WorldTheme.MOON) {
            if (isStart) {
                val ox1 = -b.halfW + 1.8f
                val oz1 = -b.halfD + 1.8f
                props.add(
                    RooftopProp(
                        type = PropType.SAT_DISH,
                        x = b.centerX + ox1, y = b.height, z = b.centerZ + oz1,
                        w = 2.0f, h = 2.2f, d = 2.0f,
                        rotY = 35f,
                        accentR = 0.86f, accentG = 0.94f, accentB = 1.0f,
                        buildingId = b.id, offsetX = ox1, offsetZ = oz1
                    )
                )
                val ox2 = b.halfW - 1.5f
                val oz2 = -b.halfD + 1.5f
                props.add(
                    RooftopProp(
                        type = PropType.ANTENNA,
                        x = b.centerX + ox2, y = b.height, z = b.centerZ + oz2,
                        w = 0.24f, h = 4.6f, d = 0.24f,
                        accentR = 0.32f, accentG = 0.94f, accentB = 1.0f,
                        buildingId = b.id, offsetX = ox2, offsetZ = oz2
                    )
                )
                return
            }
            // Space-station solar panel wings extending past the edges on select modules
            if (rng.nextFloat() < 0.48f) {
                val sideSign = if (rng.nextBoolean()) 1f else -1f
                val ox = sideSign * (b.halfW + 1.8f)
                val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.40f)
                props.add(
                    RooftopProp(
                        type = PropType.SOLAR_ARRAY,
                        x = b.centerX + ox, y = (b.height - 1.8f).coerceAtLeast(3.0f), z = b.centerZ + oz,
                        w = 4.2f, h = 0.16f, d = 2.2f,
                        rotY = 0f,
                        accentR = 0.14f, accentG = 0.48f, accentB = 0.96f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            // Corner satellite comms dish on outpost roofs
            if (rng.nextFloat() < 0.52f) {
                val sx = if (rng.nextBoolean()) 1f else -1f
                val sz = if (rng.nextBoolean()) 1f else -1f
                val ox = sx * (b.halfW - 1.8f)
                val oz = sz * (b.halfD - 1.8f)
                props.add(
                    RooftopProp(
                        type = PropType.SAT_DISH,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 2.1f, h = 2.3f, d = 2.1f,
                        rotY = rng.nextFloat() * 360f,
                        accentR = 0.86f, accentG = 0.94f, accentB = 1.0f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            // Compact white comms spire on corner
            if (rng.nextFloat() < 0.45f) {
                val sx = if (rng.nextBoolean()) 1f else -1f
                val sz = if (rng.nextBoolean()) 1f else -1f
                val ox = sx * (b.halfW - 1.4f)
                val oz = sz * (b.halfD - 1.4f)
                props.add(
                    RooftopProp(
                        type = PropType.ANTENNA,
                        x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                        w = 0.24f, h = 3.8f + rng.nextFloat() * 2.2f, d = 0.24f,
                        accentR = 0.30f, accentG = 0.92f, accentB = 1.0f,
                        buildingId = b.id, offsetX = ox, offsetZ = oz
                    )
                )
            }
            return
        }

        // High-rise urban rooftops (Neo Tokyo & Hollywood)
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

        // Signature landmark rooftop props per urban world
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
            WorldTheme.HOLLYWOOD -> {
                if (rng.nextFloat() < 0.55f) {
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
                // Giant glowing Hollywood movie billboards with marquee lights!
                if (rng.nextFloat() < 0.64f) {
                    val side = rng.nextInt(2)
                    val rotY = if (side == 0) 0f else 90f
                    val ox = if (side == 0) 0f else (if (rng.nextBoolean()) 1f else -1f) * (b.halfW - 0.9f)
                    val oz = if (side == 0) (if (rng.nextBoolean()) 1f else -1f) * (b.halfD - 0.9f) else 0f
                    val col = when (rng.nextInt(4)) {
                        0 -> floatArrayOf(1.0f, 0.26f, 0.36f) // Action blockbuster crimson
                        1 -> floatArrayOf(1.0f, 0.80f, 0.18f) // Premiere gold
                        2 -> floatArrayOf(0.24f, 0.84f, 1.0f) // Sci-fi teal
                        else -> floatArrayOf(1.0f, 0.42f, 0.78f) // Sunset romance magenta
                    }
                    props.add(
                        RooftopProp(
                            type = PropType.MOVIE_BILLBOARD,
                            x = b.centerX + ox, y = b.height + 3.2f, z = b.centerZ + oz,
                            w = 6.8f, h = 3.2f, d = 0.45f,
                            rotY = rotY,
                            accentR = col[0], accentG = col[1], accentB = col[2],
                            buildingId = b.id, offsetX = ox, offsetZ = oz
                        )
                    )
                }
                // Sweeping golden premiere sky spotlights!
                if (rng.nextFloat() < 0.42f) {
                    val ox = (rng.nextFloat() - 0.5f) * (b.halfW * 0.45f)
                    val oz = (rng.nextFloat() - 0.5f) * (b.halfD * 0.45f)
                    props.add(
                        RooftopProp(
                            type = PropType.SPOTLIGHT,
                            x = b.centerX + ox, y = b.height, z = b.centerZ + oz,
                            w = 1.4f, h = 1.4f, d = 1.4f,
                            rotY = rng.nextFloat() * 360f,
                            accentR = 1.0f, accentG = 0.90f, accentB = 0.52f,
                            buildingId = b.id, offsetX = ox, offsetZ = oz
                        )
                    )
                }
            }
            else -> Unit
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
        for (i in 0 until smashers.size) {
            val s = smashers[i]
            val b = buildingMap[s.buildingId] ?: continue
            s.x = b.centerX + s.offsetX
            s.z = b.centerZ + s.offsetZ
        }
        for (i in 0 until paparazzi.size) {
            val p = paparazzi[i]
            val b = buildingMap[p.buildingId] ?: continue
            p.x = b.centerX + p.offsetX
            p.z = b.centerZ + p.offsetZ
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
