package com.example

/**
 * Desktop resource ID table mirroring app/src/main/res/values/strings.xml and drawables
 * so shared Android UI files compile and render unmodified on PC Desktop.
 */
object R {
    object string {
        const val app_name = 1
        const val tagline = 2
        const val action_play = 3
        const val action_retry = 4
        const val action_resume = 5
        const val action_home = 6
        const val action_next_wave = 7
        const val action_endless = 8
        const val action_slam = 9
        const val action_dash = 10
        const val action_bonk_dash = 11
        const val action_reroll = 12
        const val action_merge = 13
        const val action_recycle = 14
        const val action_buy = 15
        const val label_pause = 16
        const val label_sound = 17
        const val label_music = 18
        const val label_best_wave = 19
        const val label_best_kills = 20
        const val label_choose_hero = 21
        const val label_level_up = 22
        const val label_shrine = 23
        const val label_wave_shop = 24
        const val label_paused = 25
        const val label_game_over = 26
        const val label_victory = 27
        const val label_weapons = 28
        const val label_stats = 29

        internal val values: Map<Int, String> = mapOf(
            app_name to "Nexi's Playground",
            tagline to "26 HEROES • 28 WEAPONS • 24 RELICS",
            action_play to "PLAY",
            action_retry to "PLAY AGAIN",
            action_resume to "RESUME",
            action_home to "MENU",
            action_next_wave to "NEXT FLOOR",
            action_endless to "ENDLESS",
            action_slam to "SLAM",
            action_dash to "DASH",
            action_bonk_dash to "SLAM",
            action_reroll to "REROLL",
            action_merge to "MERGE",
            action_recycle to "SELL",
            action_buy to "BUY",
            label_pause to "Pause",
            label_sound to "Sound",
            label_music to "Music",
            label_best_wave to "Best Floor",
            label_best_kills to "Best KOs",
            label_choose_hero to "Heroes",
            label_level_up to "LEVEL UP!",
            label_shrine to "SHRINE BLESSING!",
            label_wave_shop to "TOWER SHOP",
            label_paused to "PAUSED",
            label_game_over to "BONKED!",
            label_victory to "PLAYGROUND CHAMPION!",
            label_weapons to "WEAPONS",
            label_stats to "STATS",
        )
    }

    object drawable {
        const val ic_nexi_fg = 101
        const val img_nexi_banner = 102
        const val img_nexi_battle_loop = 103
        const val img_nexi_epic_battle_1798384561242 = 104

        internal val paths: Map<Int, List<String>> = mapOf(
            ic_nexi_fg to listOf("images/ic_nexi_fg.jpg", "ic_nexi_fg.jpg"),
            img_nexi_banner to listOf("images/img_nexi_banner.jpg", "img_nexi_banner.jpg"),
            img_nexi_battle_loop to listOf("img_nexi_battle_loop.jpg", "images/img_nexi_battle_loop.jpg", "images/img_nexi_banner.jpg"),
            img_nexi_epic_battle_1798384561242 to listOf("img_nexi_epic_battle_1798384561242.jpg", "images/img_nexi_banner.jpg"),
        )
    }
}
