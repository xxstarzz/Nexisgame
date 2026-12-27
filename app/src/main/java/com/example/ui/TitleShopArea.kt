package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerRecords
import com.example.game.GameCatalog
import com.example.game.HeroType
import com.example.game.RelicDef
import com.example.game.WeaponType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldDark
import com.example.ui.theme.CreamMuted
import com.example.ui.theme.CreamParchment
import com.example.ui.theme.InkDark
import com.example.ui.theme.LimeXp
import com.example.ui.theme.NexiCyan
import com.example.ui.theme.NexiCyanDark
import com.example.ui.theme.SurfacePlum
import com.example.ui.theme.SurfacePlumElevated

@Composable
fun TitleShopArea(
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    selectedHero: HeroType,
    records: PlayerRecords,
    onSelectHero: (HeroType) -> Unit,
    onUnlockHero: (HeroType) -> Unit,
    onUnlockWeapon: (WeaponType) -> Unit,
    onUnlockRelic: (RelicDef) -> Unit,
    onBuyMetaUpgrade: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // Shop header summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "SHOP",
                    color = AmberGold,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp,
                    ),
                )
                Text(
                    text = "Heroes ${records.unlockedHeroes.size}/${HeroType.entries.size} • " +
                        "Weapons ${records.unlockedWeapons.size}/${WeaponType.entries.size} • " +
                        "Relics ${records.unlockedRelics.size}/${GameCatalog.allRelics.size}",
                    color = CreamMuted,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Scrollable 5-tab bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShopTabChip("Champions", activeTab == 0, { onSelectTab(0) }, "tab_heroes")
            ShopTabChip("Weapons", activeTab == 1, { onSelectTab(1) }, "tab_weapons")
            ShopTabChip("Relics", activeTab == 2, { onSelectTab(2) }, "tab_relics")
            ShopTabChip("Upgrades", activeTab == 3, { onSelectTab(3) }, "tab_upgrades")
            ShopTabChip(
                "Trophies (${records.trophies.size}/${GameCatalog.trophies.size})",
                activeTab == 4,
                { onSelectTab(4) },
                "tab_trophies",
            )
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable catalog list
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (activeTab) {
                0 -> {
                    HeroType.entries.forEach { hero ->
                        val unlocked = hero.name in records.unlockedHeroes
                        ShopHeroRowCard(
                            hero = hero,
                            selected = unlocked && hero == selectedHero,
                            unlocked = unlocked,
                            canAfford = records.silver >= hero.unlockCost,
                            onClick = { onSelectHero(hero) },
                            onUnlock = { onUnlockHero(hero) },
                        )
                    }
                }

                1 -> {
                    WeaponType.entries.forEach { weapon ->
                        val unlocked = weapon.name in records.unlockedWeapons
                        val affordable = !unlocked && records.silver >= weapon.unlockCost
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weapon_card_${weapon.name.lowercase()}")
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (unlocked) SurfacePlumElevated.copy(alpha = 0.94f) else SurfacePlum.copy(alpha = 0.80f))
                                .border(2.dp, if (unlocked) Color(weapon.accentHex) else InkDark, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WeaponGlyphBadge(type = weapon, borderColor = if (unlocked) Color(weapon.accentHex) else InkDark)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = weapon.displayName,
                                        color = if (unlocked) CreamParchment else CreamMuted,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                                    )
                                    RarityPill(weapon.tag, Color(weapon.accentHex))
                                }
                                Text(
                                    text = "${weapon.desc} • ${weapon.dmg.toInt()} DMG",
                                    color = CreamMuted,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (unlocked) {
                                Text("OWNED", color = LimeXp, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                            } else {
                                ComicButton(
                                    text = "${weapon.unlockCost}",
                                    onClick = { onUnlockWeapon(weapon) },
                                    enabled = affordable,
                                    icon = Icons.Rounded.Lock,
                                    containerColor = AmberGold,
                                    shadowColor = AmberGoldDark,
                                    height = 48.dp,
                                    tag = "unlock_weapon_${weapon.name.lowercase()}",
                                    modifier = Modifier.width(88.dp),
                                )
                            }
                        }
                    }
                }

                2 -> {
                    GameCatalog.allRelics.forEach { relic ->
                        val unlocked = relic.id in records.unlockedRelics
                        val affordable = !unlocked && records.silver >= relic.unlockCost
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("relic_unlock_card_${relic.id}")
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (unlocked) SurfacePlumElevated.copy(alpha = 0.94f) else SurfacePlum.copy(alpha = 0.80f))
                                .border(2.dp, if (unlocked) Color(relic.colorHex) else InkDark, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RelicBadge(relic = relic, modifier = Modifier.size(40.dp), iconSize = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = relic.name,
                                        color = if (unlocked) CreamParchment else CreamMuted,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    RarityPill(relic.rarity.label, relic.rarity.color)
                                }
                                Text(
                                    text = relic.desc,
                                    color = CreamMuted,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (unlocked) {
                                Text("OWNED", color = LimeXp, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                            } else {
                                ComicButton(
                                    text = "${relic.unlockCost}",
                                    onClick = { onUnlockRelic(relic) },
                                    enabled = affordable,
                                    icon = Icons.Rounded.Lock,
                                    containerColor = AmberGold,
                                    shadowColor = AmberGoldDark,
                                    height = 48.dp,
                                    tag = "unlock_relic_${relic.id}",
                                    modifier = Modifier.width(88.dp),
                                )
                            }
                        }
                    }
                }

                3 -> {
                    GameCatalog.metaUpgrades.forEach { upg ->
                        val lvl = when (upg.id) {
                            "hp" -> records.metaHp
                            "dmg" -> records.metaDmg
                            "spd" -> records.metaSpd
                            else -> records.metaGold
                        }
                        val maxed = lvl >= upg.maxLevel
                        val cost = upg.baseCost * (lvl + 1)
                        val affordable = !maxed && records.silver >= cost
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfacePlum.copy(alpha = 0.94f))
                                .border(2.dp, if (affordable) NexiCyan else InkDark, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfacePlumElevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Upgrade, contentDescription = null, tint = NexiCyan)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${upg.name}  Lv $lvl/${upg.maxLevel}",
                                        color = CreamParchment,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                    )
                                    Text(
                                        text = upg.desc,
                                        color = CreamMuted,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    )
                                }
                            }
                            ComicButton(
                                text = if (maxed) "MAX" else "$cost",
                                onClick = { onBuyMetaUpgrade(upg.id) },
                                enabled = affordable,
                                containerColor = NexiCyan,
                                shadowColor = NexiCyanDark,
                                height = 48.dp,
                                tag = "buy_meta_${upg.id}",
                                modifier = Modifier.width(86.dp),
                            )
                        }
                    }
                }

                else -> {
                    GameCatalog.trophies.forEach { t ->
                        val unlocked = t.id in records.trophies
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (unlocked) SurfacePlumElevated.copy(alpha = 0.95f)
                                    else SurfacePlum.copy(alpha = 0.72f),
                                )
                                .border(2.dp, if (unlocked) AmberGold else InkDark, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = t.name,
                                tint = if (unlocked) AmberGold else CreamMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = t.name,
                                    color = if (unlocked) CreamParchment else CreamMuted,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                )
                                Text(
                                    text = t.desc,
                                    color = CreamMuted,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                )
                            }
                            Text(
                                text = if (unlocked) "EARNED" else "+${t.rewardSilver}",
                                color = if (unlocked) LimeXp else AmberGold,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ShopTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) SurfacePlumElevated else SurfacePlum.copy(alpha = 0.85f))
            .border(2.dp, if (selected) NexiCyan else InkDark, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) NexiCyan else CreamMuted,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShopHeroRowCard(
    hero: HeroType,
    selected: Boolean,
    unlocked: Boolean,
    canAfford: Boolean,
    onClick: () -> Unit,
    onUnlock: () -> Unit,
) {
    val border = if (selected) Color(hero.accentColor) else InkDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_card_${hero.name.lowercase()}")
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    selected -> SurfacePlumElevated.copy(alpha = 0.96f)
                    unlocked -> SurfacePlum.copy(alpha = 0.92f)
                    else -> SurfacePlum.copy(alpha = 0.72f)
                },
            )
            .border(if (selected) 2.5.dp else 2.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = if (unlocked) onClick else onUnlock)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            HeroAvatarCanvas(hero = hero, modifier = Modifier.size(48.dp))
            if (!unlocked) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(InkDark),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = AmberGold, modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = hero.displayName,
                    color = if (unlocked) CreamParchment else CreamMuted,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                RarityPill(hero.title, Color(hero.accentColor))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = hero.perkSummary,
                color = CreamMuted,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = upgradeIcon(hero.abilityIconKey),
                    contentDescription = hero.abilityName,
                    tint = Color(hero.abilityColorHex),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "${hero.abilityName}: ${hero.abilityDesc}",
                    color = Color(hero.abilityColorHex),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (!unlocked) {
            ComicButton(
                text = "${hero.unlockCost}",
                onClick = onUnlock,
                enabled = canAfford,
                icon = Icons.Rounded.Lock,
                containerColor = AmberGold,
                shadowColor = AmberGoldDark,
                height = 48.dp,
                tag = "unlock_hero_${hero.name.lowercase()}",
                modifier = Modifier.width(88.dp),
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Equipped",
                tint = LimeXp,
                modifier = Modifier.size(22.dp),
            )
        } else if (hero.bonusStats.maxShield > 0) {
            Icon(Icons.Rounded.Shield, "Starts with shield", tint = NexiCyan, modifier = Modifier.size(18.dp))
        } else {
            Text("OWNED", color = LimeXp, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
        }
    }
}
