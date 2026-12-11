package com.txspot.android

/**
 * The in-app changelog (v1.0.4): every released version,
 * newest first, in plain language for ordinary users.
 * The bullets are written the same way as the public
 * release notes — what changed for the user, not code.
 */
data class ChangelogEntry(
    val version: String,
    val date: String,
    val zh: List<String>,
    val en: List<String>
)

val CHANGELOG: List<ChangelogEntry> = listOf(
    ChangelogEntry(
        version = "1.1.46",
        date = "2026-12-11",
        zh = listOf(
            "拿掉了首页的一行草稿提示：闲置时不再提醒你还有没清掉的草稿，想看草稿、清草稿还是进动态路线页，跟以前一样。"
        ),
        en = listOf(
            "Removed the draft reminder row from the home sheet: the idle screen no longer reminds you about drafts you haven't cleared — drafts are still there on the dynamic route page, where you can look at them or clear them as before."
        )
    ),
    ChangelogEntry(
        version = "1.1.45",
        date = "2026-12-11",
        zh = listOf(
            "修了几处容易让人犯迷糊的逻辑：跟随锁现在会记住了，杀掉重进也不会丢；单点喂食时锁着跟随，地图偏了会自己拉回图钉上；万一正在切换喂食种类时 App 被杀掉，回来会接着喂最新开始的那一份，不会跳回旧的。"
        ),
        en = listOf(
            "Fixed a few logic quirks that were easy to misread: the follow lock is now remembered across a killed process; while a single-point feed runs with follow on, the map pulls itself back onto the pin if it drifts away; and if the app is killed right in the middle of switching feed types, it comes back to the newest feed instead of jumping back to the old one."
        )
    ),
    ChangelogEntry(
        version = "1.1.44",
        date = "2026-12-11",
        zh = listOf(
            "修了标点逻辑的两处毛病：闲置的地图不再画草稿，草稿只在进标点编辑时才画；开始喂食、重进 App 时地图会跟到喂食的那个点，不会再留在上次看的地方；动态路线页里切到哪半边，下次进页还是哪半边，「在地图上加站／加标点」也不会再开错编辑了。"
        ),
        en = listOf(
            "Fixed two mark-logic bugs: idle maps no longer draw drafts — they only appear while you are editing them. Starting a feed, or coming back to the app, now moves the map to the fed point instead of leaving it where you last looked. And the dynamic route page now remembers which half you were on, so \"add on the map\" no longer opens the wrong editor."
        )
    ),
    ChangelogEntry(
        version = "1.1.43",
        date = "2026-12-11",
        zh = listOf(
            "写给一直用 TXSpot 的你：从 1.1.43 开始，TXSpot 要转维护了。",
            "维护的意思很简单：不再加新功能了，但 App 照常用。真有严重问题——比如闪退、位置喂不出去——还会修；只是不会再一版接一版地加东西了。",
            "回头看这一轮，做了不少：路线和多标点合成了一个动态路线；一下子支持了十八种语言；首页的按钮收小了，「收藏这个地点」也不再折成两行；长按地图标点时手机会轻轻震一下；连 GitHub 上的仓库页都换了新样子。",
            "谢谢你一路用下来。TXSpot 还在，会一直在。"
        ),
        en = listOf(
            "A note to everyone who uses TXSpot: from 1.1.43 on, TXSpot is moving into maintenance.",
            "That simply means no new features — but the app keeps working exactly as it does now. If something serious breaks, like a crash or locations that won't feed, it will still be fixed; we just won't keep adding new things version after version.",
            "Looking back at this round: Route and Multi-mark became one Dynamic route; the app now speaks eighteen languages; the home buttons got smaller and \"Save this place\" fits on one line; long-pressing the map to add a mark gives a short buzz; even the GitHub repo page got a new look.",
            "Thank you for sticking with it. TXSpot is still here, and it will stay."
        )
    ),
    ChangelogEntry(
        version = "1.1.42",
        date = "2026-12-11",
        zh = listOf(
            "仓库页面换了新样子：打开 GitHub 上的 TXSpot 仓库，图标、功能介绍、截图都齐了，照着新写的说明三步就能上手；这版还把动态路线、语言切换和首页按钮又从头到尾查了一遍，没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "The GitHub repo page got a new look: open the TXSpot repository and you will find the icon, a proper feature tour and screenshots, with a three-step guide to get going. This version also re-checked the dynamic route page, the language switcher and the home buttons end to end and found nothing new, so nothing else changed."
        )
    ),
    ChangelogEntry(
        version = "1.1.41",
        date = "2026-12-11",
        zh = listOf(
            "语言齐了：最后五种语言也来了——荷兰语、波兰语、土耳其语、越南语、印尼语，设置里的语言列表现在一共十八门；不管你用哪种语言打开，首页、地图、定时、离线地图这些地方都已经是你的语言了。"
        ),
        en = listOf(
            "The language set is now complete: the last five arrived — Dutch, Polish, Turkish, Vietnamese and Indonesian — so the Language list in Settings now holds eighteen. Whichever one you pick, the home screen, the map, timers and offline maps all speak it."
        )
    ),
    ChangelogEntry(
        version = "1.1.40",
        date = "2026-12-11",
        zh = listOf(
            "又多了六种语言：西班牙语、葡萄牙语、俄语、阿拉伯语、印地语、意大利语，设置里的语言列表现在一共十三门；切到阿拉伯语时整个界面会左右翻转过来排，按钮和文字都跟着镜像，不会错位。"
        ),
        en = listOf(
            "Six more languages joined: Spanish, Portuguese, Russian, Arabic, Hindi and Italian — the Language list in Settings now holds thirteen. Switch to Arabic and the whole interface mirrors right-to-left, buttons and text included, so nothing lands out of place."
        )
    ),
    ChangelogEntry(
        version = "1.1.39",
        date = "2026-12-11",
        zh = listOf(
            "App 现在会说六种新语言了：简体中文、日语、韩语、法语、德语，还有繁體中文自己的独立版本；设置里的「语言」改成了一张列表，想用哪种点一下就换，整个 App 立刻跟着变，不用退出重进。"
        ),
        en = listOf(
            "The app now speaks six more languages — Simplified Chinese, Japanese, Korean, French, German, plus Traditional Chinese as its own entry — and the Language setting is now a list: tap one and the whole app switches at once, no need to leave and come back."
        )
    ),
    ChangelogEntry(
        version = "1.1.38",
        date = "2026-12-11",
        zh = listOf(
            "「路线」和「多标点」合成一个「动态路线」了：首页只剩一个入口，进去后顶上可以切换「路线」和「多标点」，两种走法、保存的配置和收藏都原样不动。"
        ),
        en = listOf(
            "Route and Multi-mark are now one Dynamic route: a single entry on the home card, with a switch at the top of the page between Route and Multi-mark — both ways of walking, and all saved walks and favorites, work exactly as before."
        )
    ),
    ChangelogEntry(
        version = "1.1.37",
        date = "2026-12-11",
        zh = listOf(
            "首页底部那排按钮收小了：「收藏这个地点」不再折成两行，收藏、历史、定时、路线、多标点、定时停六个按钮也都改小了一圈，卡片看着清爽多了；长按地图移图钉、长按加标点时手机会轻轻震一下，震动开关关了就不震。"
        ),
        en = listOf(
            "Tidied up the buttons on the home card: \"Save this place\" no longer wraps onto two lines, and the six shortcut buttons — Favorites, History, Timers, Route, Marks, Auto-stop — are all a little smaller, so the card feels lighter; long-pressing the map to move the pin or add a mark now gives a short buzz, which stays off when the haptics switch is off."
        )
    ),
    ChangelogEntry(
        version = "1.1.36",
        date = "2026-12-10",
        zh = listOf(
            "保护页与应用锁又查了一遍：六组开关、PIN 对话框、锁屏键盘、指纹、条款弹窗，都逐项对过了；还修了一个小问题——录屏提醒在新系统上一直没拿到读视频的权限，录好的屏发现不了，现在媒体权限要图片和视频两项都给了才算开。"
        ),
        en = listOf(
            "Went through the protection page and app lock once more — the six switch groups, the PIN dialog, the lock-screen keypad, fingerprint, and the terms popup — and fixed one small thing: on newer Android the recording reminder never had permission to read videos, so saved recordings went unnoticed; the media permission now counts as granted only when both photos and videos are allowed."
        )
    ),
    ChangelogEntry(
        version = "1.1.35",
        date = "2026-12-10",
        zh = listOf(
            "权限审计页又过了一遍：门页五态、Shizuku 配对、GPS 真归因、使用统计三张卡、被拦记录，都逐项对过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the permission audit page once more — the gate page's five states, Shizuku pairing, GPS attribution, the three usage-stat cards, and the blocked list — and found nothing new to fix this round."
        )
    ),
    ChangelogEntry(
        version = "1.1.34",
        date = "2026-12-10",
        zh = listOf(
            "设置页又过了一遍：六个二级页、更新检查、备份导入导出、开关即时生效，都逐项对过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through Settings once more — the six sub-pages, the update check, backup import and export, and switches that apply at once — and found nothing new to fix this round."
        )
    ),
    ChangelogEntry(
        version = "1.1.33",
        date = "2026-12-10",
        zh = listOf(
            "地图和搜索又查了一遍：手势、跟随锁定、图层切换、搜索建议、坐标确认、搜索失败，都逐项对过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the map and search once more — gestures, the follow lock, layer switching, search suggestions, coordinate entry, and search failures — and found nothing new to fix this round."
        )
    ),
    ChangelogEntry(
        version = "1.1.32",
        date = "2026-12-10",
        zh = listOf(
            "离线地图再查了一轮：下载、瓦片缓存、自定义区域、清余、图层切换，都逐项对过了；还修了一个小问题——导备份换瓦片的时候点清除缓存，会把刚换进来的瓦片删掉、行却还说已下载，现在缓存正忙的时候点清除会先弹一句提示、等安静了再清。"
        ),
        en = listOf(
            "Went through offline maps once more — downloads, the tile cache, custom regions, surplus cleanup, and layer switching — and fixed a small issue: clearing the cache while a backup import was swapping the tile tree could delete the freshly imported tiles while the rows still claimed they were downloaded; clearing now waits with a busy note until the cache is quiet."
        )
    ),
    ChangelogEntry(
        version = "1.1.31",
        date = "2026-12-10",
        zh = listOf(
            "定时与闹钟又查了一轮：新建、编辑、删除与重排、闹钟授权、自动停止、走路中补排，都逐项对过了；还修了一个小问题——响过的一次定时改个名字都存不了，点保存只会说时间已过，现在关掉的定时改名字、改地点都能正常保存了，亮着的过期定时照旧拦着。"
        ),
        en = listOf(
            "Went through timers and alarms once more — creating, editing, deleting and re-arming timers, the alarm permission, auto-stop, and re-arming while walking — and fixed a small issue: a one-off timer that already fired couldn't even be renamed, since saving only said the time had passed; a switched-off timer can now be renamed or re-pointed normally, while a switched-on expired one is still refused as before."
        )
    ),
    ChangelogEntry(
        version = "1.1.30",
        date = "2026-12-10",
        zh = listOf(
            "备份与恢复又查了一遍：导出与导入、备份合并、瓦片备份互斥、同名覆盖、坏行跳过，都逐项对过了；还修了一个小问题——短时间内连点两次导入，第二路会悄悄盖掉第一路、落下一个没人清理的临时目录，现在一次只导一路，正在导时再点会先提示等一下。"
        ),
        en = listOf(
            "Checked backup and restore once more — exporting and importing, merging backups, tile backup exclusivity, same-name overwrites, and skipping broken rows — and fixed a small issue: tapping import twice in a row used to let the second import silently replace the first and leave behind an orphaned temp folder, so now only one import runs at a time and a second tap just asks you to wait a moment."
        )
    ),
    ChangelogEntry(
        version = "1.1.29",
        date = "2026-12-10",
        zh = listOf(
            "收藏、历史与模板再核了一轮：收藏点置顶与改名、走路配置载入与开始、历史去重与 20 条上限、模板保存守门、备份合并计数，都逐项对过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through favorites, history, and templates once more — pinning and renaming saved places, loading and starting saved walks, history dedup and the 20-row cap, the template save guard, and backup merging counts — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.28",
        date = "2026-12-10",
        zh = listOf(
            "通知与后台行为又过了一遍：常驻通知、喂点死了提醒、看门狗停服通知、定时开火与停止、截屏提醒、后台恢复与自动停止，全都核对了一遍；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through notifications and background behaviour once more — the persistent notification, the feed-died alert, the watchdog stop notice, timer firing and stopping, the screenshot alert, background resume and auto-stop — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.27",
        date = "2026-12-10",
        zh = listOf(
            "悬浮球又过了一遍：开关当场生效、展开卡、拖动、暂停／恢复／停止、长按白环、转屏重夹、锁屏、失败记录与地图横幅，全都核对了一遍；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the floating ball once more — the switch taking effect at once, the expanded card, dragging, pause / resume / stop, the long-press ring, the rotation re-clamp, the lock screen, and the failure note with the map banner — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.26",
        date = "2026-12-10",
        zh = listOf(
            "保护页与应用锁又过了一遍：六组开关、PIN 对话框三步、锁屏数字键盘、错 5 次锁 30 秒、指纹、自动上锁、禁截屏、截屏提醒、忘记 PIN、条款弹窗，全都核对了一遍；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the protection page and the app lock once more — the six switch rows, the PIN dialog's three steps, the lock-screen keypad, the 30-second lockout after five wrong PINs, fingerprint, auto-lock, screenshot blocking, the screenshot alert, forgot-PIN, and the terms popup — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.25",
        date = "2026-12-10",
        zh = listOf(
            "权限审计页又过了一遍：门页五态、摘要三数、完整页六卡、三张统计卡、GPS 归因与采样、截屏提醒、门事件去重，全都核对了一遍；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the permission audit page once more — the gate page's five states, the three summary numbers, the six cards on the full page, the three usage-stat cards, GPS attribution and sampling, the screenshot alert, and gate-event dedup — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.24",
        date = "2026-12-10",
        zh = listOf(
            "设置页又过了一遍：主列表十一行、十一个子页、胶囊开关、更新检查、备份导入导出，都核过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the settings again — the eleven rows on the main list, the eleven sub-pages, the pill switches, the update check, and backup import and export — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.23",
        date = "2026-12-10",
        zh = listOf(
            "地图和搜索又过了一遍：缩放与缩放记忆、跟随锁拖图解锁、长按移图钉、搜索防抖与三路取消、坐标直达、图层切换，都核过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through the map and search again — zoom and zoom memory, the follow lock releasing on drag, long-press to move the pin, search debounce and its three ways to cancel, jumping straight to typed coordinates, and switching layers — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.22",
        date = "2026-12-10",
        zh = listOf(
            "离线地图又过了一遍：下载、重下、清余、清缓存、档位、图层、自定义区域、备份瓦片互斥，都核过了；这一轮没发现新的问题，什么都没改。"
        ),
        en = listOf(
            "Went through offline maps again — downloading, re-downloading, pruning leftovers, clearing the cache, the detail levels, layers, custom regions, and the backup tile swap — and found nothing new wrong, so nothing changed in this one."
        )
    ),
    ChangelogEntry(
        version = "1.1.21",
        date = "2026-12-10",
        zh = listOf(
            "定时与闹钟又过了一遍：定时列表、编辑页、开火、停止、精确闹钟授权、时区与改时钟、Doze，都核过了；修了撤销授权后正在走路时定时仍会悄悄全死的问题——现在走路时服务每分钟也会把缺失的闹钟补排回来。"
        ),
        en = listOf(
            "Went through timers and alarms again — the timer list, the editor, firing, stopping, the exact-alarm grant, timezones and clock changes, and Doze — and fixed the case where revoking the grant mid-feed still left the timers silently dead: the service now re-arms any missing alarms about once a minute while a feed runs."
        )
    ),
    ChangelogEntry(
        version = "1.1.20",
        date = "2026-12-10",
        zh = listOf(
            "收藏、历史与模板又过了一遍：收藏点改名与置顶、路线载入与开始、历史去重、模板保存守门、备份合并，都核过了；修了导入备份后「已导入」条数会把没落地的历史多算进去的问题。"
        ),
        en = listOf(
            "Went through favorites, history, and templates again — renaming and pinning saved places, loading and starting saved walks, history dedup, the template save guard, and backup merging — and fixed the import count: history rows dropped by the 20-row cap no longer count as imported."
        )
    ),
    ChangelogEntry(
        version = "1.1.19",
        date = "2026-12-10",
        zh = listOf(
            "通知与后台行为又过了一遍：常驻通知、看门狗、定时开火与停止、喂点死了提醒、截屏提醒、后台恢复、重新开始撤旧通知，都核过了，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Went through notifications and background behaviour again — the persistent notification, the watchdog, timer start and stop, the feed-died notice, the screenshot reminder, background resume, and clearing the old stopped-feed notices on restart — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.18",
        date = "2026-12-10",
        zh = listOf(
            "悬浮球又过了一遍：开关当场生效、单点球点按暂停、走路球点按不动、展开卡与 XX 收回、箭头指展开方向、长按一圈停喂点、转屏重夹、定时顶掉走路时卡片自己收起来，都核过了，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Went through the floating ball again — the switch taking effect at once, tapping the single-point ball to pause, the walk ball staying put on tap, the expanded card and its XX, the arrow pointing where the card opens, the long-press ring ending the feed, re-clamping on rotation, and the card folding itself when a timer tops a walk — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.17",
        date = "2026-12-10",
        zh = listOf(
            "保护页与应用锁又过了一遍：锁的开／关、改密码、指纹、自动上锁、禁截屏、截屏提醒、PIN 输错锁 30 秒、忘记 PIN，都核过了，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Went through the protection page and app lock again — turning the lock on and off, changing the PIN, fingerprint, auto-lock, screenshot blocking, the screenshot reminder, the 30-second lockout after five wrong PINs, and the forgotten-PIN reset — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.16",
        date = "2026-12-10",
        zh = listOf(
            "权限审计页再扫了一轮：门页五态、摘要卡三数、完整页、GPS 卡、截屏卡、三张统计卡、采样与归因、门事件去重，都核过了，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the permission audit page again — the five gate states, the three-number summary, the full page, the GPS card, the screenshot card, the three stats cards, sampling and attribution, and gate-event dedup — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.15",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：设置页——设置页与二级页、更新检查、备份导入与导出、模拟间隔、震动、伪装设置、悬浮球开关，没发现新的问题。"
        ),
        en = listOf(
            "Swept through the settings pages once more — the settings list and sub-pages, update checks, backup import and export, mock interval, haptics, disguise settings, and the floating ball switch — and found nothing new."
        )
    ),
    ChangelogEntry(
        version = "1.1.14",
        date = "2026-12-10",
        zh = listOf(
            "单点模拟时手动拖一下地图，跟随锁现在会自动解开：以前锁亮着、地图却不再跟图钉，图钉可能被拖出屏幕，只能再点按钮两次关了重开，现在拖图就解开，地图停在拖到的位置，再点锁又跟回去；走路时拖图还是 1 秒内弹回图钉，锁不解。",
            "离线圈地时搜地名点一条结果、或在坐标框里确认，现在只会把地图跳过去，不会再把图钉也移过去、更不会把正在跑的喂点改指到那去，画区域就是画区域。",
            "逐页扫查了一轮：地图与搜索——缩放、跟随、长按、搜索防抖与取消、坐标、图层切换、标点拖动，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "In single-point mode, dragging the map by hand now unlocks follow on its own: the lock used to stay lit while the map stopped following the pin, possibly dragging the pin off-screen, and the only way back was tapping the button twice to switch it off and on again. Now a drag unlocks it and the map stays where you dragged it; tapping the lock again follows the pin once more. While walking, a drag still snaps back to the pin within a second and the lock stays on.",
            "While drawing an offline region, picking a search result or confirming a coordinate now only moves the map there — it no longer moves the pin too, and it can no longer re-point a running feed to that place. Drawing a region is just drawing a region.",
            "Swept through maps and search once more — zoom, follow, long-press, search debounce and cancellation, coordinates, layer switching, and moving marks — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.1.13",
        date = "2026-12-10",
        zh = listOf(
            "清缓存更稳了：以前点完清缓存、马上离开离线页，瓦片删干净了、行却还写着已下载，地图上那片会一直空白，直到重下一次，现在行先改成没下载、再删瓦片，中途离开也不会再谎报。",
            "逐页扫查了一轮：离线地图——下载、重下、清余、清缓存、档位、图层、自定义区域、备份瓦片互斥，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "Clearing the cache is sturdier now: tapping clear and leaving the offline page right away used to delete every tile while the rows still claimed the packs were downloaded, leaving blank map tiles until the next download. Now the rows are cleared first and the tiles after, so leaving mid-wipe can no longer leave a false claim behind.",
            "Swept through offline maps once more — downloads, re-downloads, stale-tile cleanup, clearing the cache, detail levels, layers, custom regions, and backup tile exclusivity — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.1.12",
        date = "2026-12-10",
        zh = listOf(
            "撤掉「闹钟与提醒」授权后，定时不会再悄悄全死：以前授权一撤，系统就把已排的精确闹钟全取消了，定时列表里的开关却还亮着，开始定时不响、停止定时也不响，喂点一直跑到手动停，现在每次回到 App 都会把缺失的闹钟补排回来，没授权就按不精确的排，定时照常响。",
            "逐页扫查了一轮：定时与闹钟——定时列表、编辑页、开火、停止、精确闹钟授权、时区与改时钟、Doze，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "Revoking the exact-alarm permission no longer silently kills every timer: the system cancels the scheduled exact alarms when the permission is revoked, yet the switches in the timer list stayed on — start timers never fired, stop timers never fired, and a feed kept running until stopped by hand. Now every return to the app re-arms any missing alarms, falling back to inexact ones without the permission, so timers keep firing.",
            "Swept through timers and alarms once more — the list, the editor, firing, stopping, the exact-alarm permission, timezones and clock changes, and Doze — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.1.11",
        date = "2026-12-10",
        zh = listOf(
            "备份更稳了：连点两次导出，瓦片不会再被第二份导出打断；连导两份带瓦片的备份，瓦片也不会再互相串门。",
            "逐页扫查了一轮：备份与恢复——备份导出／导入、瓦片互斥、走路配置合并、自定义区域、老备份兼容，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "Backups are sturdier now: tapping export twice in a row no longer lets the second export interrupt the first one's tiles, and importing two tile-carrying backups back to back no longer mixes their tiles.",
            "Swept through backup and restore once more — exporting and importing backups, tile exclusivity, walk-config merging, custom regions, and old-backup compatibility — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.1.10",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：收藏、历史与模板——收藏点／路线改名／置顶／载入、历史记录、模板保存／载入、备份合并，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through favorites, history, and templates once more — renaming, pinning, and loading saved places and walks, history records, template saving and loading, and backup merging — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.9",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：通知与后台行为——常驻通知、看门狗、定时通知、截屏提醒、后台恢复、START_STICKY，通知 id 与后台各处逻辑，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through notifications and background behaviour once more — the persistent notification, the watchdog, timer notifications, the screenshot reminder, background resume, and START_STICKY — checking notification ids and background logic throughout, and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.8",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：悬浮球——开关、展开卡片、横版纯图标、XX 收回、箭头方向、转屏、锁屏外操作、暂停时长、定时顶掉走路，开关接线与球的各处逻辑，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the floating ball once more — the switch, the expanded card, the wide icon-only layout, the XX to fold it, the arrow direction, rotation, use outside the lock screen, the paused duration, and timers topping a walk — checking switch wiring and the ball's logic throughout, and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.7",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：保护页与应用锁——六组开关、PIN／指纹、锁屏倒计时、转屏、禁截屏、录屏提醒，开关接线与锁定逻辑，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the protection page and app lock once more — the six switch groups, PIN and fingerprint, the lock-screen countdown, rotation, screenshot blocking, and the screen-recording reminder — checking switch wiring and locking logic, and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.6",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：权限审计页——门页、摘要卡、完整页、GPS 卡、截屏卡、伪造投递统计、Shizuku 门与配对、AppOps 采样，开关接线与归因，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the permission audit page once more — the gate page, summary card, full page, GPS card, screenshot card, mock-feed stats, the Shizuku gate and pairing, and AppOps sampling — checking switch wiring and attribution, and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.5",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：设置页与各二级页——语言、图层、模拟间隔、定时、后台、伪装、离线、保护、关于、备份、更新日志，开关接线与转屏，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the settings page and its sub-pages once more — language, map layer, mock interval, timers, background, disguise, offline maps, protection, about, backup, and the changelog — checking switch wiring and rotation, and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.4",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：路线页与走路配置——增删改、保存／载入／改名、开始走路、转屏，没发现新的问题，这版只升了版本号。"
        ),
        en = listOf(
            "Swept through the route page and walk configs once more — adding, moving, deleting stops, saving, loading and renaming configs, starting walks, and rotation — and found nothing new, so this version only bumps the version number."
        )
    ),
    ChangelogEntry(
        version = "1.1.3",
        date = "2026-12-10",
        zh = listOf(
            "乒乓走路时，末尾两站落在同一个点上，端点站不会再连坐两份停留：以前走到倒数第二站坐完停留、下一站同点又坐一份，掉头时端点站还要再坐一份，同一站原地不动坐了两倍时间，现在只坐一份就往回走。",
            "逐页扫查了一轮：标点页与草稿标点——增删改、清除标点／清除上一个、开始走路、转屏，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "In ping-pong walks, an end mark sharing its spot with the previous mark no longer sits through two dwells in a row: it used to dwell once as the next mark and again when the walk turned around, sitting still for twice the dwell time — now it dwells once and heads back.",
            "Swept through the marks page and draft marks once more — adding, moving, deleting, clearing marks, clearing the last one, starting walks, and rotation — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.1.2",
        date = "2026-12-10",
        zh = listOf(
            "新开始的一趟不再继承上一趟的自动停止时间：以前手动开始后、默认 60 分钟还没到，一个开始定时开火顶掉它，新走路会在旧走路的截止时间提前停，只跑了半程，现在新走路按默认时长重新计时；主页弹窗里手设的「30 分钟后自动停止」不受影响，照旧在那个时间停。",
            "逐页扫查了一轮：定时与闹钟——定时列表、编辑页、开火、重排、时区、过期，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "A fresh feed no longer inherits the previous feed's auto-stop time: a start timer firing over a running feed used to stop the new feed at the old feed's deadline, halfway through its run — now the new feed gets the full default length again. A stop time set by hand in the home dialog still stands and stops at the time you picked.",
            "Swept through timers and alarms once more — the list, the editor, firing, re-scheduling, timezones, and expired timers — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.1.1",
        date = "2026-12-10",
        zh = listOf(
            "重下离线地图时在通知栏点取消，行不会再被清零：以前重下开始前要先清掉多余的瓦片，取消正好落在这个时候，行会从「已下载」变成「下载失败 0 张」，瓦片明明还在盘上，现在行会留着原来那份进度、显示「部分下载」，再点一次下载就能断点续下。",
            "逐页扫查了一轮：离线地图——下载／删除／清缓存／换缓存／自定义区域／图层，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "Cancelling a re-download from the notification no longer zeroes the row: the re-download first clears surplus tiles, and a cancel landing in that window used to turn a finished pack into \"failed, 0 tiles\" while the tiles were still on disk — now the row keeps its previous progress and shows as partially downloaded, so one more tap resumes it.",
            "Swept through offline maps once more — downloading, deleting, clearing the cache, swapping the cache, the hand-drawn custom region, and layers — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.1.0",
        date = "2026-12-10",
        zh = listOf(
            "连着导两份带瓦片的备份，第二份不会再把第一份正在换的瓦片换坏：以前第一份还没换完就导第二份，第二份会把共用的临时目录整个删掉再拷自己的，第一份已经拷好的瓦片没了、又不会再拷一遍，换完行却照写已下载，地图那片空白、续下也不会补，现在第二份会在门口被拦住、提示地图缓存正忙，瓦片这次不导，等一会儿再导就行。",
            "逐页扫查了一轮：备份与恢复——备份导出／导入、冲突框、瓦片换缓存、定时重排、自定义区域，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "Importing two tile-carrying backups back to back no longer corrupts the first one's tile swap: the second import used to wipe the shared temp dir the first was still copying into, and the first copy never revisited the files it had already written, so the swap landed with missing tiles under rows that still claimed the packs complete — now the second import is stopped at the door with a busy notice, and its tiles are skipped this time.",
            "Swept through backup and restore once more — exporting and importing backups, the conflict dialog, swapping the tile cache, re-arming timers, and the hand-drawn custom region — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.99",
        date = "2026-12-10",
        zh = listOf(
            "导入备份时，同一条走路换了个名字不会再变成两条：以前本机存着「公司路线」，再导一份同点列、叫「上班路」的备份，收藏路线栏里会出现两条一模一样的走路，从路线页开始走还会把「上次用过」记到另一条上，现在导入时认出来是同一条，不再重复。",
            "逐页扫查了一轮：收藏、历史与模板——收藏改名／置顶／去重、历史跟进、走路配置「上次用过」、模板载入，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "Importing a backup no longer duplicates a walk that was only renamed: if the phone already had a walk and the backup carried the same walk under another name, the favorites route tab used to show two identical walks, and starting one from its page recorded \"last used\" on the other one — now the import recognises it as the same walk.",
            "Swept through favorites, history, and templates once more — renaming and pinning favorites, deduplication, history follow-ups, the walk configs' \"last used\" time, and loading templates — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.98",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：通知与后台行为——常驻通知、定时开火通知、停止通知、看门狗通知、截屏提醒、滑掉后台恢复，没发现新的问题。"
        ),
        en = listOf(
            "Swept through notifications and background behaviour once more — the persistent notification, timer notifications, stop notifications, the watchdog notice, screenshot alerts, and resuming after the app is swiped away — and found nothing new."
        )
    ),
    ChangelogEntry(
        version = "1.0.97",
        date = "2026-12-10",
        zh = listOf(
            "点底部栏「上次连接」重新开始后，地图上的图钉会跟着跳回上次那个点：以前图钉还钉在你刚移到的地方，镜头也不动，看图钉以为喂的是那里，其实喂的是上次那个点，现在图钉和镜头都跟过去了。",
            "逐页扫查了一轮：主界面与底部展开栏——状态行、开始／停止按钮、暂停／继续、上次连接记录、底部展开栏各行、展开／收起，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "After tapping \"restart\" on the last connected row in the bottom sheet, the map pin now jumps back to that point: it used to stay where you had just moved it while the feed was actually running at the last point, and now the pin and the camera follow the feed.",
            "Swept through the home screen and the bottom sheet once more — the status line, the start and stop buttons, pause and resume, the last connected record, every row of the bottom sheet, and expanding and collapsing it — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.96",
        date = "2026-12-10",
        zh = listOf(
            "暂停模拟的时候，悬浮球顶上的时间不再冻住：以前一点暂停，球上的时间就停在暂停那一刻，通知栏和首页却还在往前走，现在三处都是同一个时间。",
            "逐页扫查了一轮：悬浮球——球显示／恢复、展开卡片、暂停／继续、长按停止、转屏后位置、球开关，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "While the feed is paused, the time on the floating ball no longer freezes: it used to stop at the moment of pausing while the notification and the home screen kept counting, and now all three show the same time.",
            "Swept through the floating ball once more — showing and restoring the ball, the expanded card, pause and resume, long-press to stop, its position after rotation, and the ball switch — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.95",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：保护页与应用锁——PIN 设置／改密码／关锁、指纹、锁定倒计时、转屏、切后台自动上锁，没发现新的问题。"
        ),
        en = listOf(
            "Swept through the protection page and app lock once more — setting, changing and turning off the PIN, fingerprint unlock, the lockout countdown, rotation, and auto-lock when the app goes to the background — and found nothing new."
        )
    ),
    ChangelogEntry(
        version = "1.0.94",
        date = "2026-12-10",
        zh = listOf(
            "搜地名的时候，点一条搜索结果、地图跳过去之后，再打开搜索框，空的搜索框下面不再挂着上一次搜出来的结果：以前点结果时正在跑的那一次搜索没停下来，搜完会把结果写进已经关掉的搜索框里，现在点结果也会先把那次搜索停掉。",
            "逐页扫查了一轮：地图与搜索——地图手势、图层切换、跟随锁定、长按选点、搜索防抖与取消、坐标搜索，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "When searching for a place and tapping a result to jump the map there, reopening the search no longer shows the previous search's results under an empty query: tapping a result used to leave the search that was still running, which then wrote its results back into the closed search box. Tapping a result now stops that search first.",
            "Swept through the map and search once more — map gestures, layer switching, follow lock, long-press to pick a point, search debounce and cancelling, coordinate search — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.93",
        date = "2026-12-10",
        zh = listOf(
            "「全部下载」那一行重下地图包的时候，图层勾选不再永远只勾标准地图：现在按七个洲里已有的图层来勾，七个洲都下过卫星图，重下时卫星图就是勾着的，不会悄悄丢掉；清除缓存进行中，各行的下载和删除按钮会变灰，清完再恢复。",
            "逐页扫查了一轮：离线地图——下载、断点续下、删除、重下、缓存上限和剪裁、自定义区域、图层，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "When re-downloading all map packs at once, the layer checkboxes no longer always default to the standard map only: they now follow the layers the seven continents already have, so satellite imagery is kept checked when the continents were downloaded with it, instead of being silently dropped. While the tile cache is being cleared, each row's download and delete buttons are greyed out until the wipe finishes.",
            "Swept through offline maps once more — downloading, resuming, deleting, re-downloading, the cache cap and trim line, custom regions and layers — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.92",
        date = "2026-12-10",
        zh = listOf(
            "从收藏里载入一条走路、再从路线页或标点页开始走的时候，历史和通知上显示的是第一个点的坐标，不是这条走路保存时的名字；现在显示的是名字，改过站的草稿照旧显示坐标。",
            "逐页扫查了一轮：路线页与走路配置——路线增删改、站数上限、速度和到终点胶囊、自定义速度和停留、走路配置的保存／载入／删除，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "When a saved walk was loaded from favorites and then started from the route or marks page, history and the notification showed the first stop's coordinates instead of the walk's saved name. The saved name is shown now; a draft edited after loading still shows the coordinates.",
            "Swept through the route page and walk configs once more — adding, moving and deleting stops, the stop limit, speed and end-mode capsules, custom speed and dwell, saving, loading and deleting walk configs — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.91",
        date = "2026-12-10",
        zh = listOf(
            "在同一个地方连标两个点、平滑走路的时候，后一个点的停留会被跳过、站号也直接跳过去；现在走到那儿会把两个停留都坐满，再往前走。",
            "逐页扫查了一轮：标点页与草稿标点——标点增删改、清除标点／清除上一个、开始走路、草稿保存，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "When two marks in a row sat on the same point, smooth walking skipped the second mark's dwell and jumped past its station number. The walker now sits out both dwells in turn before moving on.",
            "Swept through the marks page and draft marks once more — adding, moving and deleting marks, clearing marks and clearing the last one, starting a walk, draft persistence — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.90",
        date = "2026-12-10",
        zh = listOf(
            "一次开始定时开火失败（比如没给精确闹钟授权）之后，下次手动开始模拟会提前停——失败那次留下的停止时间被下次沿用了；现在只有启动成功了才写停止时间，启动失败什么都不留，下次按设置的时长走满。",
            "逐页扫查了一轮：定时与闹钟——一次／每日定时、开关、编辑、过期、时区／改时钟、精确闹钟授权、开机恢复、Doze，除了上面一处，没发现新的问题。"
        ),
        en = listOf(
            "After a start timer failed to fire (for example without the exact-alarm grant), the next manual feed stopped early — it inherited the stop time the failed firing had left behind. The stop time is now only written once the start has succeeded, so a failed firing leaves nothing behind and the next feed runs its full set length.",
            "Swept through timers and alarms once more — one-off and daily timers, switches, editing, expiry, timezone and clock changes, exact-alarm grant, boot restore, Doze — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.89",
        date = "2026-12-10",
        zh = listOf(
            "导入带瓦片的备份时，如果正好在下载离线地图，下载好的瓦片可能被换缓存换走，离线页却还写着已下载；现在换缓存前会等下载／删除／导出先停下，忙的时候这次只导数据，瓦片下次再导。",
            "导出带离线地图的备份时，如果正好在下载离线地图，备份里可能混进写了一半的坏瓦片；现在缓存忙的时候导出只导数据，瓦片这次不导出去。",
            "逐页扫查了一轮：备份与恢复——导出／导入、备份带瓦片／带自定义区域、定时列表闹钟重排、离线行一致性，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "Importing a backup with map tiles while a map pack was downloading could lose the tiles the download had just written while the offline page still said downloaded. The tile swap now waits for downloads, deletes and exports to finish, and skips the tiles this time when the cache is busy.",
            "Exporting a backup with offline maps while a map pack was downloading could pack a half-written tile into the backup. When the cache is busy the export now leaves the tiles out and exports the data only.",
            "Swept through backup and restore once more — export and import, backups with tiles and custom regions, timer alarm re-arming, offline row consistency — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.88",
        date = "2026-12-10",
        zh = listOf(
            "收藏里的路线点「载入」、再从路线页开始走，走完了回收藏看，行尾还是「还没用过」；现在这条路也会记「上次用过」，载入后改了站再走的不记。",
            "收藏里给一条走路改了名，历史里那次使用还留着旧名字；现在改名后历史里那行跟着变新名。",
            "逐页扫查了一轮：收藏与历史——收藏点改名／置顶／去重、历史记录写入与显示、「上次用过」时间、走路配置改名、备份导入与迁移，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "Loading a saved walk from Favorites and starting it from its page never updated its \"last used\" time, so the row kept saying \"never used\" after the walk really ran. Starting it now records the use; starting an edited draft does not.",
            "Renaming a saved walk left its old name in History. The history row the walk left behind now follows the new name.",
            "Swept through favorites and history once more — renaming, pinning, dedup, history writes and display, \"last used\" times, walk-config renames, backup import and migration — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.87",
        date = "2026-12-10",
        zh = listOf(
            "标点走路时，在设置里把移动方式从「跳跃」切回「平滑」，图钉会突然跳回之前走过的地方；现在跳跃模式也会记下当前标点的位置，切回来就从当前标点接着平滑走，不再瞬移。",
            "单点模拟暂停时，通知栏里显示的分钟数冻住了，App 里却还在走；现在暂停期间通知栏的分钟数也会跟着走，和 App 里一致。",
            "逐页扫查了一轮：走路与模拟运行——单点模拟、路线走路、标点走路、暂停／继续、速度／停留／到终点、自动停止、走路中断，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "While walking through marks, switching the move mode from Jump back to Smooth in Settings used to teleport the pin back to where the smooth walk had left off. Jump mode now records the current mark's position, so switching back resumes smoothly from that mark instead.",
            "While a single-point feed was paused, the minutes in the notification stayed frozen even though the app kept counting. The notification now keeps counting during a pause, matching the app.",
            "Swept through walking and mocking once more — single-point feeds, route walks, mark walks, pause and resume, speed, dwell, end behaviour, auto-stop, and interrupted walks — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.86",
        date = "2026-12-10",
        zh = listOf(
            "暂停模拟时，别的 App 拿到的是真定位，但审计页 GPS 卡上却把那段时间的访问写成「假定位」；现在暂停会把那段伪造时间断开，暂停期间的访问按真定位算，继续之后照旧是假定位。",
            "逐页扫查了一轮：权限审计页——门页摘要卡、三张统计卡、Shizuku 门、GPS 真归因、权限申请、被拦记录，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "While a feed was paused, other apps got real location again — but the audit page's GPS card still labelled visits in that window as mock location. Pausing now breaks the mock window, so visits during a pause count as real location, and visits after resuming count as mock again.",
            "Swept through the permission audit page once more — the gate summary, the three stats cards, the Shizuku gate, GPS attribution, permission requests, and blocked records — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.85",
        date = "2026-12-10",
        zh = listOf(
            "设了一个「停止模拟」的定时，到了时间却发现模拟早就停了——以前这时通知栏还会冒一条「定时停止」，像定时刚停了它一样；现在没在模拟时这条通知不发了，正在模拟时照旧发。",
            "逐页扫查了一轮：通知与后台行为——常驻通知、看门狗通知、截屏提醒、定时通知、滑掉后台重进恢复，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "With a \"stop mocking\" timer set, its time could arrive after the feed was already stopped — and the notification still claimed the timer had just stopped it. That notice no longer appears when nothing is running; while a feed is running it still does.",
            "Swept through notifications and background behaviour once more — the persistent notification, the watchdog notice, screenshot reminders, timer notices, and coming back after swiping the app away — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.84",
        date = "2026-12-10",
        zh = listOf(
            "走路线时把悬浮球边上的菜单展开，这时一个「开始模拟」的定时开火把走路顶掉了，展开的走路菜单会赖在单点模拟上，站名是空的、速度写 0.0；现在切到单点模拟时菜单自己收起来，球变回圆球。",
            "逐页扫查了一轮：悬浮球——出现与恢复、展开菜单、箭头方向、暂停与继续、转屏后的位置、开关当场生效，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "With the floating ball's walk menu open, a \"start mocking\" timer firing replaced the walk — but the expanded walk menu stayed over the single-point feed, with an empty station name and a speed of 0.0. The menu now folds itself away and the ball goes back to round.",
            "Swept through the floating ball once more — showing and restoring, the expanded menu, arrow direction, pause and resume, position after rotation, and the switch taking effect at once — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.83",
        date = "2026-12-10",
        zh = listOf(
            "锁屏上输错 5 次、30 秒锁定倒计时走完，「密码不对」那行红字会自己又冒出来；现在倒计时归零后页面干干净净，什么都不显示。",
            "逐页扫查了一轮：保护页与应用锁——PIN、指纹、禁截屏、录屏提醒、自动上锁、忘记 PIN，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "After five wrong PINs, once the 30-second lockout countdown ended, the \"wrong PIN\" line popped back up on its own; the lock screen is now clean when the countdown ends.",
            "Swept through the protection page and app lock once more — PIN, fingerprint, screenshot blocking, recording reminder, auto-lock, and forgotten PIN — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.82",
        date = "2026-12-10",
        zh = listOf(
            "搜地名的时候转一下手机，搜索会被打断、页面却写「没找到」；现在转屏后搜索会接着跑回来，结果正常显示。跟随锁开着时长按移图钉，地图以前不跟过去，现在会滑到新图钉上。",
            "逐页扫查了一轮：地图与搜索——图层切换、缩放、手势、搜坐标、搜地名、搜索结果、图钉跟随，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "Rotating the phone mid-search killed the search while the page claimed \"nothing found\"; the search now resumes after a rotation and the results come back. With follow locked, long-pressing to move the pin left the map behind; it now glides to the new pin.",
            "Swept through the map and search once more — layer switch, zoom, gestures, coordinate search, place search, search results, and pin follow — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.81",
        date = "2026-12-10",
        zh = listOf(
            "下载离线地图的时候导入一份带瓦片的备份，会把整份离线地图缓存换掉，下载到一半的瓦片丢了、行还写着已下载；现在这种时候只导数据、瓦片这次不导，等下完再导。",
            "逐页扫查了一轮：设置页——语言、图层、模拟、伪装、定时、后台常驻、离线地图、保护、关于、备份，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "Importing a backup that carries map tiles while a pack was downloading swapped the whole offline cache away — the half-downloaded tiles were gone while the row still claimed the pack complete; the tiles are now skipped this time and only the data is imported.",
            "Swept through the settings pages once more — language, map layer, mocking, disguise, timers, background keep-alive, offline maps, protection, about, and backup — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.80",
        date = "2026-12-10",
        zh = listOf(
            "路线页写着最多加 10 个站，实际能加到 100 个站；加满了弹的提示也写着 10 站，数字对不上。现在两处都改成 100 站，和实际能加的一致。",
            "逐页扫查了一轮：路线页——路线列表、站点增删改、速度／到终点胶囊、开始走／保存、走路中锁住，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "The route page said a route holds at most 10 stops, but it actually holds 100, and the \"route full\" toast said 10 too; both now say 100, matching the real limit.",
            "Swept through the route page once more — the stop list, adding, moving and deleting stops, speed and end-mode capsules, starting and saving a walk, and the walking locks — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.79",
        date = "2026-12-10",
        zh = listOf(
            "收藏里的点改了名字，历史里还留着旧名字，不用一次就一直是旧的；现在改名时历史里同一地点的那行也跟着改名。",
            "定时到了自动开始模拟，历史里查不到这次使用；现在定时开火也会记进历史，每天定时用的点每天都在历史最前面。",
            "逐页扫查了一轮：收藏与历史——收藏改名、置顶、删除、搜索、载入、开始走，历史记录与「上次用过」，模板与备份合并，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "Renaming a favorite left the old name in History until the place was used again; renaming now renames the history row at the same place too.",
            "A timer firing never left a trace in History, even though it starts a feed every day; timer starts are now recorded just like manual starts.",
            "Swept through favorites and history once more — renaming, pinning, deleting, searching, loading, and starting walks, history rows and \"last used\" times, templates, and backup merging — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.78",
        date = "2026-12-10",
        zh = listOf(
            "只改定时名字或地点、时间一字不动，点保存，正在等开火的那个闹钟会被取消重排，当天那次就不响了；现在只改名字／地点不碰闹钟，改时间才重排。",
            "逐页扫查了一轮：定时与闹钟——定时列表、过期一次定时、Doze 补排、开关一个定时全量重排、编辑页「时间已过」红字，除了上面这处，没发现新的问题。"
        ),
        en = listOf(
            "Saving a timer after only renaming it or changing its point cancelled and re-scheduled its pending alarm, so that day's firing was lost; a rename or point change now leaves the alarm alone, and only a time change re-schedules it.",
            "Swept through timers and alarms once more — the timer list, expired one-off timers, Doze re-arming, toggling one timer, and the editor's \"time already passed\" warning — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.77",
        date = "2026-12-10",
        zh = listOf(
            "从标点页、路线页开始走路，历史里查不到这次使用，设置里的「默认自动停止」也不起作用：同一趟从地图开始就都正常；现在两页开始走路也会记进历史、到时间自动停。",
            "第一次从标点页、路线页开始走路，不会弹出电池白名单提醒；模拟应用没选上时，审计页的使用统计里也少记一次被拦；现在都和地图页一致了。",
            "逐页扫查了一轮：标点页与草稿标点——标点列表、删除／上移／下移、清除上一个／全部清除、走路时锁住，除了上面这几处，没发现新的问题。"
        ),
        en = listOf(
            "Starting a walk from the marks or route page left no trace in History and ignored the default auto-stop length, while the same walk started from the map recorded both; both pages now record the walk and stop on time.",
            "A first start from the marks or route page never showed the battery whitelist hint, and a refused start there never reached the audit stats; both now match the map.",
            "Swept through the marks page and draft marks once more — the marks list, delete / move up / move down, clearing the last mark or all of them, and the walking lock — and found nothing new besides the fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.76",
        date = "2026-12-10",
        zh = listOf(
            "逐页扫查了一轮：主界面与底部展开栏——状态行、展开栏、上次连接、重新开始，没发现新的问题。"
        ),
        en = listOf(
            "Swept through the main screen and the bottom sheet once more — the status line, the expanded sheet, the last connection, and restarting — and found nothing new."
        )
    ),
    ChangelogEntry(
        version = "1.0.75",
        date = "2026-12-10",
        zh = listOf(
            "离线地图重下时，图层掉了、旧区域改小了，旧瓦片会赖在磁盘上：缓存总计照数、地图上照样看得见、点删除也删不掉；现在重下之前先把新下载不再用到的旧瓦片清掉，删得干净。重下时档位弹窗的图层勾选也会按这包已有的图层预选，不用再勾一次。",
            "逐页扫查了一轮：离线地图下载与缓存——下载、断点续下、删除、缓存统计、清除，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "When re-downloading an offline map with fewer layers, or a redrawn custom region, the old tiles used to stay on disk forever: still counted in the cache total, still visible on the map, and never removed by Delete; the re-download now clears the old tiles it no longer needs first. The level dialog also pre-selects the layers this package already has, so a re-download keeps them unless you uncheck one.",
            "Swept through offline map downloads and the tile cache once more — downloading, resuming, deleting, cache totals, and clearing — and found nothing new besides the fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.74",
        date = "2026-12-10",
        zh = listOf(
            "权限审计页的门页上，使用统计摘要里伪造投递那行漏了「部分成功」：只开过一次模拟、三个位置源只接住一部分，完整页写「部分成功 1 次」，门页摘要却写「成功 0 次 · 失败 0 次」，像是什么都没投递过；现在摘要那行也写全三数，和完整页一致。",
            "逐页扫查了一轮：权限审计页——权限申请、被拦记录、使用统计三张卡、绕不过的权限、Shizuku 门、GPS 真归因，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "On the audit gate page, the usage-stats summary dropped the partial count: with only a partially delivered mock session, the full page said \"Partially succeeded 1 time\" while the summary said \"Succeeded 0 times · Failed 0 times\", as if nothing had ever been delivered; the summary now shows all three numbers, matching the full page.",
            "Swept through the permission audit page once more — permission requests, blocked events, the three usage-stats cards, the permissions you cannot work around, the Shizuku gate, and GPS attribution — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.73",
        date = "2026-12-10",
        zh = listOf(
            "走路时悬浮球边缘的小箭头方向反了：球靠左、卡片向右展开，箭头却朝左；球靠右、卡片向左展开，箭头却朝右；现在箭头指向卡片展开的方向。",
            "逐页扫查了一轮：悬浮球——出现、展开卡、暂停／继续、长按光环、拖动、球开关、失败横幅，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "The small arrow on the floating ball's edge pointed the wrong way: with the ball on the left the card opens to the right but the arrow pointed left, and mirrored on the right; the arrow now points where the card opens.",
            "Swept through the floating ball once more — showing, the expanded card, pause / resume, the long-press ring, dragging, the ball switch, and the failure banner — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.72",
        date = "2026-12-10",
        zh = listOf(
            "搜地名时中途关掉搜索框，再打开会冒出一条没跑过的「没连上搜索服务器」，或一串给已删掉的词的结果：关框时在途的搜索没停，跑完照常把结果写回来；现在关掉搜索就把在途的搜索停掉。",
            "逐页扫查了一轮：地图与搜索——手势、缩放记忆、搜索、坐标输入、图层切换、坐标输入框、底部展开栏、重进恢复，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Closing the search box mid-search left the in-flight search running, so reopening it could show a \"could not reach the server\" line for a search that never ran, or results for a query that was already cleared; closing the search now stops the in-flight search too.",
            "Swept through the map and search once more — gestures, zoom memory, search, coordinate input, layer switching, the coordinate dialog, the bottom sheet, and re-entry — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.71",
        date = "2026-12-10",
        zh = listOf(
            "开了「闹钟与提醒」授权，定时还是按不精确的响：没授权时排的是不精确闹钟，给了授权也没人把它换成精确的，设置页却显示「已授予」；现在一给授权就全部重排成精确闹钟，不用再编辑定时、不用重启手机。",
            "逐页扫查了一轮：定时与闹钟——列表、编辑、开火、过期、时区、改时钟、开机重排、精确闹钟授权、备份导入定时，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Granting the \"Alarms & reminders\" access left timers on their inexact alarms: scheduled without the access, they were never upgraded to exact ones, while the settings page already said \"granted\"; now granting the access re-arms them all as exact at once, no timer edit or reboot needed.",
            "Swept through timers and alarms once more — the list, the editor, firing, expiry, timezones, clock changes, boot re-arming, the exact-alarm access, and backup import — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.70",
        date = "2026-12-10",
        zh = listOf(
            "备份以前不带手画的自定义区域：甲机画好区域、下好离线包，乙机导入后瓦片和下载记录都过来了，离线页上却看不到自定义包那行，删也删不掉；现在备份把手画的区域一起带上，导入后那行直接显示，能删能重下。",
            "逐页扫查了一轮：备份与恢复——导出、导入、冲突处理、合并、坏行、瓦片缓存搬家、定时重排，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "A backup used to leave out the hand-drawn custom region: after importing a pack downloaded for one, the tiles and the download record came over but the offline page showed no custom row to delete or re-download; now the backup carries the drawn region along, so the row shows up right after import.",
            "Swept through backup and restore once more — export, import, conflict handling, merging, broken rows, the tile cache move, and timer re-arming — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.69",
        date = "2026-12-10",
        zh = listOf(
            "新装后导入备份，走路配置以前一回地图就被旧数据迁移悄悄换掉——导入的配置整张没了，置顶也没了；现在迁移只在配置表还是空的时候跑，导入的配置原样保留。",
            "收藏路线里从没走过的配置，行尾以前写着「X 天前用过」——那其实是创建时间；现在写「还没用过」，走过一次后才显示上次用的时间。",
            "逐页扫查了一轮：收藏、历史与模板——收藏分栏、改名、置顶、删除、搜索、载入、开始走，历史记录与清空，模板与备份合并，除了上面两处，没发现新的问题。"
        ),
        en = listOf(
            "After a fresh install, importing a backup used to lose the imported walk configs the moment the map opened — the old data migration silently replaced them, pins included; now the migration only runs while the table is still empty, so imported configs stay as they are.",
            "A saved walk that was never walked used to say \"used X days ago\" in the favorites list — that was really its creation time; now it says \"Not used yet\", and only shows a last-used time after the first walk.",
            "Swept through favorites, history, and templates once more — the favorites tabs, rename, pin, delete, search, load, and start, history records and clearing, templates and backup merging, and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.68",
        date = "2026-12-10",
        zh = listOf(
            "路线或多标点的站全标在同一个地方时，以前点开始走 1 秒就弹「走完了」、模拟自己停了；现在原地一直喂着，直到你手动停，跟单标点一样。",
            "逐页扫查了一轮：单点喂、路线走、多标点走（平滑／跳跃）三种走法的速度、停留、到终点、暂停、恢复、中断，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "When every stop of a route or multi-mark walk sat on the same spot, starting it used to end after one second with a \"walk finished\" note and the feed stopping itself; now it keeps feeding in place until you stop it, just like a single mark.",
            "Swept through the runtime behaviour of all three walk modes — single point, route, and multi-mark (smooth / jump) — speed, dwell, end mode, pause, resume, and interruption, and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.67",
        date = "2026-12-10",
        zh = listOf(
            "模拟重新开始跑之后，通知栏里「模拟已停止」那条旧通知以前还挂着不走；现在一开始模拟就把它撤掉，通知栏里只剩正在跑的模拟。",
            "逐页扫查了一轮：全 App 每一处通知——常驻通知、定时通知、「模拟已停止」通知、看门狗通知、离线下载通知、截屏提醒通知——什么时候发、什么时候消失、会不会被顶掉、开关之后的状态，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "After a feed started running again, the old \"feed stopped\" notice used to stay in the notification shade; now it is dismissed the moment a feed starts, leaving only the live feed notification.",
            "Swept through every notification in the app once more — the persistent feed notice, timer notices, the \"feed stopped\" notice, the watchdog notice, offline download notices, and the screen-watch reminder — when each one appears, when it goes away, whether it can be replaced, and what happens after its switch changes, and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.66",
        date = "2026-12-10",
        zh = listOf(
            "路线页里自定义速度输好开始走、或者保存成配置之后，草稿以前还是记着旧的速度，下次进来得重输一遍；现在开始走、保存的那一刻草稿就记住这个自定义速度，和标点页一样。",
            "逐页扫查了一轮：全 App 每一个开关和胶囊——语言、图层、模拟间隔、定时、精确闹钟、省电白名单、悬浮窗、悬浮球、伪装、震动、应用锁、指纹、自动上锁、禁截屏、截屏提醒、模拟应用——点下去当场生效、状态和实际行为一致、重启后还在，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "On the route page, starting a walk or saving a config with a custom speed used to leave the draft remembering the old speed, so the custom value had to be typed again next time; now the draft remembers the custom speed the moment it is used, the same as the marks page.",
            "Swept through every switch and capsule in the app once more — language, map layer, mock interval, timers, exact alarms, battery whitelist, overlay, the floating ball, disguise, haptics, the app lock, fingerprint, auto-lock, screenshot blocking, the screen-watch reminder, and the mock app — each one applies at once, matches what it actually does, and survives a restart, and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.65",
        date = "2026-12-10",
        zh = listOf(
            "伪装页里自定义速度和每点停留是先输字、再按确认，输好字没按确认就转一下手机，输的字以前会被清空、胶囊还跳回原来的速度；现在输到一半的字和红字提示转屏后都留着，按确认才生效。",
            "逐页扫查了一轮：设置页语言、图层、模拟、定时、后台常驻、伪装、离线、保护、关于、备份、更新记录，转屏后状态都对了一遍，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "On the disguise page, custom speed and per-stop dwell are typed first and applied on confirm — rotating the phone before confirming used to wipe the typed text and flip the capsule back to the old speed; now the half-typed text and its error hint survive the turn, and nothing applies until confirm is tapped.",
            "Swept through every settings sub-page once more — language, map layer, mocking, timers, background keep-alive, disguise, offline maps, protection, about, backup, and the changelog — checking each one keeps its state across a rotation, and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.64",
        date = "2026-12-10",
        zh = listOf(
            "开了应用锁、输过 PIN 之后，转一下手机以前又得重新输一次 PIN——切语言、切深浅色也一样；现在同一次使用里转屏不再重新上锁，锁只在真正退出重进、或者切出去超过自动上锁时间后才出来。",
            "逐页扫查了一轮：PIN 设置与修改、指纹、自动上锁、禁截屏、截屏提醒、锁屏输错锁定、忘记 PIN 清数据都对了一遍，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "With the app lock on, rotating the phone used to ask for the PIN all over again — switching language or light/dark mode did the same; now rotating inside the same session no longer re-locks, and the lock only comes back on a real relaunch or after the auto-lock timeout.",
            "Swept through the protection page once more — PIN setup and change, fingerprint, auto-lock, screenshot blocking, the screen-watch reminder, lock-screen lockout, and the forgot-PIN wipe — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.63",
        date = "2026-12-10",
        zh = listOf(
            "备份以前不带离线地图的下载记录——导出勾上缓存、导回另一台手机，瓦片明明在里面，离线页却全显示「没下载」；反过来，本机原来下好的包，瓦片被换走了，行还显示「已下载」绿勾，地图上那片是空白；现在备份里带上下载记录，导回时行和瓦片一一对上。",
            "下一个大包下到一半杀掉 App，重进离线页，那行以前一直卡在「下载中」，进度条不动，整页所有「下载」按钮还都被灰掉；现在进页就认出这是残留，改成「部分下载」，点它断点续下。",
            "一个包先下高档位、再改成低档位重下，删包时以前只删低档位那几级，高档位那几 GB 瓦片赖在磁盘上——行说「没下载」，缓存总计还数着它们；现在重下成低档位时先把多出来的那几级清掉，删包后空间真还回来。",
            "逐页扫查了一轮：下载状态刷新、部分失败、失败瓦片、自定义区域删除、缓存上限、备份导入带瓦片都对了一遍，除了上面这三处，没发现新的问题。"
        ),
        en = listOf(
            "Backups used to leave out the offline map download records — export with the cache included, import on another phone, and the tiles were right there while the page showed every pack as “not downloaded”; the other way around, a pack this phone had downloaded kept its green check after its tiles were swapped away, with blank map tiles underneath; now the backup carries the records, so the rows match the tiles after an import.",
            "Killing the app halfway through a big download used to leave its row stuck on “downloading” with a frozen progress bar, and every Download button on the page greyed out; now opening the page recognises the leftover, turns it into “partially downloaded”, and tapping it resumes where it stopped.",
            "Downloading a pack at high detail and then re-downloading it at low detail used to leave the high-zoom tiles behind when the pack was deleted — the row said “not downloaded” while those gigabytes still sat on disk; now switching to a lower detail clears the surplus zoom levels first, so deleting a pack really gives the space back.",
            "Swept through the offline maps once more — download status refresh, partial failures, failed tiles, custom region delete, the cache limit, and backup import with tiles — and found nothing new besides the three fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.62",
        date = "2026-12-10",
        zh = listOf(
            "定时页列表以前是进页那一刻的旧快照——一个一次定时在页面开着时响了，接收器已经把它关掉，列表还显示开着；这时再动列表里任何一个开关，它会被悄悄复活成「开着、但永远不响」；现在列表开着时自己每两秒刷新，开关、保存、删除也都先读最新值再改，响过的定时不会再复活。",
            "开关／保存一个定时以前会把全部闹钟取消再重排，一个每日定时正好在开火时间已过、派发被系统压住的那几秒里会被推到明天、今天这次就没了；现在只取消＋重排改的那一个，别的定时不动。",
            "编辑页「时间已过」的红字警告以前转一下手机就没了——时间、重复这些输入转屏后都在，只有警告丢了；现在转屏后警告还在。",
            "逐页扫查了一轮：定时列表开关、编辑页、一次定时过期、时区／改时钟、备份导入重排、强行停止后补排都对了一遍，除了上面这三处，没发现新的问题。"
        ),
        en = listOf(
            "The timer list used to be a snapshot from the moment the page opened — when a one-off timer fired while the page was open, the receiver had already switched it off but the row still showed it on; touching any other switch then quietly brought it back as “on, but never fires again”; now the list refreshes itself every couple of seconds while open, and toggling, saving, or deleting first re-reads the latest list, so a spent timer no longer comes back.",
            "Toggling or saving one timer used to cancel and re-schedule every alarm, which could push a daily timer whose firing was held back a few seconds by the system to tomorrow, silently skipping today; now only the changed timer is cancelled and re-scheduled, and the others are left alone.",
            "The editor's red “time already passed” warning used to vanish on rotation — the time and repeat inputs survived, only the warning was lost; now the warning survives rotation too.",
            "Swept through the timer page once more — the list switches, the editor, expired one-off timers, timezone and clock changes, backup import re-scheduling, and re-arming after a force-stop — and found nothing new besides the three fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.61",
        date = "2026-12-10",
        zh = listOf(
            "路线页的速度和到终点胶囊，走路中改了以前没反应——点下去草稿变了，正在跑的那趟照旧走，还没有任何提示；现在走路中点它们会告诉你先停下来再改，和站点那几处一个做法。",
            "走标点时在悬浮球上点暂停，以前停留的时间在暂停里悄悄走完了——继续后直接起步，等于少坐了一会儿；现在暂停冻住停留，继续后把剩下的时间坐满再走。",
            "逐页扫查了一轮：路线页和标点页走路时的边界都对了一遍——开始／停止、倒退、循环、到终点、速度切换、暂停／继续、走完收尾，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "On the route page, the speed and end-of-route capsules used to do nothing while a walk was running — the draft changed, the walk kept going as before, with no message at all; now tapping them while walking tells you to stop first, like the stop rows already do.",
            "Pausing a multi-mark walk from the floating ball used to eat the dwell time — the pause quietly used up the rest of the sit, so resuming walked off at once; now the pause freezes the dwell, and the walk sits out the remaining time after resuming.",
            "Swept through the route and marks pages once more — starting and stopping, reversing, looping, the end of a walk, speed switching, pausing and resuming, and the finish — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.60",
        date = "2026-12-10",
        zh = listOf(
            "收藏路线栏里点「开始走」，以前走路还没开始、「上次用过」的时间就已经刷新了——点下去先记了一次，哪怕模拟应用被改掉、定位权限被拒、根本没走起来，时间也变了；现在只在走路真正开始那一刻才记，没走起来就不记。",
            "逐页扫查了一轮：收藏页坐标栏和路线栏、历史页、历史跟改名、备份导入覆盖、五张表解码都对了一遍，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Tapping “Start” on a saved walk in the favorites route tab used to refresh its “last used” time before the walk even began — even when the mock location app had been changed away or the location permission was refused and nothing walked; now it is only recorded the moment the walk really starts.",
            "Swept through the favorites and history pages once more — the coordinate and route tabs, history, rename follow-through, backup import overwrite, and the five table decoders — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.59",
        date = "2026-12-10",
        zh = listOf(
            "滑掉后台以后，通知栏以前看不到 TXSpot 在跑——常驻通知用的是不显示状态栏图标的静默等级，等于藏起来了；现在换成会显示图标的等级，滑掉后台也能一眼看到在跑，点通知回 App、点“停止”停掉都照常。",
            "底部展开栏里的“上次连接”行，点“重新开始”以前在模拟应用被改掉时会毫无反应——按下去什么都没发生，也没有一句提示；现在会告诉你要先选本 App 当模拟位置应用。",
            "在悬浮球上点了暂停以后，主页状态行以前还显示“模拟中·已喂 X 分钟”，分钟还在涨，像什么都没发生一样；现在前面会写上“已暂停”，和球、通知一个说法。分钟数还是按墙上时间算，和通知一样。",
            "逐页扫查了一轮：主界面三种状态、底部展开栏、上次连接、顶部横幅、球失败横幅、球的暂停状态都对了一遍，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "After swiping the app away, the shade used to show nothing about the feed — the persistent notification was on a silent importance that hides its status-bar icon; now it uses an importance that shows the icon, so you can see at a glance that it is still running. Tapping it opens the app and its Stop button still stops the feed.",
            "Tapping “Restart” on the “Last connected” row in the bottom sheet used to do nothing at all when the mock location app had been changed away — no message, no navigation; now it tells you to pick this app as the mock location app first.",
            "After pausing from the floating ball, the home status line used to keep saying “Mocking · X min” with the minutes still climbing, as if nothing had happened; now it says “Paused” up front, matching the ball and the notification. The minutes still count wall-clock time, like the notification does.",
            "Swept through the home screen once more — the three states, the bottom sheet, the last connected record, the top banners, the ball-failure banner, and the ball's paused state — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.58",
        date = "2026-12-10",
        zh = listOf(
            "走标点的时候，在设置里改伪装（速度、抖动、每点停留、到终点后怎么走）以前要停了重走才生效，正在跑的这一趟完全没反应；现在改了下一秒就生效，不用重走。只有转弯圆角例外——走路的路径是开始时算好的，改了要下一趟才生效。",
            "逐页扫查了一轮：设置页全部开关都对了一遍——震动、图层、模拟间隔、默认自动停止、定时开关、精确闹钟、开机自动接着喂、悬浮球、伪装、离线下载、应用锁、指纹、自动上锁、禁截屏、截屏提醒、语言，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "While a multi-mark walk was running, changing the disguise in Settings (speed, jitter, dwell per mark, what happens at the end) used to do nothing until you stopped and started again; now it takes effect on the next second, no restart needed. Only corner rounding is the exception — the path is worked out when the walk starts, so a change there applies from the next walk.",
            "Swept through every switch on the settings page once more — haptics, map layer, feed interval, default auto-stop, timer switches, exact alarms, boot resume, the floating ball, disguise, offline downloads, the app lock, fingerprint, auto-lock, screenshot blocking, the screen watch, and language — and found nothing new besides the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.57",
        date = "2026-12-10",
        zh = listOf(
            "模拟因为权限或模拟应用被改掉而停了以后，那条“模拟已停止”通知以前会被之后的一条定时通知顶掉，15 秒后连定时那条也没了，栏里什么都不剩；现在它单独占一条通知，不会被定时通知盖掉。",
            "截屏提醒以前只看媒体库里最新的一行，截屏后紧接着又存进一个文件时，那张截屏会被盖过去、一条提醒都没有；现在会往下多看几行，藏在后面的截屏也能被发现。",
            "逐页扫查了一轮：通知和后台行为都对了一遍——常驻通知、定时通知、feed-died 通知、截屏提醒、离线下载通知、开机恢复，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "After a feed stopped because the mock app or the location permission was taken away, the “Mocking stopped” notice used to be replaced by the next timer notification, and 15 seconds later even that was gone, leaving nothing in the shade; now it has its own notification slot, so timer pings can no longer cover it.",
            "The screenshot watch used to look only at the newest row in the media library, so a screenshot saved just before another file landed was never seen and never warned about; now it looks a few rows down, so a screenshot hidden behind a newer file is still found.",
            "Swept through notifications and background behaviour once more — the persistent notification, timer notifications, the feed-died notice, the screenshot watch, offline download notifications, and boot resume — and found nothing new besides the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.56",
        date = "2026-12-10",
        zh = listOf(
            "地图右上角的图层切换按钮，以前会在圈地下载和恢复失败的提示卡出现时压在卡面上；现在那两张卡出来时按钮先藏起来，卡片走了再回来。",
            "搜地名断网失败后，再改一个字接着搜，“正在搜索…”和“没连上搜索服务器”以前会同时挂在屏幕上；现在一改词，旧的失败提示立刻消失。",
            "搜索结果里万一混进一行坏数据，以前整串结果全丢、还谎报成没连上网；现在坏行跳过，好结果照常显示。",
            "逐页扫查了一轮：地图和定位输入都对了一遍——缩放级别记忆、搜索框输坐标、搜索失败提示、长按选点、图层切换，除了上面这三处，没发现新的问题。"
        ),
        en = listOf(
            "The layer switch button at the top right of the map used to sit on top of the offline region-picking card and the resume-failed card when they appeared; now it hides while either card is up and comes back once they go away.",
            "After a place search failed offline, typing another character used to leave “Searching…” and “Could not reach the search server” on screen at the same time; now the old failure line clears the moment you edit the query.",
            "If a bad row ever slipped into the search results, the whole list used to be dropped and misreported as a network failure; now the bad row is skipped and the good results still show.",
            "Swept through the map and location input once more — zoom memory, coordinate input in the search box, the search failure message, long-press to pick a point, and layer switching — and found nothing new besides the three fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.55",
        date = "2026-12-10",
        zh = listOf(
            "离线地图页修了个显示问题：下一个包下完了，行上以前还停在“下载中 97%”、下载按钮还是灰的，非要离开页面再回来才变成“已下载”；现在下完立刻就变，失败了也会立刻变成“已下多少（未下完）”，能接着续下。",
            "删掉一个地图包之后，顶上的“缓存总计”以前还是删之前的数；现在删完就对上了。",
            "缓存总计那行以前写着“上限 4 GB”，实际缓存上限早就是 16 GB 了，现在字样改对了。",
            "离线地图里点开的一行，之前转一下手机就收回去了，现在转屏后还展开着。",
            "逐页扫查了一轮：离线地图页都对了一遍——下载列表和进度、断点续下、删包、缓存统计和清除、图层切换、没网状态，除了上面这四处，没发现新的问题."
        ),
        en = listOf(
            "Fixed a stale display on the offline maps page: after a pack finished downloading, its row used to stay stuck at “Downloading 97%” with the Download button still greyed out until you left the page and came back; now it flips to “Downloaded” right away, and a failed download flips to “Downloaded so much (not finished)” so you can resume it.",
            "After deleting a map pack, the cache total at the top used to keep showing the old number; now it lines up right after the delete.",
            "The cache total used to say the limit is 4 GB, but the real cache cap has been 16 GB since v1.0.47; the wording is corrected now.",
            "An expanded row on the offline maps page used to collapse when you rotated the phone; now it stays expanded.",
            "Went through the offline maps page once more: the download list and progress, resuming, deleting packs, cache size and clearing, layer switching, and the no-network state all came out clean apart from the fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.54",
        date = "2026-12-10",
        zh = listOf(
            "定时更稳了：备份里导进来的定时，现在导入完就会排好闹钟，到点会响；App 被强行停止、或者精确闹钟授权被撤掉之后，重开 App 也会把丢了的闹钟补排上，开关亮着就一定会响。",
            "一次定时过了时间，列表上的开关现在打不开了，会告诉你这个时间已经过了，改个还没到的时间再开；不然开关亮着、闹钟却根本没排上。",
            "逐页扫查了一轮：定时页都对了一遍——一次定时、每天重复、定时开始／停止、时区和改时钟、闹钟响过之后开关的状态，除了上面这三处，没发现新的问题。"
        ),
        en = listOf(
            "Timers are more reliable: timers from an imported backup are now scheduled right after the import, so they fire on time; and after a force-stop, or after the exact-alarm permission is revoked, reopening the app re-arms any alarms that were lost — a switch that is on will actually fire.",
            "A one-off timer whose time already passed can no longer be switched on from the list; it tells you the time already passed and to pick a later time, instead of leaving the switch on with no alarm scheduled.",
            "Went through the timer page once more: one-off and daily timers, start and stop timers, timezones and clock changes, and the switch state after a timer fires all came out clean apart from the fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.53",
        date = "2026-12-10",
        zh = listOf(
            "收藏页里「载入」一条走路配置，现在走路时会先拦一下，告诉你先停掉再载入；不然路线页会显示新载入的草稿，正在走的却还是旧的那份，两边对不上。",
            "逐页扫查了一轮：收藏页和历史记录都对了一遍——改名、置顶、删除、历史 20 条上限、收藏满 50 条、从收藏开始模拟，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Loading a saved walk from the favorites page while a walk is running now asks you to stop the walk first; otherwise the route page would show the newly loaded draft while the walk in progress is still the old one.",
            "Went through the favorites page and history once more: rename, pin, delete, the 20-entry history cap, the 50-favorite limit, and starting a walk from a favorite all came out clean apart from the fix above."
        )
    ),
    ChangelogEntry(
        version = "1.0.52",
        date = "2026-12-10",
        zh = listOf(
            "路线页里清空路线，现在走路时会先停掉目前的模拟再清，不会让服务走到已经删掉的站上去；确认框里会写清要清掉几个站。",
            "路线页里每行的删除、上移、下移，走路时也会先拦一下，告诉你先停掉再改，改完的列表不会和正在走的路线对不上。"
        ),
        en = listOf(
            "Clearing the route while a route walk is running now stops the walk first, so the service never walks to a stop you just deleted; the confirm dialog says how many stops it will clear.",
            "Deleting or reordering a stop on the route page while a walk is running now asks you to stop the walk first, so the edited list can never disagree with the walk in progress."
        )
    ),
    ChangelogEntry(
        version = "1.0.51",
        date = "2026-12-10",
        zh = listOf(
            "地图上多标的点现在可以清掉了：标点模式里加了一个「清空标点」按钮，标点页里本来就有；点一下先问你一句，写清会清掉几个，删了找不回来。",
            "多了一个「清除上一个」小按钮，点一下只清掉最后标的那一个，不用弹确认框；走路时点它会先拦一下。",
            "正在走路模拟时清标点，会先停掉目前的模拟再清，不会让服务走到已经删掉的点上去。",
            "标点页里每行本来就能单独删一个，现在走路时点删除会先拦一下，告诉你先停掉再改。"
        ),
        en = listOf(
            "Marks on the map can finally be cleared: the marking mode on the map has a new \"Clear marks\" button, next to the one the marks page already had. It asks first and says how many marks it will clear — deleted marks can't be brought back.",
            "There is also a small \"Remove last mark\" button that takes off just the most recent mark, with no confirm dialog; while a walk is running it asks you to stop the walk first.",
            "Clearing marks while a marks walk is running stops the walk first, so the service never walks to a point you just deleted.",
            "Each row on the marks page could already be deleted on its own; while a walk is running it now asks you to stop the walk first instead of silently leaving the walk on the deleted point."
        )
    ),
    ChangelogEntry(
        version = "1.0.50",
        date = "2026-12-06",
        zh = listOf(
            "修了一个伪装页的小毛病：点「?」看帮助说明时转一下手机，弹窗就没了；现在转屏后弹窗还在，还是刚才那一项。",
            "修了一个更新记录的小毛病：点开一条旧版本的记录再转手机，卡片就收回去了；现在转屏后还是展开的。",
            "逐页扫查了一轮：设置页的二级页都对了一遍——伪装、备份、后台常驻、关于、检查更新，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a disguise-page bug: rotating the phone while a \"?\" help dialog was open closed it; now the dialog stays on the same topic after a rotation.",
            "Fixed a changelog bug: expanding an older version's notes and rotating the phone collapsed the card; now it stays expanded.",
            "Went through every page once more: every settings sub-page — disguise, backup, background, about, update check — came out clean apart from the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.49",
        date = "2026-12-06",
        zh = listOf(
            "修了一个应用锁的小毛病：改密码、关锁时输错旧密码，以前不记次数、可以无限试；现在和锁屏一样，错 5 次就锁 30 秒，两边共用一个计数。",
            "修了一个改密码的小毛病：新密码的盐和哈希以前分开写，万一正好死在两次写入之间，就再也没有密码能开锁了；现在一次写完，不会剩半截状态。",
            "逐页扫查了一轮：保护页与应用锁都对了一遍——密码、指纹、禁截屏、录屏提醒、输错锁定、忘记密码，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed an app-lock bug: entering the wrong old PIN while changing the password or turning the lock off used to count nothing, so it could be tried forever; now it locks for 30 seconds after 5 wrong tries, sharing one counter with the lock screen.",
            "Fixed a password-change bug: the new PIN's salt and hash used to be written separately, so a crash between the two writes left no PIN able to unlock the app; now they are written together and can never be left half-done.",
            "Went through every page once more: the protection page and the app lock — PIN, fingerprint, screenshot blocking, recording reminders, wrong-PIN lockout, forgotten PIN — came out clean apart from the two fixes above."
        )
    ),
    ChangelogEntry(
        version = "1.0.48",
        date = "2026-12-06",
        zh = listOf(
            "修了一个历史记录的小毛病：收藏的点改了名字，历史里还留着旧名字；现在改名后再用一次，历史就跟着显示新名字，地图上直接点开始也不会把好名字冲成一串坐标。",
            "修了一个收藏路线的小毛病：路线页和标点页里，同一段走路不改内容连点两次保存，会存成两条一模一样的；现在第二次保存会提示「已经收藏过了」，不再重复存。",
            "修了一个备份导入的小毛病：备份里同一个地点改了名字，选「全部覆盖」导入时新名字会被悄悄丢掉；现在覆盖就按备份里的新名字来，选保留才留旧名字。",
            "修了一个数据的小毛病：收藏、历史、路线、标点模板、定时器这几张表里，万一混进一行坏数据，以前整张表都会丢；现在只跳过坏的那一行，好的都在。",
            "逐页扫查了一轮：收藏与历史都对了一遍——收藏点／路线／标点的增删改查、置顶、改名、历史的写入与清理、备份导入的收藏部分，除了上面这四处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a history bug: after renaming a favorite, history still showed the old name; now using it once more updates history to the new name, and starting straight from the map never replaces a good name with a string of coordinates.",
            "Fixed a saved-walk bug: on the route and marks pages, saving the same walk twice without changing it created two identical entries; now the second save says it is already saved instead of duplicating it.",
            "Fixed a backup-import bug: when the same place had a new name in a backup, importing with 'overwrite all' silently dropped the new name; now overwrite takes the backup's name, and only 'keep' leaves the old one.",
            "Fixed a data bug: if one damaged row slipped into the favorites, history, routes, marks templates or timers lists, the whole list used to be lost; now only the bad row is skipped and the good ones stay.",
            "Went through every page once more: favorites and history all checked — adding, editing and deleting favorite points, routes and marks, pinning, renaming, writing and clearing history, and the favorites part of backup import — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.47",
        date = "2026-12-06",
        zh = listOf(
            "修了一个离线地图的小毛病：下载时有一部分瓦片失败了，行上却照样打绿勾「已下载」；现在只要有瓦片没下到，那行就显示「已下 X（未下完）」，再点一次下载就能断点续上，不用从头来。",
            "修了一个坏瓦片的小毛病：下载失败的那张瓦片可能在手机上留了半截文件，以前断点续下会把它当成已下载、永远不重下；现在失败的瓦片会先删掉再重下，地图上不会一直留一块坏格子。",
            "修了一个自定义区域的小毛病：下载完自定义区域、再重画一个区域后点删除，删的是新区、旧区的瓦片却留在手机上；现在删除按下载时那个区域删，删得准。",
            "修了一个大包下载的小毛病：高清＋双图层全洲下载要 7GB 多，以前缓存上限 4GB、剪裁线却默认只有 500MB，下载中途会被悄悄剪回 500MB、行上还写已下载；现在上限提到 16GB，大包能完整落盘。",
            "逐页扫查了一轮：离线地图下载与缓存都对了一遍——七洲下载的进度、断点续传、断网重试、删包后缓存清理、存储空间、瓦片损坏重下，除了上面这四处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed an offline map bug: when some tiles failed to download, the row still showed a green 'Downloaded' check; now any missing tile makes the row say 'Partly done', and one more tap resumes the download instead of starting over.",
            "Fixed a broken-tile bug: a failed tile could leave a half-written file on the phone, and resuming used to count it as done forever; now a failed tile is removed first so it downloads clean, and no broken square stays on the map.",
            "Fixed a custom region bug: after downloading a hand-drawn region and drawing a new one, deleting removed the new region's tiles and left the old ones behind; now deletion removes exactly the region that was downloaded.",
            "Fixed a big-download bug: a high-quality, both-layers, all-continents download is over 7 GB, but the cache cap was 4 GB with a 500 MB trim line, so the download was silently cut back to 500 MB mid-job while the row still said downloaded; the cap is now 16 GB so big packs land whole.",
            "Went through every page once more: offline map downloads and the tile cache all checked — progress of the seven continents, resuming, retrying after the network drops, cache cleanup after deleting a pack, storage space, and re-downloading damaged tiles — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.46",
        date = "2026-12-06",
        zh = listOf(
            "修了一个定时闹钟的小毛病：时区改了、系统时钟改了，定时还在按旧时间响；现在时区一变、时钟一改就立刻重排，响在对的本地时间。关机错过的一次定时，开关也不会再亮着假装还活着。",
            "修了一个标点走路的小毛病：平滑模式＋循环走标点，最后一站永远不停留、直接绕回；现在每圈最后一站和第一站都像其他站一样停够停留时间。",
            "逐页扫查了一轮：定时与路线走路的边界都对了一遍——闹钟在重启／时区变了／夏令时后准不准、路线走完最后一站停不停、倒退回第一站怎么收尾、速度 0 或极大会不会炸、标点停留和自动停止叠加，除了上面这两处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a timer alarm bug: change the timezone or set the clock by hand and the timer still rang on the old time; now it re-arms at once when the timezone or clock changes, and rings at the right local time. A one-off timer missed while the phone was off no longer stays switched on pretending to be alive.",
            "Fixed a marks walk bug: smooth mode with loop never sat on the last mark — it wrapped straight past; now the last mark of every lap and the first mark of the next lap both sit out their dwell like every other mark.",
            "Went through every page once more: the edges of timers and route walking all checked — whether alarms stay right after a reboot, a timezone or daylight-saving change, whether a route stops at its last stop, how walking back to the first stop ends, whether a speed of 0 or a huge value breaks anything, how mark dwell and auto-stop overlap — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.45",
        date = "2026-12-06",
        zh = listOf(
            "修了一个缩放级别重启就丢了的小毛病：捏合放到 17、杀掉重进又回到 12；现在记住你上次看到的缩放，打开就是那个大小。",
            "修了一个搜索框的小毛病：提示写着「或输纬度,经度」，输了坐标却搜不到；现在直接输坐标就跳到那个点，不用联网。",
            "改了一个搜索提示：没网的时候也说「没找到」，分不清是词不对还是网断了；现在没连上搜索服务器会单独说一声。",
            "逐页扫查了一轮：地图与定位输入都对了一遍——长按选点、搜索跳点、坐标弹窗、收藏点／路线点／标点进地图、跟随锁定、缩放与图层切换，除了上面这几处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a zoom level that reset on restart: pinch to 17, kill the app, reopen — back at 12; now it remembers the zoom you were looking at.",
            "Fixed the search box: the hint says \"or type latitude,longitude\", but typing coordinates found nothing; now typing coordinates jumps straight to that point, no network needed.",
            "Fixed a search message: with no network it also said \"nothing found\", so you couldn't tell a bad word from a dead connection; now a failed search says so on its own.",
            "Went through every page once more: map and location input all checked — long-press to pick a point, search to jump, the coordinate dialog, favorites / route stops / marks onto the map, follow lock, zoom and layer switching — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.44",
        date = "2026-12-06",
        zh = listOf(
            "修了一个通知 15 秒就没了的小毛病：模拟位置应用被改掉、定位权限被收回，模拟被停掉后那条「模拟已停止」只在通知栏留 15 秒，在别的 App 里根本看不到；现在它一直留着，点开就回主界面。",
            "修了一个截屏提醒的小毛病：同一张截屏，App 重启后 60 秒内可能再提醒一次；现在一次保存只提醒一次。",
            "改了一个通知里「你」「您」混用的小毛病：模拟被清掉后台后那条提醒，正文里「你的」和「您只需要」混在一句里，现在统一了。",
            "逐页扫查了一轮：通知与后台行为都对了一遍——常驻通知、定时通知、截屏提醒、离线下载通知、看门狗停模拟的通知，除了上面这几处，没发现新的问题."
        ),
        en = listOf(
            "Fixed a notification that vanished after 15 seconds: when the mock location app was changed or the location permission was taken away, the \"Mocking stopped\" notice disappeared from the shade before you could see it — it stays until you open it now.",
            "Fixed a screenshot reminder that could warn about the same screenshot twice if the app restarted within a minute — one save warns once now.",
            "Fixed a mixed \"you\" in the feed-died notice: the Chinese text mixed two forms of address in one sentence — now consistent.",
            "Went through every page once more: notifications and background behaviour all checked — the persistent notification, timer alerts, screenshot reminders, download notices and the watchdog stop — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.43",
        date = "2026-12-06",
        zh = listOf(
            "修了一个开关反应慢的小毛病：单点模拟开 10 秒档时，设置里把悬浮球关掉，球最长还要再飘 10 秒才消失；现在点下去球当场就没了，打开也当场就飘出来。",
            "逐页扫查了一轮：每个开关都从点下去一路跟到生效的地方，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a slow switch: with single-point mocking on the 10-second interval, turning the floating ball off in Settings left it floating for up to 10 more seconds — it hides the moment you flip the switch now, and shows just as fast when turned back on.",
            "Went through every page once more: every switch traced from the tap to where it takes effect — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.42",
        date = "2026-12-06",
        zh = listOf(
            "修了一个英文界面下还显示中文的小毛病：悬浮球没能飘出来时，设置里写的失败原因和审计页里那行「界面已合成／没合成」，以前是写死的中文，切英文也还是中文；现在跟着语言走，英文界面下也显示英文。",
            "逐页扫查了一轮：字符串表、更新日志、离线瓦片和备份的文件格式都对了一遍，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small language slip: when the floating ball failed to show, the failure reason in Settings and the \"did compose\" note on the audit page were hard-coded Chinese, so they stayed Chinese even in the English interface — they follow the language now.",
            "Went through every page once more: string tables, changelog, offline tile and backup file formats all checked — nothing else new found."
        )
    ),
    ChangelogEntry(
        version = "1.0.41",
        date = "2026-12-06",
        zh = listOf(
            "逐页扫查了一轮，没发现新的问题。"
        ),
        en = listOf(
            "Went through every page once more, no new problems found."
        )
    ),
    ChangelogEntry(
        version = "1.0.40",
        date = "2026-12-06",
        zh = listOf(
            "逐页扫查了一轮，没发现新的问题。"
        ),
        en = listOf(
            "Went through every page once more, no new problems found."
        )
    ),
    ChangelogEntry(
        version = "1.0.39",
        date = "2026-12-06",
        zh = listOf(
            "修了转屏丢东西的四个问题：设置里进了二级页再转手机，不会再被扔回设置主页；点「检查更新」后转手机，检查会自己重跑一遍、结果不会悄悄没了；离线地图删包后转手机，行会照常刷成未下载；清缓存转到一半，清理会自己跑完，不会只删一半还写着已下载。"
        ),
        en = listOf(
            "Fixed four things lost on rotation: opening a Settings sub-page and turning the screen no longer throws you back to the Settings list; tapping \"Check for updates\" and turning the screen re-runs the check instead of silently dropping it; deleting an offline pack and turning the screen still refreshes the row to not-downloaded; clearing the cache and turning the screen mid-wipe lets the wipe finish instead of leaving half the tiles behind while the rows still claim they are downloaded."
        )
    ),
    ChangelogEntry(
        version = "1.0.38",
        date = "2026-12-06",
        zh = listOf(
            "修了转屏丢配对等待的问题：审计页申请 Shizuku 配对时转一下手机，胶囊不会再变回「申请配对」，一直等着授权框的回复；配对被拒后的「再申请一次」和提示也不会再丢。"
        ),
        en = listOf(
            "Fixed the pairing wait state lost on rotation: while asking Shizuku to pair from the audit page, turning the screen no longer resets the pill back to \"Request pairing\" — it keeps waiting for the reply, and the \"try again\" hint after a denial no longer drops either."
        )
    ),
    ChangelogEntry(
        version = "1.0.37",
        date = "2026-12-06",
        zh = listOf(
            "修了转屏丢对话框的问题：以前横竖屏一切换，正在确认的弹窗（清空、开始前确认、忘记 PIN、删除离线包、更新、导入备份）会直接消失，现在转过来还在；搜索框里的词和下面的结果也不会再对不上，恢复失败的指引卡、地图跟随也不会再丢。",
            "导入备份时点了确认，数据和离线地图瓦片都会一起进来，不会再悄悄只导数据、漏掉瓦片。"
        ),
        en = listOf(
            "Fixed dialogs lost on rotation: confirmation dialogs (clear, start confirmations, forgot PIN, delete offline pack, update, import backup) used to vanish when the screen turned — now they stay. The search box and its results no longer disagree, and the resume-failed guide card and map follow no longer drop either.",
            "Confirming a backup import now brings both the data and the offline map tiles — tiles no longer silently skipped."
        )
    ),
    ChangelogEntry(
        version = "1.0.36",
        date = "2026-12-06",
        zh = listOf(
            "逐页扫查了一轮，没发现新的问题。"
        ),
        en = listOf(
            "Went through every page once more, no new problems found."
        )
    ),
    ChangelogEntry(
        version = "1.0.35",
        date = "2026-12-06",
        zh = listOf(
            "权限审计页里「GPS 申请记录」这张卡现在能写出是哪个 App 在大约什么时候申请了定位、拿到的是假定位还是真定位——要靠 Shizuku 才能读到这份记录；没 Shizuku 时还是老样子，只记本 App 自己投递了几次。时间只能看到大概，分不清是一次请求还是持续追踪，拿不准的就写「不确定」，不瞎猜。",
            "伪造开着的时候去别的地图 App 看定位，回审计页能看到那家 App 新添了一行「假定位」；伪造关掉后再看定位，就多一行「真定位」；同一家 App 一分钟内反复用定位只更新时间，不刷出好几行。"
        ),
        en = listOf(
            "The \"GPS requests\" card on the permission audit page can now say which app asked for location, about when, and whether it got mock or real location — reading that record needs Shizuku; without Shizuku it stays as before, counting only this app's own deliveries. Times are only approximate, one request cannot be told apart from continuous tracking, and anything that cannot be told apart says \"Unknown\" instead of guessing.",
            "While mocking is on, opening another map app and coming back to the audit page adds a \"Mock location\" row for that app; with mocking off, the next visit adds a \"Real location\" row instead; the same app using location again within a minute only refreshes the time instead of adding more rows."
        )
    ),
    ChangelogEntry(
        version = "1.0.34",
        date = "2026-12-06",
        zh = listOf(
            "修了一个离线地图页状态不对的小毛病：只下载了亚洲一个洲，「全部下载」那一行却显示已下载、还打了绿勾，进度条却只走到七分之一。现在只有七个洲全下完，那一行才显示已下载；只下了一部分就老实写「部分下载」，文字和进度对得上了。",
            "权限审计页（左上角盾牌）现在要靠 Shizuku 才能打开：没装、没启动、没授权时点开只会看到说明页，讲清这是什么页面、要靠什么才能激活，页上有个胶囊按钮，点一下就能申请配对；配对通过直接进完整页面。",
            "审计页「使用统计」里截屏那张卡改叫「截屏提醒」，次数写成「已提醒 N 次」——这个数本来记的就是提醒次数，App 从来不拦截截屏，口径现在写明白了。",
            "逐页扫查了一轮，除了上面这几处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small offline-maps bug: after downloading only Asia, the \"Download all\" row showed as downloaded with a green check mark, while its progress bar sat at about one seventh. The row now only shows as downloaded once all seven continents are done; a partial download honestly says \"Partially downloaded\", so the text and the progress agree.",
            "The permission audit page (the shield at the top left) now needs Shizuku to open: without Shizuku installed, running, and authorized, tapping it only shows an explanation page saying what the page is and what it needs to unlock, with a pill button that requests pairing in one tap; once pairing is approved the full page opens right away.",
            "The screenshots card under \"Usage stats\" is now called \"Screenshot reminders\" and its count reads \"Reminded N times\" — that number always counted reminders, and the app never blocks screenshots, so the wording now says so.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.33",
        date = "2026-12-06",
        zh = listOf(
            "权限审计页多了「使用统计」一节：截屏记了几次、伪造投递成功／失败各几次，一眼看得到。老实话也写在页面上了：别的 App 申请定位的记录，系统不给普通 App 看，这里只记本 App 自己投递的次数，不瞎编。",
            "计数从这一版开始，旧版本没有记录，不补数。"
        ),
        en = listOf(
            "The permission audit page gained a \"Usage stats\" section: how many screenshots were taken, and how many mock deliveries succeeded or failed, at a glance. The honest limits are written on the page too: the system does not show other apps' location requests to a normally installed app, so only this app's own deliveries are counted — nothing is made up.",
            "Counting starts with this version; older builds have no records, and nothing is backfilled."
        )
    ),
    ChangelogEntry(
        version = "1.0.32",
        date = "2026-12-06",
        zh = listOf(
            "修了一个重进 App 默认显示不对的小毛病：伪造断掉之后再进 App，主界面显示的总是收藏里第一条，而不是上一次连接的记录。现在重进默认就是上一次连接的那条，底部展开栏里还能一点重开，不用再去收藏里翻找。",
            "逐页扫查了一轮，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small re-entry bug: after a feed died, reopening the app always showed the first favorite instead of the record that was last connected. Re-entry now lands on the last connected record, and the expanded bottom sheet offers a one-tap reconnect — no more digging through favorites.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.31",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏丢选择的小毛病：路线、多标点、伪装页里选了「自定义」速度或停留、填好数字，转一下手机，选择就跳回预设档、填的数字也藏起来了。现在转屏后档位和数字都在，点开始走的还是你填的那个速度。",
            "逐页扫查了一轮，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small rotation bug: on the route, marks and disguise pages, picking a custom speed or dwell time and typing a value, then rotating the phone, dropped the selection back to a preset and hid the typed value. The choice and the number now survive the rotation, and starting still uses the custom value.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.30",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏后悬浮球跑出屏幕的小毛病：模拟跑着的时候转一下手机，停在屏幕边上的球可能整个跑到屏外、点不到也拖不回来。现在转屏后球自己回到屏内，不用重开模拟。",
            "逐页扫查了一轮，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small rotation bug: while a feed was running, turning the phone could push the floating ball off the edge of the screen, where it could not be tapped or dragged back. The ball now moves itself back on screen — no need to restart the feed.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.29",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏丢进度的小毛病：更新后第一次打开，条款弹窗里读了几秒、勾了同意、走到第二步，转一下手机就得重来。现在转屏后倒计时接着数、勾还在、第二步也不用重进。",
            "逐页扫查了一轮，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small rotation bug: after an update, the terms popup lost its progress when rotating the phone — the reading countdown restarted and the checkbox cleared. The countdown now resumes and the step stays put.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.28",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏丢输入的小毛病：坐标、起名、自定义速度这些弹窗里打了一半的字，转一下手机就没了。现在转屏后弹窗还在、打的字也还在。",
            "逐页扫查了一轮，除了上面这一处，没发现新的问题。"
        ),
        en = listOf(
            "Fixed a small rotation bug: text typed halfway into popups (coordinates, names, custom speeds) was lost when rotating the phone. The popup and the typed text now survive rotation.",
            "Swept every page once more; nothing else new turned up."
        )
    ),
    ChangelogEntry(
        version = "1.0.27",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏丢操作的小毛病：点开始后、系统定位授权框还在屏幕上时转一下手机，点了「允许」却什么都不发生、要再点一次开始。现在授权完直接开始，不用再点一次。",
        ),
        en = listOf(
            "Fixed a small rotation bug: if you turned the phone while the system location-permission dialog was up, tapping Allow did nothing and you had to tap Start again. It now starts straight away.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.26",
        date = "2026-12-05",
        zh = listOf(
            "逐页扫查了一轮：主界面、地图、离线地图、收藏、定时、路线、设置、权限审计、保护页全部过了一遍，没发现新的问题——这一版没有改任何功能，只是扫查轮的例行版本。",
        ),
        en = listOf(
            "A full sweep of every page — home, map, offline maps, favorites, timers, routes, settings, permission audit, and app protection — found no new issues. This version changes no behaviour; it is the regular sweep-round release.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.25",
        date = "2026-12-05",
        zh = listOf(
            "修了移图钉时「已连」归零的小毛病：单点模拟跑着的时候，长按移图钉、搜一个点跳过去、或者在坐标弹窗里改坐标，「已连」都从 0 重新数；现在接得上原来的开始时间。",
            "逐页扫查了一轮：主界面、地图、离线地图、收藏、定时、路线、设置、权限审计、保护页全部过了一遍，除上面这一处外没发现新的问题。",
        ),
        en = listOf(
            "Fixed a small glitch where moving the pin reset “connected since” to zero: with a single-point feed running, long-pressing to move the pin, jumping to a search result, or changing the coordinates in the dialog all restarted the timer from 00:00. It now keeps counting from the original start time.",
            "A full sweep of every page — home, map, offline maps, favorites, timers, routes, settings, permission audit, and app protection — found no other new issues.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.24",
        date = "2026-12-05",
        zh = listOf(
            "逐页扫查了一轮：主界面、地图、离线地图、收藏、定时、路线、设置、权限审计、保护页全部过了一遍，没发现新的问题——这一版没有改任何功能，只是扫查轮的例行版本。",
        ),
        en = listOf(
            "A full sweep of every page — home, map, offline maps, favorites, timers, routes, settings, permission audit, and app protection — found no new issues. This version changes no behaviour; it is the regular sweep-round release.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.23",
        date = "2026-12-05",
        zh = listOf(
            "修了悬浮球展开卡出屏的小毛病：球在屏幕左半边或贴近底边时点开，展开的那张卡会跑出屏幕外，右上角的 XX 和最右边的停止按钮被裁掉、点不到；现在卡永远完整显示在屏内，收回后球还回到原来的位置。",
            "修了单点模拟重启后「已连」归零的小毛病：单点模拟跑着的时候重启手机、或滑掉后台后点「重开上次配置」，「已连」从 0 重新数；现在接得上原来的开始时间。路线和标记走路重启后本来就接得上，没动。",
            "修了路线页和标记页一个小毛病：在页内去开发者选项改了模拟应用再回来，页内显示的还是旧状态——明明已经选了 TXSpot，页内还写着「未选择」；现在回来那一刻就对了。",
        ),
        en = listOf(
            "Fixed a small glitch where the floating ball's expanded card ran off the screen: with the ball on the left half or near the bottom, opening it pushed the card past the edge, cutting off the XX at the top right and the stop button. The card now always stays fully on screen, and collapsing it puts the ball back where it was.",
            "Fixed a small glitch where a single-point feed's “connected since” reset to zero after a reboot: with a feed running, restarting the phone — or swiping the app away and tapping “restart last setup” — counted the connection from zero. It now picks up from the original start time. Route and marks walks already survived a reboot, unchanged.",
            "Fixed a small glitch on the route and multi-mark pages: changing the mock location app in developer options and coming back left the page showing the old state — TXSpot was already picked, but the page still said “not selected”. It now updates the moment you come back.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.22",
        date = "2026-12-05",
        zh = listOf(
            "修了设置页一个小毛病：后台常驻页的省电白名单和当前状态、定时页的精确闹钟状态，从系统设置页回来后还是旧的——刚在系统里开了白名单、授了精确闹钟，回来页面仍写「未加入」／「未授予」，要离开重进才变；现在回来那一刻就对了。",
            "修了重启后路线「已连」归零的小毛病：路线走路跑着的时候重启手机，开机自动恢复继续走，但「已连」从 0 重新数；现在接得上原来的开始时间。标记走路和单点模拟重启后本来就接得上，没动。",
        ),
        en = listOf(
            "Fixed a small glitch in Settings: the battery-whitelist and running-state rows on the background page, and the exact-alarm row on the timers page, kept showing the old state after coming back from the system settings — a whitelist just granted or an exact-alarm permission just allowed still read “not granted” until the page was left and re-entered. They now update the moment you come back.",
            "Fixed a small glitch where a route walk's “connected since” reset to zero after a reboot: with a route walk running, restarting the phone resumed the walk but counted the connection from zero. It now picks up from the original start time. Marks walks and single-point feeds already survived a reboot, unchanged.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.21",
        date = "2026-12-05",
        zh = listOf(
            "修了一个转屏就丢页面的毛病：以前手机一转，正在看的页面直接回到首页——设置里改到一半、路线排到一半、收藏翻到一半，全得重来；现在转完手机还在原来那页，正在画的路线、标记、离线区域和编辑到一半的定时也都还在。",
            "路线页和标记页没在走路时不再每秒刷新整个页面，闲置时更省电；开始走路后进度照常每秒动，停掉后卡片一秒内消失。",
            "悬浮球展开的那张卡改成横版了：三个按钮现在是一排只有图标的圆按钮，不再是大大的文字按钮；右上角多了个 XX，点 XX 或者点卡片空白处都能收回成小球；展开／收回的动画也变快了。",
            "修了滑掉后台再回来、模拟变成另一个配置的毛病：以前开着路线走路，划掉 App 再回来，首页却显示成收藏里的一个定点、路线走到哪了也不知道；现在回来先显示正在跑的那个配置——路线名字、走到第几站、方向和速度都在，针也落在路线当前走到的位置。划掉后台之后假定位照常继续发，这点没变。",
        ),
        en = listOf(
            "Fixed a rotation bug: turning the phone used to drop you back to the home screen — halfway through settings, arranging a route, or browsing favorites, everything had to be redone. The app now stays on the same page after a rotation, and a route, marks, offline region, or timer you were in the middle of editing is still there.",
            "The route and marks pages no longer refresh the whole screen every second while idle, so they use less power when nothing is walking; once a walk starts the progress still moves every second, and the card disappears within a second of stopping.",
            "The floating ball's expanded card is now a wide card: the three buttons are a row of icon-only round buttons instead of big text buttons, an XX at the top right — or a tap on the card itself — collapses it back to the ball, and the expand/collapse animation is faster.",
            "Fixed a re-entry bug: with a route walk running, swiping the app away and coming back used to show a favorite's fixed point instead of the walk, with no sign of where the route was. Coming back now shows the feed that is actually running — route name, station, direction, and speed — with the pin on the route's current position. Swiping the app away still keeps the feed broadcasting, as before.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.20",
        date = "2026-12-05",
        zh = listOf(
            "修了悬浮球从来没出现过的大毛病：球的界面在恢复顺序上少了一步，第一次打开就直接报错、每 10 秒重试也一样失败——现在顺序补上了，正在模拟时球会飘出来，点球能暂停、展开菜单、结束模拟。",
            "修了停止定时全顶着一串坐标当名字的小毛病：以前选「停止模拟」时没地方起名，列表里每个停止定时都显示一串它根本不会去的坐标；现在停止定时默认就叫「停止模拟」，也可以自己起名字；以前已经写坏的、标题是坐标的停止定时不用重新保存，标题自己就正过来了。",
        ),
        en = listOf(
            "Fixed the big one — the floating ball never appeared at all: a step was missing in the ball's restore order, so the very first open failed and every 10-second retry failed the same way. With the order fixed, the ball now floats up while mocking, and tapping it pauses, opens the menu, or ends the feed.",
            "Fixed a small naming glitch: stop timers used to show a string of coordinates as their title, even though a stop timer never goes anywhere — there was nowhere to name one. A stop timer is now called “Stop mocking” by default and can be given a name; old stop timers titled with coordinates straighten themselves out without being re-saved.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.19",
        date = "2026-12-05",
        zh = listOf(
            "修了标记页一个小显示毛病：只放一个点就开始走路时，走路卡片上的进度条从第一秒就是满的，看着像已经走完了——其实一个点不是走路，它会一直喂下去、永远走不完；现在一个点走路时不画进度条了，只留「第几个点」那行字和停止按钮。放两个点以上走路时进度条照常显示。",
        ),
        en = listOf(
            "Fixed a small display glitch on the multi-mark page: starting a walk with just one mark showed a full progress bar from the first second, as if the walk were already done — but one mark is not a walk, it keeps feeding forever and never finishes. With a single mark the card now shows only the “mark N of M” line and the stop button, no bar. Walks with two or more marks still show the bar as before.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.18",
        date = "2026-12-05",
        zh = listOf(
            "修了四处「报错红字改对了也不消失」的小毛病：输坐标时纬度／经度写错、自动停止里自定义分钟写错、收藏起名时名字为空或太长、一次性定时选了已经过去的时间——点确认后红字都出来了，但改对输入后红字还留在屏幕上，要再点一次确认才消失；现在改对的那一刻红字就自己消失了。",
        ),
        en = listOf(
            "Fixed four spots where an error message stayed on screen after the input was corrected: a wrong latitude/longitude in the coordinates dialog, a bad custom minutes value for auto-stop, an empty or too-long name when naming a favorite, and a one-off timer set to a time that already passed. The warning used to linger until the next confirm tap even after the input was fixed; it now clears the moment the input is corrected.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.17",
        date = "2026-12-05",
        zh = listOf(
            "修了一个路线页的小毛病：走路线选了「到终点来回走」，走到回来的那一段时，路线页上写的「第几站」是错的——它报的是已经走过的站，和地图上显示的站号对不上；现在回程时站号和地图上一致了。",
        ),
        en = listOf(
            "Fixed a small route-page glitch: on a ping-pong walk, once the walker turned around and headed back, the route page's “stop N of M” was wrong — it named a stop already passed, disagreeing with the station the map itself showed. The return leg now reports the same station as the map.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.16",
        date = "2026-12-05",
        zh = listOf(
            "修了一个越用越卡的毛病：离线地图的缓存大小统计和「清除缓存」，以前都在主界面上慢慢扫整棵瓦片缓存，下得越多进页越卡、清缓存时界面能卡住几秒；现在大小在后台算、清除也在后台删，页面不卡了。",
        ),
        en = listOf(
            "Fixed a slowdown that grew with use: the offline-map cache size and the “Clear cache” button used to scan and delete the whole tile tree on the main thread, so the pages got slower the more maps you had downloaded, and clearing the cache could freeze the screen for seconds. Sizes are now computed in the background and clearing runs there too, so the pages stay smooth.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.15",
        date = "2026-12-05",
        zh = listOf(
            "修了一个离线地图下载可能闪退的毛病：下载等级选好、点确认那一刻正好断网，App 以前会直接闪退，现在会老老实实停下来、说一句没网。",
            "六处「去开启」按钮以前接不住时悄悄没反应（定时里的精确闹钟、后台常驻里的电池白名单和悬浮窗权限、地图底部的球提示、首次启动的电池引导、保护页里的系统设置），现在打不开都会说一声「打不开系统设置页」，不会再像按钮坏了一样。",
            "备份导入改稳了：带地图的备份以前在主界面慢慢拷文件，界面会卡住，拷一半失败还会闪退、连已经下好的离线地图一起丢了；现在瓦片在后台慢慢搬，搬坏了只说一声、原来的地图还在。备份文件本身也收紧了两处：zip 里藏着的越界文件写不出去，备份里离谱的缩放值会被拦下来。",
        ),
        en = listOf(
            "Fixed a crash in offline map downloads: if the network dropped in the exact moment between picking a quality and tapping confirm, the app used to crash outright. It now stops cleanly and says there is no network.",
            "Six “open settings” buttons used to do nothing at all when the system page would not open (exact alarms in Timers, battery whitelist and overlay permission in Background, the ball banner on the map, the first-run battery guide, and the system settings buttons in App protection). They now say “Could not open system settings” instead of looking broken.",
            "Backup import is steadier: a backup carrying map tiles used to copy files on the main thread, freezing the screen, and a failure halfway could crash the app and take the already-downloaded maps with it. Tiles now move in the background, and a failed move only says so — your downloaded maps stay put. The backup file itself is tightened too: out-of-bounds entries inside the zip cannot escape, and wild zoom values are rejected.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.14",
        date = "2026-12-05",
        zh = listOf(
            "悬浮窗状态球换了一套更稳的做法：以前球是自己搭的一套显示办法，现在改成系统官方推荐的那套，球应该能正常飘出来了；还加了一个小探针，能分清是「界面没画出来」还是「窗口被系统拦了」，再有问题直接去审计页看一眼就知道卡在哪一步。",
            "魅族手机上，「去开后台弹出界面」的按钮不再只在出过错时才出现：只要球开关开着、悬浮窗权限已给，设置里一直能看到它和开的步骤，球一直不出来时直接点它去开就行。",
        ),
        en = listOf(
            "Floating status ball, rebuilt on the standard approach: the ball used to run on a hand-rolled display setup — it now uses the system-recommended one, so it should appear as it should. A small probe was added too, telling “the interface never drew” apart from “the window was blocked by the system” — if it still fails, the audit page says which step it got stuck on.",
            "On Meizu phones, the “Allow background pop-ups” button no longer only appears after a failure: as long as the ball switch is on and the overlay permission is granted, it stays visible in Settings with the steps, so if the ball never shows up you can open it right from there.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.13",
        date = "2026-12-05",
        zh = listOf(
            "修了三处点一下就闪退的毛病：设置里定时页的「去开启精确闹钟」按钮，和主界面上两个「去开发者设置」按钮，以前都是直接跳系统页、没有任何兜底，个别手机上接不住就闪退，现在都加了保护，接不住会说一声、不会闪退；路线里全是同一个点时，行走进度条不会再算出一个无效值；「本应用保护」页里「应用锁」「App 内禁止截屏」「屏幕录制提醒」三组标题不再重复写两遍。",
            "悬浮窗状态球再补一块：球没能飘出来时，地图底部现在会直接出现一条提示，写着没出来的原因，点一下就能去开要开的开关（魅族手机去开「后台弹出界面」，悬浮窗权限没开就去开悬浮窗权限），不用再跑到设置里翻；悬浮窗权限没开时，以前连原因都不记，现在也会记下来。",
            "另外再核了一遍：上版修好的「本应用保护」里媒体权限按钮闪退，这版在代码和安装包里都确认修好了，点一下会正常跳到系统设置里去开。",
        ),
        en = listOf(
            "Fixed three taps that could crash the app: the “Allow exact alarms” button in Settings, and the two “Open developer settings” buttons on the map, used to jump straight to a system page with no safety net — on phones that cannot handle the jump, that was a crash. They are guarded now and say so instead of crashing. A route made of the same point twice no longer produces a broken progress bar, and the three sections on the app-protection page no longer print their titles twice.",
            "Floating status ball, one more piece: when the ball cannot appear, a banner now shows at the bottom of the map with the reason and a button to open the switch that fixes it (“Background pop-ups” on Meizu phones, or the overlay permission when that is what is missing), instead of hiding the reason in Settings. A missing overlay permission is recorded as a reason now, too — it used to fail silently.",
            "Also re-verified: the media-permission button crash fixed last version was confirmed fixed in both the code and the shipped package — it now opens the system settings page as it should.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.12",
        date = "2026-12-04",
        zh = listOf(
            "悬浮窗状态球再攻坚：球被拦下时，设置里球开关下面现在有清楚的步骤和一个「去开后台弹出界面」按钮，点一下尽量直接跳到魅族的权限页，跳不过去就按步骤自己走：系统设置 → 应用管理 → TXSpot → 权限管理 → 后台弹出界面 → 允许，开完回来重新开始模拟，球就会自己飘出来。",
            "修了几个小毛病：离线地图选清晰度的时候，点低、中、高现在能看到圆钮跟着变，选了哪档一目了然；删完一个离线地图包，行里 1 秒内就变成「未下载」，不用离开页面再回来才变；收藏页正在模拟时切「座标」「路线」两栏，不会再弹「可能断一下 GPS」了——切栏本来就不会断 GPS，只有真正开始走路线时才会弹。",
        ),
        en = listOf(
            "Floating status ball, another round: when the ball is refused, Settings now shows clear steps and an “Allow background pop-ups” button under the ball switch — it tries to jump straight to the Meizu permission page, and if it lands elsewhere the steps tell you the way: system Settings → App management → TXSpot → Permission management → Background pop-ups → Allow. Come back, start mocking again, and the ball appears on its own.",
            "A few small fixes: picking the offline download quality now shows a radio button on the level you tapped, so you can see what you picked; deleting an offline map pack updates the row to “not downloaded” within a second, no need to leave the page; and switching between the Coordinates and Routes tabs in Favorites no longer asks whether GPS may pause — switching tabs never interrupted GPS, only actually starting a walk does.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.11",
        date = "2026-12-04",
        zh = listOf(
            "离线地图框选修好了：以前自己圈一块地方，大小总显示 0 MB、也下不下来，现在圈多大算多大、下载也按这个范围下；下载前可以自己选清晰度了，低、中、高三档，选哪档下哪档；下载卡在 98% 不动修好了，单张地图卡住最多等 30 秒就跳过，连续失败太多会直接停下来明说，点取消也马上停；主界面左上角多了个盾牌按钮，点开是权限审计页，能看到每个权限申请了几次、通过几次、被拒绝几次，哪些操作被权限拦下来过，以及哪些权限是绕不过去的；「本应用保护」里媒体权限和通知权限的开启按钮，以前点一下会闪退，现在会正常跳到系统设置里去开。",
        ),
        en = listOf(
            "Custom offline regions work now: drawing your own area used to estimate 0 MB and download nothing — it now measures the real size and downloads that area; you can pick the download quality before it starts (low, medium or high) and it downloads exactly that; a download stuck at 98% is fixed — a single stalled tile is skipped after 30 seconds, too many failures in a row stop the package with a clear message, and Cancel stops at once; a new shield button at the top left opens a permission audit page showing how often each permission was requested, granted and denied, what got blocked and when, and which permissions cannot be worked around; and the media and notification buttons on the app-protection page used to crash — they now open the system settings page as they should.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.10",
        date = "2026-12-04",
        zh = listOf(
            "修了几个小毛病：下一个地图包时点另一个已下包的删除，以前确认框关了、包还在，也没任何提示，现在删不掉会明说、按钮也会灰掉；删除进行中再点下载也不会把下载顶出前台了；离线页下载时每秒扫一遍整个地图缓存、界面一卡一卡的，现在缓存大小改成 10 秒刷一次；半夜定时响、屏幕灭着开始模拟时，悬浮窗状态球被拦住了也不会再悄悄没了——开屏后会重新检查，没出来就记下原因、10 秒后再试。",
        ),
        en = listOf(
            "A few small fixes: deleting a downloaded map pack while another one was downloading used to close the confirm dialog and do nothing at all — it now says so and the button is greyed out; starting a download mid-delete no longer knocks the download out of the foreground; the offline page used to walk the whole tile cache on the main thread every second while downloading, which made it stutter — the cache size now refreshes every 10 seconds; and when a timer fires at night with the screen off, a refused floating ball no longer vanishes silently — it is re-checked once the screen is on, the reason is recorded, and it retries after 10 seconds.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.9",
        date = "2026-12-04",
        zh = listOf(
            "离线地图下载修好了：以前点哪个包都报「没网」，其实是 App 查联网状态少了一个权限声明，明明有网也判成没网；现在有网就能下，没网才报没网；一张瓦片都下不来时，报错也说清是连不上地图服务器，而不是笼统地说没网。",
            "离线下载可以选图层了：选清晰度的时候多两个勾——标准地图（默认勾上）、卫星图（默认不勾），下哪个由你定，至少勾一个才能确认；勾上卫星图大小会跟着翻倍。",
            "收藏可以置顶了：收藏里的座标和路线，长按或点图钉按钮就能置顶，置顶的排在最前面、带图钉标记；再点一次取消置顶，回到原来的位置；置顶了好几个按置顶的先后排。",
            "修了几个小毛病：掉线通知里点「重启上一个配置」现在真的会重启了；「全部下载」的进度条以前按中档算，选低档永远到不了头、选高档没下完就到 100%，现在按每个洲实际下的档位算；禁截屏开关一点就生效，不用等下次进 App；下载服务里出一次错不会再把后面的下载全卡死；下载进行中「清除缓存」点不了了，不会把正在下的瓦片删掉；悬浮窗状态球转圈时被异常打断，不会再转满一圈又把模拟停掉。",
            "悬浮窗状态球再修一轮：给了权限、开了开关、开始模拟，球还是不出来的问题——有些魅族手机会把窗口悄悄拦下来、连错都不报，App 还以为球已经飘出来了；现在 1.5 秒后球还没显示出来就当打开失败记下来、10 秒后再试，设置里也会写清原因，魅族手机不管是什么错都会提示去开「后台弹出界面」，进设置页也能马上看到最新的原因，不用退出重进。",
        ),
        en = listOf(
            "Offline map downloads fixed: every pack used to report “no network” even on a phone that was plainly online — the app checked the network state without the permission that check needs, so it always came back offline. Downloads now start when there is a network, and only report no network when there really is none; when not a single tile comes down, the error says the map server could not be reached instead of blaming the network.",
            "Offline downloads can pick layers now: the detail dialog has two checkboxes — Standard map (on by default) and Satellite (off by default). Download whichever you want; at least one must stay checked, and the estimated size follows the choice.",
            "Favorites can be pinned now: long-press a saved point or route, or tap the pin button, and it moves to the top with a pin mark. Tap again to unpin and it goes back where it was; several pinned items sort by when they were pinned.",
            "A few small fixes: tapping “Restart the last config” in the feed-died notification actually restarts it now; the “Download all” progress bar used to be computed at medium detail, so a low-detail download never reached 100% and a high-detail one hit 100% early — it now uses each continent’s real detail level; the block-screenshots switch takes effect the moment it is flipped; one error in the download service no longer jams every later download; “Clear cache” is disabled while a download is running, so it cannot delete the tiles being downloaded; and a ball interrupted mid-ring no longer stops the feed when the ring finishes.",
            "Floating status ball, another round: the ball still would not appear with the permission granted, the switch on and a feed running — some Meizu phones silently swallow the window without any error, so the app thought the ball was already up. If the ball still has no size 1.5 seconds after opening, it now counts as a failed open, gets recorded and retried after 10 seconds; Settings shows the reason, and on Meizu phones any failure points at the “Background pop-ups” permission. Returning to Settings now refreshes the reason right away.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.8",
        date = "2026-12-04",
        zh = listOf(
            "设置页重新分了类：原来 14 行平铺的清单，现在按地图、模拟、后台、通用、数据与关于、安全分成 6 组，每项只在一个地方——模拟间隔和默认自动停止收进了同一个「模拟设置」页，地图缓存搬进了离线地图页，版本、检查更新和更新日志都收进了关于页，震动开关和震动测试并成了一行。",
            "新增离线地图下载：设置 → 地图 → 离线地图，七大洲可以一个一个下，也能一次性全部下载，还能在地图上点几下圈一块地方下载；每行都标着大概大小，点「下载」之后再选高、中、低三档清晰度；下载在后台接着跑，通知栏能看到进度、能取消，下次接着上次断的地方继续下，不用重下。",
            "新增「本应用保护」：设置 → 安全里可以给 TXSpot 加应用锁（数字密码＋指纹），切到后台多久自动上锁可以调，App 内禁止截屏可以选；「屏幕录制提醒」默认开着——有人截屏或者录屏保存下来了，哪怕你当时在别的 App 里、TXSpot 还在后台跑着，也会弹一条通知提醒你。录屏只能在文件保存下来后才发现，录的过程中发现不了，这里是按实话写的。",
            "主界面下方的展开胶囊收起、展开更顺了：以前有时候一卡一卡的，现在展开收起都是一气呵成，走着路线时展开也不卡。",
            "悬浮窗状态球修好了：以前给了悬浮窗权限、开始了模拟，球还是不出来——球打开失败后开关被悄悄关掉了，原因也没地方看。现在失败了开关不再自己关，设置里会写清上次没打开的原因（魅族手机还可能是「后台弹出界面」没开），修好后球自己就飘出来了。",
        ),
        en = listOf(
            "Settings is reorganised: the old flat list of 14 rows is now 6 groups — Map, Mocking, Background, General, Data & About, Security — with every item in exactly one place. The mock interval and the default auto-stop now live together on one \"Mock settings\" page, the tile cache moved into the offline maps page, version, update check and changelog moved into About, and the vibration switch and vibration test share one row.",
            "New: offline map downloads. Settings → Map → Offline maps: download by continent, all at once, or draw a custom region on the map. Every row shows its rough size; tapping Download asks for a detail level — high, medium or low — before it starts. Downloads keep going in the background with progress and a cancel button in the notification, and resume from where they stopped instead of starting over.",
            "New: \"App protection\" under Settings → Security. Lock TXSpot with a PIN and fingerprint, pick how long in the background before it locks itself, and optionally block screenshots inside the app. \"Screen recording reminder\" is on by default: if a screenshot is taken or a recording is saved while TXSpot is running in the background — even when you are in another app — you get a warning notification. A recording can only be spotted once its file is saved, not while it is running, and the app says so honestly.",
            "The home screen's bottom sheet opens and closes smoothly now: it used to stutter now and then; expanding and collapsing are one clean motion, even while a route is walking.",
            "Floating status ball fixed: it used to stay hidden even with the overlay permission granted and a feed running — a failed open silently switched the ball off, and the reason was nowhere to see. A failure no longer switches it off; Settings now says why the last open failed (on Meizu phones the “Background pop-ups” permission may also be missing), and the ball appears on its own once the refusal is lifted.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.7.1",
        date = "2026-12-04",
        zh = listOf(
            "修好了悬浮窗状态球一开就闪退：以前给完悬浮窗权限、球一飘出来就闪退，再进 App 也进不去了；现在球稳稳飘着，万一哪天球再出问题，设置里会写清原因、球自己再试，不连累主界面。",
            "检查更新不再吃 GitHub 的限额：以前每次查都走限额 60 次／小时的接口，共享出口 IP 被别人占满了就查不了；现在先走不吃限额的网页跳转拿版本号，有新版才拉一次更新内容，限额了也会明说。",
        ),
        en = listOf(
            "Fixed the floating status ball crashing the app: granting the overlay permission used to crash the app the moment the ball appeared, and it could not be opened again afterwards. The ball now shows properly, and if it ever fails again Settings says why instead of silently switching it off.",
            "Update check no longer eats GitHub's rate limit: every check used to hit the API capped at 60 requests an hour, which a shared outgoing IP could use up. The version now comes from a quota-free web redirect, and the changelog is fetched only when an update really exists; a rate limit is now reported plainly.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.7",
        date = "2026-12-04",
        zh = listOf(
            "导入备份时取消导入，地图缓存不再被偷偷换掉：以前冲突弹窗出来后点取消，数据没导进来，缓存却已经被换成了备份里的；现在只有点了确认导入，缓存才会跟着回来。",
            "定时到点开始模拟后，主页会马上显示「模拟中」：以前定时响了、服务已经在喂，主页还写着「还没开始」，直到切出去再回来才刷新，现在两秒内就跟上。",
            "底部「开始走多标点」和横幅里的按钮一样了：正在走路线时点它，也会先弹框问你一句，不会悄悄把正在走的路线顶掉。",
            "检查更新修好了：以前好时坏，失败只弹一句笼统的话；现在每次点都重新联网查、不拿旧结果顶数，失败时也说清真原因——没网、超时、还是 GitHub 那边限额了。",
            "新增悬浮窗状态球：开始模拟后，桌面上飘一个深色小球。单点模拟时上面显示已连时长，中间点一下暂停／继续，长按转一圈白色光环就结束模拟；走路线／多标点时显示第几站、共几站和速度，底下有个箭头表示前进还是倒退，点球边缘的小箭头展开菜单，也能暂停、打开 App 或结束模拟。拖一下能换位置。悬浮窗权限在设置 → 后台常驻里开，没开就不飘、也不报错。",
        ),
        en = listOf(
            "Cancelling a backup import no longer swaps the map cache: the cache used to be replaced before the conflict dialog was answered, so cancelling still left the backup's tiles in place. Tiles now only move in once the import is confirmed.",
            "When a timer starts mocking, the home screen now shows \"Mocking\" right away: it used to keep saying \"Not started\" until you left the page and came back, even though the feed was already running.",
            "The bottom sheet's \"Start marks walk\" button now asks first, like the banner button: starting it while a route is walking no longer silently replaces the walk.",
            "Update check fixed: it used to work one time and fail the next with one blanket message. Every tap now checks online again with no cached answer, and a failure says the real reason — no network, a timeout, or GitHub rate-limiting the check.",
            "New: floating status ball. While mocking, a dark ball floats on the desktop. Single-point mocking shows the connected time, a pause / resume toggle in the middle, and a long-press turns a white ring once round it to end mocking. Route / marks walks show which stop of how many and the live speed, with an arrow for forward or backward, and a small arrow on the ball's edge opens a menu to pause, open the app or end mocking. Drag it to move it. The overlay permission lives in Settings → Background; without it the ball simply stays hidden.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.6",
        date = "2026-12-04",
        zh = listOf(
            "后台掉了之后点「重启上一个配置」连不上时，不再只弹一句「重新连接失败」：现在会直接弹出引导卡，说清是哪道门关了——模拟应用被取消选择，还是定位权限被收回——点一下就能跳去修好，修好点「重新连接」就能连回来。",
        ),
        en = listOf(
            "When tapping \"Restart last setup\" after the feed died fails, it no longer just says it failed: a guide card now says which gate closed — the mock location app was unselected, or the location permission was taken back — with a button to fix it, and \"Reconnect\" brings the feed back.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.5",
        date = "2026-12-04",
        zh = listOf(
            "导出备份现在会把草稿路线的速度和到终点方式一起带上：以前导出去再导回来，草稿路线变回了默认的走路速度、到终点就停，现在骑行速度、倒退走这些都原样回来。",
            "后台掉了的通知更准了：以前只要有记录在就可能弹，现在只有服务真的在跑过、又被系统清掉时才弹；手动停掉、走完路线都不会误弹。",
        ),
        en = listOf(
            "Backups now carry the draft route's speed and end mode: exporting and importing used to reset a draft route to walking speed and stop-at-end; now a cycling speed or ping-pong return comes back as it was.",
            "The feed-died notification is more accurate: it now only fires when a feed was really running and got cleared by the system — a manual stop or a finished walk no longer triggers it.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.4",
        date = "2026-12-04",
        zh = listOf(
            "正在走路线或多标点时，所有添加入口都会锁住：加站、加标点、移图钉、搜索跳点、输坐标、从收藏跳过去都点不进去，点一下会告诉你要先停止；收藏一个地方再也不会把正在走的路线掐断。",
            "常用地点整个去掉了，收藏和历史已经够用了；底部那个「加为常用」按钮改成了收藏——没走路时存当前点，走路时存整条线路。",
            "路线最多能加 100 站了，以前是 10 站。",
            "震动修好了：以前因为缺一个系统权限，手机一次都没震过。现在点按有轻震、开始和停止有重震，设置里还能点「测试震动」当场试。",
            "后台被系统清掉后会发通知告诉你，写着掉了几分钟，点一下就能按掉线前的配置重新连上。",
            "收藏分成了「座标」和「路线」两栏：座标栏存单个点，路线栏存整条线路（含伪装设置）；走路时切栏会先提醒你可能断一下 GPS。",
            "路线保存和模板合并了：都存在收藏的路线栏里，路线页和多标点页不再各存一份。",
            "地图右边的图钉按钮改成了跟随锁定：点一下锁定，屏幕中心跟着标点走；再点一下解锁；没开始模拟时它是灰的。",
            "设置里可以导出全部数据，也能再导回来；地图缓存可以勾选一起导出，导出前会先算好大概多大。",
            "设置里每个二级页都有了展开动画：点哪行，哪行胶囊就展开成整页，返回时再缩回去。",
            "设置顶上有了版本区：当前版本、检查更新、查看历史版本；每次更新后第一次打开 App，会先请你读 5 秒条款、勾选同意，再看本次更新了什么。",
        ),
        en = listOf(
            "While a route or marks walk is running, every add entry is locked: adding stops or marks, moving the pin, jumping from search, coordinates, or favorites all refuse with a hint to stop first. Saving a place no longer kills the walk.",
            "Frequent places are gone — favorites and history are enough. The bottom \"add as frequent\" button is now a save button: it saves the current point when idle, and the whole walk while walking.",
            "Routes can now hold 100 stops, up from 10.",
            "Haptics fixed: the app was missing a system permission, so the phone never vibrated at all. Taps now buzz lightly, start and stop buzz harder, and Settings has a \"Test vibration\" row.",
            "If the system clears the app from the background, you get a notification saying how many minutes ago it dropped, and one tap reconnects the same setup.",
            "Favorites now has two tabs: \"Coordinates\" for single points and \"Routes\" for whole walks with their disguise settings. Switching tabs while walking warns you first.",
            "Saved routes and templates merged into the favorites route tab — no more two separate lists.",
            "The pin button on the right of the map is now a follow lock: tap to lock the screen center onto the pin, tap again to unlock; it is greyed out until a feed is running.",
            "Settings can export all data and import it back; the map cache is an optional checkbox, and the size is shown before exporting.",
            "Every settings sub-page now opens with an expand animation: the tapped capsule grows into the full page and shrinks back on return.",
            "A version section sits at the top of Settings: current version, check for updates, and version history. After each update, the first launch asks you to read the terms for 5 seconds and agree, then shows what is new.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.3",
        date = "2026-12-04",
        zh = listOf(
            "每天定时第二天也会响了：以前设了每天 08:30 开始模拟，第一天正常，第二天就没动静了，现在每天到点都会执行。",
            "只标一个点开始走，不会自己停了：以前多标点只标一个点，喂十来秒就弹出「走完了」自己停了，现在一个点也会一直喂着，直到你点停止。",
            "设置伪装页的速度和停留，和多标点页改的值对上了，不会再各显示各的。",
        ),
        en = listOf(
            "Daily timers now fire every day: a timer set for 08:30 daily used to run once and then go silent.",
            "A marks walk with a single mark no longer stops by itself after a few seconds — it keeps feeding that point until you stop it.",
            "The disguise page in Settings now shows the same speed and dwell values as the marks page.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.2",
        date = "2026-12-04",
        zh = listOf(
            "倒退走的时候，白色圆圈跟着人走，不再停在原地。",
            "停留结束后不会往前跳一格了。",
            "走路时移图钉会被拦住，并告诉你图钉跟着走。",
            "拐角弧线开着时，每过一个拐角不再多跳一段路。",
        ),
        en = listOf(
            "Walking backwards, the white circle now follows the walker instead of staying put.",
            "No more jumping forward a step when a dwell ends.",
            "Moving the pin while walking is blocked with a hint that the pin follows the walk.",
            "With corner arcs on, the walker no longer jumps ahead a little at every corner.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.1",
        date = "2026-12-04",
        zh = listOf(
            "顶栏和底部栏改成了实体卡片，按钮文字不再被省略。",
            "加了全局动画和震动；常用地点改成了抽屉。",
            "伪装设置里每个选项都有问号说明；速度改成米／秒。",
            "可以倒退走；长按地图加标点时有绿灯提示；拐角可以走弧线。",
            "修了多标点开始入口漏接的问题。",
        ),
        en = listOf(
            "Top bar and bottom sheet are now solid cards, and button labels are no longer cut off.",
            "Global animations and haptics added; frequent places moved into a drawer.",
            "Every disguise option has a help popup; speed is now in meters per second.",
            "Walks can go backwards; long-pressing the map to add a mark shows a green light; corners can be rounded with arcs.",
            "Fixed the marks walk start entry that sometimes did nothing.",
        ),
    ),
    ChangelogEntry(
        version = "1.0.0",
        date = "2026-12-04",
        zh = listOf(
            "第一个正式版：单点模拟、路线、多标点、定时、后台常驻、收藏和历史、双语界面都齐了。",
        ),
        en = listOf(
            "First stable release: single-point mocking, routes, marks, timers, background keep-alive, favorites and history, and two languages.",
        ),
    ),
    ChangelogEntry(
        version = "0.7.0",
        date = "2026-12-04",
        zh = listOf(
            "优化了一轮：修了 12 个小问题，界面和文案都顺了一遍。",
        ),
        en = listOf(
            "A polish pass: 12 small issues fixed, interface and wording tidied up.",
        ),
    ),
    ChangelogEntry(
        version = "0.6.0",
        date = "2026-12-04",
        zh = listOf(
            "多标点来了：最多标 100 个点，可以按顺序喂，也可以跳着喂，还能存成模板下次接着用。",
            "伪装设置：走路还是跳着走、抖动大小、每个点停多久、速度多快，都能调。",
        ),
        en = listOf(
            "Marks walks arrived: up to 100 marks, fed in order or by jumping, and saveable as templates.",
            "Disguise settings: smooth or jump, jitter size, dwell per mark, and speed.",
        ),
    ),
    ChangelogEntry(
        version = "0.5.0",
        date = "2026-12-04",
        zh = listOf(
            "后台常驻：App 退到后台、手机重启后，模拟会接着喂，不用重新开。",
        ),
        en = listOf(
            "Background keep-alive: the feed continues when the app is in the background and after a reboot.",
        ),
    ),
    ChangelogEntry(
        version = "0.4.0",
        date = "2026-12-04",
        zh = listOf(
            "路线模拟：最多 10 站，可以调速度，到终点可以停下、循环或者来回走。",
        ),
        en = listOf(
            "Route walks: up to 10 stops, adjustable speed, and stop, loop, or ping-pong at the end.",
        ),
    ),
    ChangelogEntry(
        version = "0.3.0",
        date = "2026-12-04",
        zh = listOf(
            "定时开关：到点自动开始模拟，到点自动停；喂满了也可以自动停。",
        ),
        en = listOf(
            "Timers: start or stop mocking at a set time, and stop automatically when the walk is done.",
        ),
    ),
    ChangelogEntry(
        version = "0.2.0",
        date = "2026-12-04",
        zh = listOf(
            "修了在新系统上一点开始就闪退的问题。",
            "设置分成了九个二级页；收藏、历史和十个城市快捷入口都齐了。",
        ),
        en = listOf(
            "Fixed a crash on start on newer Android versions.",
            "Settings split into nine sub-pages; favorites, history, and ten city shortcuts added.",
        ),
    ),
    ChangelogEntry(
        version = "0.1.0",
        date = "2026-12-04",
        zh = listOf(
            "第一个版本：地图、搜索、单点模拟、中英双语。",
        ),
        en = listOf(
            "First version: map, search, single-point mocking, and two languages.",
        ),
    ),
)
