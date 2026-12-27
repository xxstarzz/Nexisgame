package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PlayerRecords
import com.example.game.Difficulty
import com.example.game.HeroType
import com.example.game.RelicDef
import com.example.game.WeaponType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldDark
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamParchment
import com.example.ui.theme.InkDark
import com.example.ui.theme.NexiCyan
import com.example.ui.theme.NightPlum
import com.example.ui.theme.SurfacePlum
import com.example.ui.theme.SurfacePlumElevated

@Composable
fun TitleScreen(
    selectedHero: HeroType,
    difficulty: Difficulty,
    records: PlayerRecords,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    onSelectHero: (HeroType) -> Unit,
    onUnlockHero: (HeroType) -> Unit,
    onUnlockWeapon: (WeaponType) -> Unit,
    onUnlockRelic: (RelicDef) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onBuyMetaUpgrade: (String) -> Unit,
    onPlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onSetControlMode: (String) -> Unit = {},
    onSetScreenShake: (Boolean) -> Unit = {},
    onSetShowKeyHints: (Boolean) -> Unit = {},
    onSetJoystickFixed: (Boolean) -> Unit = {},
    onSetAutoAim: (Boolean) -> Unit = {},
) {
    var activeArea by remember { mutableIntStateOf(0) } // 0 = Play Area, 1 = Shop Area
    var shopTab by remember { mutableIntStateOf(0) }    // 0=Champions, 1=Weapons, 2=Relics, 3=Upgrades, 4=Trophies
    var showChampionPicker by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showFullscreenVideo by remember { mutableStateOf(false) }

    val ownedHeroes = remember(records.unlockedHeroes) {
        HeroType.entries.filter { it.name in records.unlockedHeroes }.ifEmpty { listOf(HeroType.SPUD) }
    }

    // Pressing back inside Shop or Fullscreen video returns to the Play Area
    BackHandler(enabled = showFullscreenVideo || (activeArea == 1 && !showChampionPicker)) {
        if (showFullscreenVideo) {
            showFullscreenVideo = false
        } else {
            activeArea = 0
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NightPlum),
    ) {
        val isLandscape = maxWidth > maxHeight
        val isNarrow = maxWidth < 380.dp
        val isShort = maxHeight < 700.dp

        // Epic Looping Battle Video of Nexi Fighting Mobs
        if (activeArea == 0) {
            EpicBattleVideoLoop(
                isFullScreen = showFullscreenVideo,
                onToggleFullScreen = { showFullscreenVideo = !showFullscreenVideo },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = R.drawable.img_nexi_banner,
                contentDescription = "Nexi's Playground arena key art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.44f,
            )
        }

        if (!showFullscreenVideo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to NightPlum.copy(alpha = 0.65f),
                                0.35f to NightPlum.copy(alpha = 0.40f),
                                0.72f to NightPlum.copy(alpha = 0.88f),
                                1.0f to NightPlum.copy(alpha = 0.98f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Shared top bar with Silver / Best Wave pills & audio toggles
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isLandscape) 960.dp else 560.dp)
                        .padding(horizontal = if (isNarrow) 12.dp else 16.dp, vertical = 8.dp),
                ) {
                    TopStatusAndAudioRow(
                        records = records,
                        soundEnabled = soundEnabled,
                        musicEnabled = musicEnabled,
                        onToggleSound = onToggleSound,
                        onToggleMusic = onToggleMusic,
                        onOpenSettings = { showSettingsDialog = true },
                    )
                }

                // Main area content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = if (isLandscape) 960.dp else 560.dp)
                        .padding(horizontal = if (isNarrow) 12.dp else 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeArea == 0) {
                        PlayAreaContent(
                            selectedHero = if (selectedHero in ownedHeroes) selectedHero else ownedHeroes.first(),
                            ownedCount = ownedHeroes.size,
                            difficulty = difficulty,
                            isLandscape = isLandscape,
                            isNarrow = isNarrow,
                            isShort = isShort,
                            onSelectDifficulty = onSelectDifficulty,
                            onOpenPicker = { showChampionPicker = true },
                            onWatchBattleVideo = { showFullscreenVideo = true },
                        )
                    } else {
                        TitleShopArea(
                            activeTab = shopTab,
                            onSelectTab = { shopTab = it },
                            selectedHero = selectedHero,
                            records = records,
                            onSelectHero = onSelectHero,
                            onUnlockHero = onUnlockHero,
                            onUnlockWeapon = onUnlockWeapon,
                            onUnlockRelic = onUnlockRelic,
                            onBuyMetaUpgrade = onBuyMetaUpgrade,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Bottom area switcher: PLAY | SHOP
                HomeAreaBottomBar(
                    activeArea = activeArea,
                    onSelectArea = { activeArea = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isLandscape) 600.dp else 560.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Owned Champion Picker Modal (opens when tapping PLAY)
        AnimatedVisibility(
            visible = showChampionPicker,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit = fadeOut() + scaleOut(targetScale = 0.95f),
        ) {
            ChampionPickerOverlay(
                ownedHeroes = ownedHeroes,
                selectedHero = selectedHero,
                totalHeroes = HeroType.entries.size,
                onSelectHero = onSelectHero,
                onConfirmPlay = {
                    showChampionPicker = false
                    onPlay()
                },
                onOpenShop = {
                    showChampionPicker = false
                    shopTab = 0
                    activeArea = 1
                },
                onDismiss = { showChampionPicker = false },
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                controlMode = records.controlMode,
                screenShakeEnabled = records.screenShakeEnabled,
                showKeyHints = records.showKeyHints,
                joystickFixed = records.joystickFixed,
                autoAim = records.autoAim,
                soundEnabled = soundEnabled,
                musicEnabled = musicEnabled,
                difficulty = difficulty,
                onSetControlMode = onSetControlMode,
                onSetScreenShake = onSetScreenShake,
                onSetShowKeyHints = onSetShowKeyHints,
                onSetJoystickFixed = onSetJoystickFixed,
                onSetAutoAim = onSetAutoAim,
                onToggleSound = onToggleSound,
                onToggleMusic = onToggleMusic,
                onSelectDifficulty = onSelectDifficulty,
                onDismiss = { showSettingsDialog = false }
            )
        }
    }
}

@Composable
private fun PlayAreaContent(
    selectedHero: HeroType,
    ownedCount: Int,
    difficulty: Difficulty,
    isLandscape: Boolean,
    isNarrow: Boolean,
    isShort: Boolean,
    onSelectDifficulty: (Difficulty) -> Unit,
    onOpenPicker: () -> Unit,
    onWatchBattleVideo: () -> Unit = {},
) {
    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BrandHeader(isNarrow = false, isShort = true)
                Spacer(Modifier.height(8.dp))
                BattleVideoPillButton(onClick = onWatchBattleVideo)
                Spacer(Modifier.height(10.dp))
                DifficultyBar(difficulty = difficulty, onSelectDifficulty = onSelectDifficulty)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SelectedChampionStageCard(
                    hero = selectedHero,
                    ownedCount = ownedCount,
                    onClick = onOpenPicker,
                )
                Spacer(Modifier.height(14.dp))
                ComicButton(
                    text = stringResource(R.string.action_play),
                    onClick = onOpenPicker,
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = AmberGold,
                    shadowColor = AmberGoldDark,
                    height = 56.dp,
                    tag = "play_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(if (isShort) 2.dp else 8.dp))
            BrandHeader(isNarrow = isNarrow, isShort = isShort)
            BattleVideoPillButton(onClick = onWatchBattleVideo)
            SelectedChampionStageCard(
                hero = selectedHero,
                ownedCount = ownedCount,
                onClick = onOpenPicker,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 12.dp),
            ) {
                DifficultyBar(difficulty = difficulty, onSelectDifficulty = onSelectDifficulty)
                ComicButton(
                    text = stringResource(R.string.action_play),
                    onClick = onOpenPicker,
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = AmberGold,
                    shadowColor = AmberGoldDark,
                    height = if (isShort) 52.dp else 58.dp,
                    tag = "play_button",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun BattleVideoPillButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0x3300E5FF),
        border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.65f)),
        modifier = Modifier
            .height(36.dp)
            .testTag("watch_battle_video_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = null,
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "CINEMATIC BATTLE [LOOP]",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp
                )
            )
        }
    }
}

@Composable
private fun BrandHeader(isNarrow: Boolean, isShort: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "NEXI'S",
            style = MaterialTheme.typography.headlineMedium.copy(
                color = NexiCyan,
                letterSpacing = if (isNarrow) 5.sp else 7.sp,
                fontSize = if (isShort) 16.sp else 20.sp,
            ),
        )
        Text(
            text = "PLAYGROUND",
            style = MaterialTheme.typography.displaySmall.copy(
                color = AmberGold,
                letterSpacing = if (isNarrow) 1.8.sp else 3.sp,
                fontSize = when {
                    isShort -> 30.sp
                    isNarrow -> 33.sp
                    else -> 40.sp
                },
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.tagline),
            style = MaterialTheme.typography.labelSmall.copy(
                color = CreamParchment.copy(alpha = 0.85f),
                letterSpacing = 0.8.sp,
                fontSize = if (isNarrow) 10.sp else 11.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SelectedChampionStageCard(
    hero: HeroType,
    ownedCount: Int,
    onClick: () -> Unit,
) {
    val accent = Color(hero.accentColor)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_champion_card")
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SurfacePlumElevated.copy(alpha = 0.92f),
                        SurfacePlum.copy(alpha = 0.94f),
                    ),
                ),
            )
            .border(2.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f))
                .border(2.dp, accent.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            HeroAvatarCanvas(hero = hero, modifier = Modifier.size(82.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = hero.displayName,
                color = CreamParchment,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                ),
            )
            RarityPill(hero.title, accent)
            if (hero.bonusStats.maxShield > 0) {
                Icon(Icons.Rounded.Shield, "Starts with shield", tint = NexiCyan, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = hero.perkSummary,
            color = CreamMuted,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(NightPlum.copy(alpha = 0.65f))
                .border(1.5.dp, Color(hero.abilityColorHex).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = upgradeIcon(hero.abilityIconKey),
                contentDescription = hero.abilityName,
                tint = Color(hero.abilityColorHex),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "${hero.abilityName}: ${hero.abilityDesc}",
                color = Color(hero.abilityColorHex),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap to choose from $ownedCount owned champion${if (ownedCount == 1) "" else "s"}",
            color = NexiCyan.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        )
    }
}

@Composable
private fun HomeAreaBottomBar(
    activeArea: Int,
    onSelectArea: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .clip(RoundedCornerShape(18.dp))
            .background(SurfacePlum.copy(alpha = 0.96f))
            .border(2.5.dp, InkDark, RoundedCornerShape(18.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HomeAreaNavItem(
            label = "PLAY",
            icon = if (activeArea == 0) Icons.Rounded.SportsEsports else Icons.Outlined.SportsEsports,
            selected = activeArea == 0,
            accent = AmberGold,
            tag = "nav_play_area",
            onClick = { onSelectArea(0) },
            modifier = Modifier.weight(1f),
        )
        HomeAreaNavItem(
            label = "SHOP",
            icon = if (activeArea == 1) Icons.Rounded.Storefront else Icons.Outlined.Storefront,
            selected = activeArea == 1,
            accent = NexiCyan,
            tag = "nav_shop_area",
            onClick = { onSelectArea(1) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HomeAreaNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent else Color.Transparent)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) InkDark else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) InkDark else CreamMuted,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = if (selected) InkDark else CreamMuted,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            ),
        )
    }
}

@Composable
private fun TopStatusAndAudioRow(
    records: PlayerRecords,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TopPill(label = "SILVER", value = "${records.silver}", accent = Color(0xFFE2E8F0))
            if (records.bestWave > 0) {
                TopPill(label = "BEST", value = "W${records.bestWave}", accent = AmberGold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .testTag("title_settings_button")
                    .clip(CircleShape)
                    .background(SurfacePlum.copy(alpha = 0.9f))
                    .border(2.dp, InkDark, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Game Settings",
                    tint = NexiCyan,
                )
            }
            IconButton(
                onClick = onToggleMusic,
                modifier = Modifier
                    .testTag("title_music_toggle")
                    .clip(CircleShape)
                    .background(SurfacePlum.copy(alpha = 0.9f))
                    .border(2.dp, InkDark, CircleShape),
            ) {
                Icon(
                    imageVector = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                    contentDescription = stringResource(R.string.label_music),
                    tint = if (musicEnabled) NexiCyan else CreamMuted,
                )
            }
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .testTag("title_sound_toggle")
                    .clip(CircleShape)
                    .background(SurfacePlum.copy(alpha = 0.9f))
                    .border(2.dp, InkDark, CircleShape),
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.label_sound),
                    tint = if (soundEnabled) AmberGold else CreamMuted,
                )
            }
        }
    }
}

@Composable
private fun DifficultyBar(
    difficulty: Difficulty,
    onSelectDifficulty: (Difficulty) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfacePlum.copy(alpha = 0.9f))
            .border(2.dp, InkDark, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Difficulty.entries.forEach { diff ->
            val selected = diff == difficulty
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("diff_${diff.id}")
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) AmberGold else Color.Transparent)
                    .clickable { onSelectDifficulty(diff) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = diff.label,
                    color = if (selected) InkDark else CreamMuted,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TopPill(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfacePlum.copy(alpha = 0.92f))
            .border(2.dp, InkDark, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(text = "$label $value", color = accent, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
    }
}
