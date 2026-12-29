package com.example.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DisplayArcadeFont
import com.example.ui.theme.FrogEmerald
import com.example.ui.theme.FrogEmeraldDeep
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudWhite
import com.example.ui.theme.MidnightSky
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TaxiAmber
import com.example.ui.theme.TaxiGold
import com.example.ui.theme.TonguePink
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun CroakRushHud(
    snapshot: HudSnapshot,
    input: InputState,
    onStart: () -> Unit,
    onPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit,
    onPickUpgrade: (UpgradeType) -> Unit,
    onSelectWorld: (WorldTheme) -> Unit,
    onSelectReptile: (ReptileCharacter) -> Unit,
    onGearClick: (GearItem) -> Unit,
    onReturnToMenu: () -> Unit
) {
    var showShop by remember { mutableStateOf(false) }
    var shopOpenToReptiles by remember { mutableStateOf(false) }

    BackHandler(enabled = showShop) {
        showShop = false
    }

    LaunchedEffect(snapshot.phase) {
        if (snapshot.phase == GamePhase.PLAYING || snapshot.phase == GamePhase.UPGRADE_CHOICE) {
            showShop = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // Right-upper camera orbit drag surface active only during gameplay
        if (snapshot.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .fillMaxHeight(0.72f)
                    .align(Alignment.TopEnd)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            input.usingController = false
                            input.touchCamDeltaYaw += dragAmount.x * 0.24f
                            input.touchCamDeltaPitch -= dragAmount.y * 0.14f
                        }
                    }
            )
        }

        // Phase-specific HUD layers with safeDrawing inset protection
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            when (snapshot.phase) {
                GamePhase.TITLE -> {
                    if (showShop) {
                        WardrobeShopOverlay(
                            snapshot = snapshot,
                            initialReptilesTab = shopOpenToReptiles,
                            onSelectReptile = onSelectReptile,
                            onGearClick = onGearClick,
                            onClose = { showShop = false }
                        )
                    } else {
                        TitleOverlay(
                            snapshot = snapshot,
                            onStart = onStart,
                            onMuteToggle = onMuteToggle,
                            onSelectWorld = onSelectWorld,
                            onOpenShop = {
                                shopOpenToReptiles = false
                                showShop = true
                            },
                            onOpenReptiles = {
                                shopOpenToReptiles = true
                                showShop = true
                            }
                        )
                    }
                }
                GamePhase.PLAYING -> PlayingHud(
                    snapshot = snapshot,
                    input = input,
                    onPauseToggle = onPauseToggle,
                    onMuteToggle = onMuteToggle
                )
                GamePhase.UPGRADE_CHOICE -> {
                    PlayingTopBarOnly(snapshot = snapshot, onPauseToggle = onPauseToggle, onMuteToggle = onMuteToggle)
                    UpgradeChoiceOverlay(
                        snapshot = snapshot,
                        onPickUpgrade = onPickUpgrade
                    )
                }
                GamePhase.PAUSED -> PausedOverlay(
                    snapshot = snapshot,
                    onResume = onPauseToggle,
                    onRestart = onStart,
                    onReturnToMenu = onReturnToMenu
                )
                GamePhase.GAME_OVER -> {
                    if (showShop) {
                        WardrobeShopOverlay(
                            snapshot = snapshot,
                            initialReptilesTab = shopOpenToReptiles,
                            onSelectReptile = onSelectReptile,
                            onGearClick = onGearClick,
                            onClose = { showShop = false }
                        )
                    } else {
                        GameOverOverlay(
                            snapshot = snapshot,
                            onPlayAgain = onStart,
                            onOpenShop = {
                                shopOpenToReptiles = false
                                showShop = true
                            },
                            onReturnToMenu = onReturnToMenu
                        )
                    }
                }
            }
        }

        // Edge-to-edge non-blocking Hollywood paparazzi camera flash blinding overlay
        if (snapshot.phase == GamePhase.PLAYING && snapshot.cameraFlashBlind > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = snapshot.cameraFlashBlind.coerceIn(0f, 0.94f)))
            )
        }

        // Edge-to-edge non-blocking thunderstorm lightning shock flash overlay
        if (snapshot.phase == GamePhase.PLAYING && snapshot.shockFlash > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF8BEFFF).copy(alpha = (snapshot.shockFlash * 0.72f).coerceIn(0f, 0.75f)))
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    snapshot: HudSnapshot,
    onStart: () -> Unit,
    onMuteToggle: () -> Unit,
    onSelectWorld: (WorldTheme) -> Unit,
    onOpenShop: () -> Unit,
    onOpenReptiles: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top-right: coins pill + mute button
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatPill(
                icon = Icons.Rounded.MonetizationOn,
                iconTint = TaxiGold,
                text = "${snapshot.totalCoins}"
            )
            IconButton(
                onClick = onMuteToggle,
                modifier = Modifier
                    .background(HudGlass, CircleShape)
                    .border(1.dp, HudBorder, CircleShape)
                    .testTag("title_mute_button")
            ) {
                Icon(
                    imageVector = if (snapshot.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute),
                    tint = HudWhite
                )
            }
        }

        // Top-left: best score, gamepad pill & world weather
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (snapshot.bestFlies > 0) {
                StatPill(
                    icon = Icons.Rounded.EmojiEvents,
                    iconTint = TaxiGold,
                    text = "${stringResource(R.string.stat_best)} ${snapshot.bestFlies}"
                )
            }
            if (snapshot.usingController) {
                StatPill(
                    icon = Icons.Rounded.SportsEsports,
                    iconTint = FrogEmerald,
                    text = stringResource(R.string.controller_connected)
                )
            }
            WeatherBadge(weatherType = snapshot.weatherType, worldTheme = snapshot.worldTheme)
        }

        // Center-bottom floating hero title + 4-world selector + Leap In & Gear buttons!
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ROOFTOP REPTILE",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 44.sp,
                    letterSpacing = 2.0.sp
                ),
                color = FrogEmerald,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4-World Selector Bar
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(WorldTheme.entries) { world ->
                    val selected = world == snapshot.worldTheme
                    val accent = Color(world.accentHex)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent.copy(alpha = 0.92f) else HudGlass)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) HudWhite else accent.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectWorld(world) }
                            .padding(horizontal = 12.dp)
                            .testTag("world_${world.id}_chip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = world.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (selected) MidnightSky else HudWhite
                            )
                            Text(
                                text = world.subtitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                color = if (selected) MidnightSky.copy(alpha = 0.78f) else HudMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FrogEmerald,
                        contentColor = MidnightSky
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 180.dp)
                        .border(2.dp, HudWhite.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .testTag("play_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.play_cta),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MidnightSky
                    )
                }

                val unlockedSpeciesCount = ReptileCharacter.entries.count { snapshot.totalFliesEver >= it.unlockAtFlies }
                val activeSpeciesColor = Color(snapshot.selectedReptile.swatchHex)
                Button(
                    onClick = onOpenReptiles,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardDark.copy(alpha = 0.92f),
                        contentColor = activeSpeciesColor
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 124.dp)
                        .border(2.dp, activeSpeciesColor.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                        .testTag("open_reptiles_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pets,
                        contentDescription = "Reptiles",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = snapshot.selectedReptile.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = HudWhite,
                            maxLines = 1
                        )
                        Text(
                            text = "$unlockedSpeciesCount/${ReptileCharacter.entries.size} REPTILES",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                            color = activeSpeciesColor,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onOpenShop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardDark.copy(alpha = 0.92f),
                        contentColor = TaxiGold
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 108.dp)
                        .border(2.dp, TaxiGold.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                        .testTag("open_shop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checkroom,
                        contentDescription = stringResource(R.string.cd_shop),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.shop_cta),
                        style = MaterialTheme.typography.titleLarge,
                        color = TaxiGold
                    )
                }
            }
        }
    }
}

@Composable
private fun WardrobeShopOverlay(
    snapshot: HudSnapshot,
    initialReptilesTab: Boolean,
    onSelectReptile: (ReptileCharacter) -> Unit,
    onGearClick: (GearItem) -> Unit,
    onClose: () -> Unit
) {
    var showReptilesTab by remember(initialReptilesTab) { mutableStateOf(initialReptilesTab) }
    var selectedCategory by remember { mutableStateOf(GearCategory.OUTFIT) }
    val items = remember(selectedCategory) { GearCatalog.byCategory(selectedCategory) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Top header bar (leaves center completely open so player sees their 3D reptile live!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .background(HudGlass, CircleShape)
                        .border(1.5.dp, HudBorder, CircleShape)
                        .testTag("close_shop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = HudWhite
                    )
                }
                Text(
                    text = if (showReptilesTab) "REPTILES" else stringResource(R.string.shop_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = FrogEmerald
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatPill(
                    icon = Icons.Rounded.BugReport,
                    iconTint = FrogEmerald,
                    text = "${snapshot.totalFliesEver} FLIES"
                )
                StatPill(
                    icon = Icons.Rounded.MonetizationOn,
                    iconTint = TaxiGold,
                    text = "${snapshot.totalCoins} ${stringResource(R.string.stat_coins)}"
                )
            }
        }

        // Sleek bottom drawer so the orbiting 3D reptile stays fully visible above it!
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CardDark.copy(alpha = 0.88f))
                .border(1.5.dp, HudBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Category Tabs (REPTILE + 5 Gear categories)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.15f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (showReptilesTab) TaxiGold else MidnightSky.copy(alpha = 0.65f))
                        .border(
                            width = if (showReptilesTab) 2.dp else 1.dp,
                            color = if (showReptilesTab) HudWhite else TaxiGold.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { showReptilesTab = true }
                        .testTag("shop_tab_reptile"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "REPTILE",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                        maxLines = 1,
                        color = if (showReptilesTab) MidnightSky else TaxiGold
                    )
                }
                GearCategory.entries.forEach { cat ->
                    val active = !showReptilesTab && cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) FrogEmerald else MidnightSky.copy(alpha = 0.65f))
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) HudWhite else HudBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                showReptilesTab = false
                                selectedCategory = cat
                            }
                            .testTag("shop_tab_${cat.name.lowercase(Locale.US)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                            maxLines = 1,
                            color = if (active) MidnightSky else HudWhite
                        )
                    }
                }
            }

            if (showReptilesTab) {
                // Horizontal Bipedal Reptile Character Selector
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ReptileCharacter.entries, key = { it.id }) { reptile ->
                        val unlocked = snapshot.totalFliesEver >= reptile.unlockAtFlies
                        val active = snapshot.selectedReptile == reptile
                        val swatch = Color(reptile.swatchHex)

                        Column(
                            modifier = Modifier
                                .width(142.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        active -> swatch.copy(alpha = 0.24f)
                                        unlocked -> MidnightSky.copy(alpha = 0.78f)
                                        else -> MidnightSky.copy(alpha = 0.48f)
                                    }
                                )
                                .border(
                                    width = if (active) 2.5.dp else 1.2.dp,
                                    color = when {
                                        active -> swatch
                                        unlocked -> HudBorder
                                        else -> HudMuted.copy(alpha = 0.25f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = unlocked) { onSelectReptile(reptile) }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("reptile_card_${reptile.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(if (unlocked) swatch else swatch.copy(alpha = 0.32f), CircleShape)
                                    .border(2.dp, HudWhite.copy(alpha = if (unlocked) 0.82f else 0.28f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    active -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MidnightSky,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    !unlocked -> Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked",
                                        tint = HudWhite.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Text(
                                text = reptile.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (unlocked) HudWhite else HudMuted,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = reptile.tagline,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                color = if (unlocked) swatch else HudMuted.copy(alpha = 0.72f),
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                color = when {
                                    active -> FrogEmerald
                                    unlocked -> SkyCyan.copy(alpha = 0.25f)
                                    else -> TaxiGold.copy(alpha = 0.16f)
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = when {
                                        active -> "ACTIVE"
                                        unlocked -> "SELECT"
                                        else -> "${snapshot.totalFliesEver}/${reptile.unlockAtFlies} FLIES"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        active -> MidnightSky
                                        unlocked -> SkyCyan
                                        else -> TaxiGold
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Horizontal Gear item shelf
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(items, key = { it.id }) { item ->
                        val owned = snapshot.unlockedGear.contains(item.id)
                        val equipped = when (item.category) {
                            GearCategory.OUTFIT -> snapshot.loadout.outfitId == item.id
                            GearCategory.SHORTS -> snapshot.loadout.shortsId == item.id
                            GearCategory.HAT -> snapshot.loadout.hatId == item.id
                            GearCategory.GLOVES -> snapshot.loadout.glovesId == item.id
                            GearCategory.SHOES -> snapshot.loadout.shoesId == item.id
                        }
                        val canAfford = snapshot.totalCoins >= item.cost
                        val swatch = Color(item.swatchHex)

                        Column(
                            modifier = Modifier
                                .width(126.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        equipped -> FrogEmerald.copy(alpha = 0.22f)
                                        owned -> MidnightSky.copy(alpha = 0.78f)
                                        else -> MidnightSky.copy(alpha = 0.56f)
                                    }
                                )
                                .border(
                                    width = if (equipped) 2.5.dp else 1.2.dp,
                                    color = when {
                                        equipped -> FrogEmerald
                                        owned -> HudBorder
                                        canAfford -> TaxiGold.copy(alpha = 0.7f)
                                        else -> HudMuted.copy(alpha = 0.25f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onGearClick(item) }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("gear_item_${item.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(swatch, CircleShape)
                                    .border(2.dp, HudWhite.copy(alpha = 0.75f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (equipped) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MidnightSky,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = HudWhite,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                color = when {
                                    equipped -> FrogEmerald
                                    owned -> SkyCyan.copy(alpha = 0.25f)
                                    canAfford -> TaxiGold
                                    else -> HudMuted.copy(alpha = 0.22f)
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = when {
                                        equipped -> "EQUIPPED"
                                        owned -> "EQUIP"
                                        else -> "${item.cost}¢"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        equipped || (!owned && canAfford) -> MidnightSky
                                        owned -> SkyCyan
                                        else -> HudMuted
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayingTopBarOnly(
    snapshot: HudSnapshot,
    onPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Left: Flies Counter + 3-pip upgrade gauge + upgrade levels
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(HudGlass, RoundedCornerShape(16.dp))
                    .border(1.5.dp, HudBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = TaxiGold,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "${snapshot.fliesCaught}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HudWhite
                )
                if (snapshot.combo >= 2) {
                    Surface(color = TonguePink, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "x${snapshot.combo}",
                            style = MaterialTheme.typography.labelLarge,
                            color = HudWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Progress pips toward the next 3rd-fly Upgrade Choice!
            Row(
                modifier = Modifier
                    .background(HudGlass, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = FrogEmerald,
                    modifier = Modifier.size(14.dp)
                )
                val filled = snapshot.fliesTowardUpgrade
                for (i in 0 until 3) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (i < filled) TaxiGold else HudMuted.copy(alpha = 0.28f))
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "J${snapshot.jumpLevel} S${snapshot.speedLevel} G${snapshot.grappleLevel} W${snapshot.wallRunLevel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = HudMuted
                )
            }

            // Compact live world/weather + coin balance + difficulty status
            Row(
                modifier = Modifier
                    .background(HudGlass, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeatherInlineLabel(weatherType = snapshot.weatherType, worldTheme = snapshot.worldTheme)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = null,
                        tint = TaxiGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${snapshot.totalCoins}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TaxiGold
                    )
                }
                if (snapshot.activeBirdCount > 0) {
                    Text(
                        text = "HAWKS ${snapshot.activeBirdCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TaxiAmber
                    )
                }
            }

            // Active gadgets strip: Hawk Shield & Rocket Boots pips
            if (snapshot.shieldCharges > 0 || snapshot.rocketBootsStacks > 0) {
                Row(
                    modifier = Modifier
                        .background(HudGlass, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (snapshot.shieldCharges > 0 && snapshot.shieldTimeLeft > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = SkyCyan, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${snapshot.shieldCharges} (${snapshot.shieldTimeLeft.toInt()}s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkyCyan
                            )
                        }
                    }
                    if (snapshot.rocketBootsStacks > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = TaxiAmber, modifier = Modifier.size(14.dp))
                            for (i in 0 until snapshot.maxAirJumps) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (i < snapshot.airJumpsLeft) TaxiAmber else HudMuted.copy(alpha = 0.25f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-Right: Mute & Pause (full 48.dp touch targets)
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onMuteToggle,
                modifier = Modifier
                    .background(HudGlass, CircleShape)
                    .border(1.dp, HudBorder, CircleShape)
                    .testTag("hud_mute_button")
            ) {
                Icon(
                    imageVector = if (snapshot.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute),
                    tint = HudWhite
                )
            }
            IconButton(
                onClick = onPauseToggle,
                modifier = Modifier
                    .background(HudGlass, CircleShape)
                    .border(1.dp, HudBorder, CircleShape)
                    .testTag("pause_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    tint = HudWhite
                )
            }
        }
    }
}

@Composable
private fun PlayingHud(
    snapshot: HudSnapshot,
    input: InputState,
    onPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit
) {
    val isLowTime = snapshot.timeLeft <= 8.0f
    val pulseTransition = rememberInfiniteTransition(label = "hudPulse")
    val lowTimeScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isLowTime) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
        label = "lowTimeScale"
    )
    val timerColor = when {
        snapshot.timeBonusFlash > 0.2f -> FrogEmerald
        isLowTime -> DangerRed
        else -> TaxiGold
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Left & Right top bars
        PlayingTopBarOnly(snapshot = snapshot, onPauseToggle = onPauseToggle, onMuteToggle = onMuteToggle)

        // Top-Center: Crazy Taxi Giant Timer + Directional Fly Arrow!
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .scale(lowTimeScale)
                    .background(HudGlass, RoundedCornerShape(16.dp))
                    .border(2.dp, timerColor.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f", snapshot.timeLeft),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 34.sp,
                        letterSpacing = 1.2.sp
                    ),
                    color = timerColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Crazy-Taxi style rotating arrow guiding straight to the single target fly
            Row(
                modifier = Modifier
                    .background(HudGlass, RoundedCornerShape(999.dp))
                    .border(1.5.dp, TaxiGold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaxiArrowGraphic(
                    angleDeg = snapshot.flyArrowAngleDeg,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "${snapshot.flyDistanceMeters}m",
                    style = MaterialTheme.typography.titleLarge,
                    color = TaxiGold
                )
                if (kotlin.math.abs(snapshot.flyHeightDiff) >= 4) {
                    Text(
                        text = if (snapshot.flyHeightDiff > 0) "↑${snapshot.flyHeightDiff}m" else "↓${-snapshot.flyHeightDiff}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (snapshot.flyHeightDiff > 0) SkyCyan else HudMuted
                    )
                }
            }
        }

        // Animated arcade callout popup (+10s!, SNAP!, x3!)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 104.dp)
        ) {
            AnimatedContent(
                targetState = snapshot.lastCallout,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.6f)) + fadeIn(tween(120))) togetherWith fadeOut(tween(180))
                },
                label = "callout"
            ) { callout ->
                if (callout != null) {
                    val c = when (callout.accentType) {
                        1 -> TonguePink
                        2 -> FrogEmerald
                        else -> TaxiGold
                    }
                    Surface(
                        color = c,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = callout.text,
                            style = MaterialTheme.typography.titleLarge,
                            color = MidnightSky,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Touch controls (fade gently to 38% when gamepad is active so screen stays ultra clean)
        val controlsAlpha by animateFloatAsState(
            targetValue = if (snapshot.usingController) 0.35f else 1.0f,
            animationSpec = tween(250),
            label = "touchAlpha"
        )

        // Bottom-Left: Responsive Virtual Joystick
        VirtualJoystick(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 6.dp)
                .alpha(controlsAlpha)
                .testTag("virtual_joystick"),
            onMove = { dx, dy ->
                input.usingController = false
                input.touchMoveX = dx
                input.touchMoveY = dy
            }
        )

        // Bottom-Right: Tactile Grapple + Jump Arcade Buttons
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 4.dp, bottom = 8.dp)
                .alpha(controlsAlpha),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            ArcadeActionButton(
                label = stringResource(R.string.action_tongue),
                icon = Icons.Rounded.GpsFixed,
                baseColor = if (snapshot.hasGrappleTarget) TonguePink else Color(0xFF6B2D48),
                borderColor = TonguePink,
                glowing = snapshot.hasGrappleTarget,
                sizeDp = 72,
                tag = "grapple_button",
                onPress = {
                    input.usingController = false
                    input.touchGrappleQueued = true
                },
                onRelease = {}
            )

            ArcadeActionButton(
                label = stringResource(R.string.action_jump),
                icon = Icons.Rounded.ArrowUpward,
                baseColor = if (snapshot.isGrounded || snapshot.isOnWall || snapshot.doubleJumpReady) FrogEmerald else FrogEmeraldDeep.copy(alpha = 0.7f),
                borderColor = HudWhite,
                glowing = snapshot.isOnWall || (!snapshot.isGrounded && snapshot.doubleJumpReady),
                sizeDp = 82,
                tag = "jump_button",
                onPress = {
                    input.usingController = false
                    input.touchJumpHeld = true
                    input.touchJumpQueued = true
                },
                onRelease = {
                    input.touchJumpHeld = false
                }
            )
        }
    }
}

@Composable
private fun UpgradeChoiceOverlay(
    snapshot: HudSnapshot,
    onPickUpgrade: (UpgradeType) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSky.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = TaxiGold, shape = RoundedCornerShape(999.dp)) {
                Text(
                    text = "GAPS WIDEN & +1 HAWK JOINS",
                    style = MaterialTheme.typography.labelLarge,
                    color = MidnightSky,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.upgrade_title),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                color = HudWhite
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val badges = listOf("X", "Y", "B")
                snapshot.upgradeChoices.take(3).forEachIndexed { idx, type ->
                    val (titleRes, descRes, levelText, accent, icon, tag) = when (type) {
                        UpgradeType.STRONGER_JUMP -> UpgradeCardSpec(
                            R.string.upgrade_jump_title,
                            R.string.upgrade_jump_desc,
                            "LV.${snapshot.jumpLevel} → LV.${snapshot.jumpLevel + 1}",
                            FrogEmerald,
                            Icons.Rounded.TrendingUp,
                            "upgrade_jump_card"
                        )
                        UpgradeType.FASTER_MOVEMENT -> UpgradeCardSpec(
                            R.string.upgrade_speed_title,
                            R.string.upgrade_speed_desc,
                            "LV.${snapshot.speedLevel} → LV.${snapshot.speedLevel + 1}",
                            TaxiGold,
                            Icons.Rounded.Bolt,
                            "upgrade_speed_card"
                        )
                        UpgradeType.FARTHER_GRAPPLE -> UpgradeCardSpec(
                            R.string.upgrade_grapple_title,
                            R.string.upgrade_grapple_desc,
                            "LV.${snapshot.grappleLevel} → LV.${snapshot.grappleLevel + 1}",
                            TonguePink,
                            Icons.Rounded.GpsFixed,
                            "upgrade_grapple_card"
                        )
                        UpgradeType.WALL_RUNNER -> UpgradeCardSpec(
                            R.string.upgrade_wall_title,
                            R.string.upgrade_wall_desc,
                            "LV.${snapshot.wallRunLevel} → LV.${snapshot.wallRunLevel + 1}",
                            Color(0xFF39FFAD),
                            Icons.Rounded.DirectionsRun,
                            "upgrade_wall_card"
                        )
                        UpgradeType.ROCKET_BOOTS -> UpgradeCardSpec(
                            R.string.upgrade_rocket_title,
                            R.string.upgrade_rocket_desc,
                            "STACK x${snapshot.rocketBootsStacks} → x${snapshot.rocketBootsStacks + 1}",
                            TaxiAmber,
                            Icons.Rounded.RocketLaunch,
                            "upgrade_rocket_card"
                        )
                        UpgradeType.BIRD_SHIELD -> UpgradeCardSpec(
                            R.string.upgrade_shield_title,
                            R.string.upgrade_shield_desc,
                            "+18s • ${snapshot.shieldCharges + 1} HIT",
                            SkyCyan,
                            Icons.Rounded.Shield,
                            "upgrade_shield_card"
                        )
                    }
                    UpgradeCard(
                        modifier = Modifier.weight(1f),
                        title = stringResource(titleRes),
                        desc = stringResource(descRes),
                        levelText = levelText,
                        accent = accent,
                        icon = icon,
                        padBadge = badges.getOrElse(idx) { "${idx + 1}" },
                        focused = snapshot.selectedUpgradeIndex == idx,
                        tag = tag,
                        onClick = { onPickUpgrade(type) }
                    )
                }
            }
        }
    }
}

private data class UpgradeCardSpec(
    val titleRes: Int,
    val descRes: Int,
    val levelText: String,
    val accent: Color,
    val icon: ImageVector,
    val tag: String
)

@Composable
private fun UpgradeCard(
    modifier: Modifier,
    title: String,
    desc: String,
    levelText: String,
    accent: Color,
    icon: ImageVector,
    padBadge: String,
    focused: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "cardScale"
    )
    Column(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(CardDark)
            .border(
                width = if (focused) 3.dp else 1.5.dp,
                color = if (focused) accent else accent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(accent.copy(alpha = 0.20f), CircleShape)
                .border(2.dp, accent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            color = accent.copy(alpha = 0.18f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = levelText,
                style = MaterialTheme.typography.labelMedium,
                color = HudWhite,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
            color = HudMuted,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        Spacer(modifier = Modifier.height(10.dp))
        Surface(color = accent, shape = RoundedCornerShape(999.dp)) {
            Text(
                text = "PICK [$padBadge]",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = MidnightSky,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PausedOverlay(
    snapshot: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onReturnToMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSky.copy(alpha = 0.68f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(CardDark)
                .border(2.dp, HudBorder, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.paused_title),
                style = MaterialTheme.typography.headlineLarge,
                color = HudWhite
            )
            Text(
                text = "FLIES: ${snapshot.fliesCaught}  •  TIME: ${String.format(Locale.US, "%.1fs", snapshot.timeLeft)}",
                style = MaterialTheme.typography.titleMedium,
                color = TaxiGold
            )
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = FrogEmerald, contentColor = MidnightSky),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("resume_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.resume), style = MaterialTheme.typography.titleLarge)
            }
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = TonguePink, contentColor = HudWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("restart_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.restart), style = MaterialTheme.typography.titleLarge)
            }
            Button(
                onClick = onReturnToMenu,
                colors = ButtonDefaults.buttonColors(containerColor = MidnightSky.copy(alpha = 0.9f), contentColor = HudWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.5.dp, HudBorder, RoundedCornerShape(14.dp))
                    .testTag("pause_main_menu_button")
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.return_to_menu), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    snapshot: HudSnapshot,
    onPlayAgain: () -> Unit,
    onOpenShop: () -> Unit,
    onReturnToMenu: () -> Unit
) {
    val isDangerLoss = snapshot.gameOverReason == GameOverReason.FELL_TO_STREET ||
        snapshot.gameOverReason == GameOverReason.EATEN_BY_BIRD
    val headerColor = if (isDangerLoss) DangerRed else TaxiGold
    val titleRes = when (snapshot.gameOverReason) {
        GameOverReason.FELL_TO_STREET -> R.string.game_over_fall
        GameOverReason.EATEN_BY_BIRD -> R.string.game_over_bird
        else -> R.string.game_over_time
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSky.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(CardDark)
                .border(2.5.dp, headerColor.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isDangerLoss) Icons.Rounded.Warning else Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = headerColor,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = headerColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshot.isNewBest) {
                    Surface(color = TaxiGold, shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "NEW HIGH SCORE!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MidnightSky,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(color = FrogEmerald.copy(alpha = 0.22f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = "+${snapshot.lastRunCoins}¢ EARNED",
                        style = MaterialTheme.typography.labelLarge,
                        color = FrogEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryStatBox(Modifier.weight(1f), stringResource(R.string.stat_flies), "${snapshot.fliesCaught}", FrogEmerald)
                SummaryStatBox(Modifier.weight(1f), stringResource(R.string.stat_best), "${snapshot.bestFlies}", TaxiGold)
                SummaryStatBox(Modifier.weight(1f), stringResource(R.string.stat_combo), "x${snapshot.bestCombo.coerceAtLeast(1)}", TonguePink)
                SummaryStatBox(Modifier.weight(1f), stringResource(R.string.stat_coins), "${snapshot.totalCoins}", TaxiGold)
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = FrogEmerald, contentColor = MidnightSky),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 190.dp)
                        .testTag("play_again_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.play_again),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MidnightSky
                    )
                }

                Button(
                    onClick = onOpenShop,
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightSky.copy(alpha = 0.85f), contentColor = TaxiGold),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 114.dp)
                        .border(2.dp, TaxiGold.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                        .testTag("gameover_shop_button")
                ) {
                    Icon(Icons.Rounded.Checkroom, contentDescription = stringResource(R.string.cd_shop), modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.shop_cta),
                        style = MaterialTheme.typography.titleLarge,
                        color = TaxiGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onReturnToMenu,
                colors = ButtonDefaults.buttonColors(containerColor = MidnightSky.copy(alpha = 0.85f), contentColor = HudWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 210.dp)
                    .border(1.5.dp, HudBorder, RoundedCornerShape(14.dp))
                    .testTag("gameover_main_menu_button")
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.return_to_menu),
                    style = MaterialTheme.typography.titleMedium,
                    color = HudWhite
                )
            }
        }
    }
}

@Composable
private fun SummaryStatBox(modifier: Modifier, label: String, value: String, accent: Color) {
    Column(
        modifier = modifier
            .background(MidnightSky.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = accent)
        Text(text = label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp), color = HudMuted)
    }
}

@Composable
private fun StatPill(icon: ImageVector, iconTint: Color, text: String) {
    Row(
        modifier = Modifier
            .background(HudGlass, RoundedCornerShape(999.dp))
            .border(1.dp, HudBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = HudWhite)
    }
}

private fun weatherVisual(weatherType: WeatherType, worldTheme: WorldTheme): Triple<ImageVector, Color, Int> =
    if (worldTheme == WorldTheme.MOON) {
        Triple(Icons.Rounded.AutoAwesome, SkyCyan, R.string.weather_solar)
    } else {
        when (weatherType) {
            WeatherType.SUNNY -> if (worldTheme == WorldTheme.VALHALLA) {
                Triple(Icons.Rounded.AutoAwesome, FrogEmerald, R.string.weather_aurora)
            } else {
                Triple(Icons.Rounded.WbTwilight, TaxiGold, R.string.weather_sunny)
            }
            WeatherType.CLOUDY -> Triple(Icons.Rounded.Cloud, HudMuted, R.string.weather_cloudy)
            WeatherType.RAIN -> Triple(Icons.Rounded.WaterDrop, SkyCyan, R.string.weather_rain)
            WeatherType.SNOW -> Triple(Icons.Rounded.AcUnit, Color(0xFFD6ECFF), R.string.weather_snow)
            WeatherType.STORM -> Triple(Icons.Rounded.Thunderstorm, TaxiAmber, R.string.weather_storm)
        }
    }

@Composable
private fun WeatherBadge(weatherType: WeatherType, worldTheme: WorldTheme) {
    val (icon, tint, labelRes) = weatherVisual(weatherType, worldTheme)
    StatPill(icon = icon, iconTint = tint, text = stringResource(labelRes))
}

@Composable
private fun WeatherInlineLabel(weatherType: WeatherType, worldTheme: WorldTheme) {
    val (icon, tint, labelRes) = weatherVisual(weatherType, worldTheme)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = stringResource(labelRes), tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}

@Composable
private fun TaxiArrowGraphic(angleDeg: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.rotate(angleDeg)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.92f)
            lineTo(w * 0.34f, h * 0.92f)
            lineTo(w * 0.34f, h * 0.58f)
            lineTo(w * 0.10f, h * 0.58f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(TaxiGold, TaxiAmber))
        )
        drawPath(
            path = path,
            color = MidnightSky,
            style = Stroke(width = 2.6f)
        )
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val baseSize = 118.dp

    Box(
        modifier = modifier
            .size(baseSize)
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var next = knobOffset + dragAmount
                        val len = sqrt(next.x * next.x + next.y * next.y)
                        if (len > maxRadius && len > 0.001f) {
                            next = Offset(next.x / len * maxRadius, next.y / len * maxRadius)
                        }
                        knobOffset = next
                        onMove(next.x / maxRadius, next.y / maxRadius)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 4f
            drawCircle(
                color = Color(0x880D1633),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color(0xAA8FB8FF),
                radius = radius,
                center = center,
                style = Stroke(width = 3f)
            )
            // Subtle directional ticks
            for (d in arrayOf(Offset(0f, -1f), Offset(0f, 1f), Offset(-1f, 0f), Offset(1f, 0f))) {
                drawLine(
                    color = Color(0x66F5F7FF),
                    start = center + d * (radius - 18f),
                    end = center + d * (radius - 8f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
            val knobPos = center + knobOffset
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(FrogEmerald, FrogEmeraldDeep),
                    center = knobPos - Offset(5f, 5f),
                    radius = 48f
                ),
                radius = 44f,
                center = knobPos
            )
            drawCircle(
                color = HudWhite.copy(alpha = 0.85f),
                radius = 44f,
                center = knobPos,
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
private fun ArcadeActionButton(
    label: String,
    icon: ImageVector,
    baseColor: Color,
    borderColor: Color,
    glowing: Boolean,
    sizeDp: Int,
    tag: String,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (pressed) onPress() else onRelease()
    }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "btnScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            baseColor.copy(alpha = if (glowing) 0.96f else 0.82f),
                            baseColor.copy(alpha = 0.65f)
                        )
                    )
                )
                .border(if (glowing) 3.5.dp else 2.dp, borderColor, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {}
                )
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (baseColor == FrogEmerald) MidnightSky else HudWhite,
                modifier = Modifier.size((sizeDp * 0.44f).dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontFamily = DisplayArcadeFont,
            fontSize = 11.sp,
            color = HudWhite,
            letterSpacing = 0.8.sp
        )
    }
}
