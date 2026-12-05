package xyz.nextalone.nagram.helper

import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import tw.nekomimi.nekogram.NekoConfig
import xyz.nextalone.nagram.MainTabsStyle
import xyz.nextalone.nagram.NaConfig

enum class HomeBottomBarItemId(val key: String) {
    NEWS("news"),
    CHATS("chats"),
    CONTACTS("contacts"),
    SETTINGS("settings"),
    CALLS("calls"),
    PROFILE("profile");

    companion object {
        @JvmStatic
        fun fromKey(key: String?): HomeBottomBarItemId? =
            entries.firstOrNull { it.key == key }
    }
}

enum class HomeBottomBarAlignment(val key: String) {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right");

    companion object {
        @JvmStatic
        fun fromKey(key: String?): HomeBottomBarAlignment =
            entries.firstOrNull { it.key == key } ?: CENTER
    }
}

enum class HomeTopDownloadMode(val key: String) {
    AUTO("auto"),
    ALWAYS("always"),
    HIDDEN("hidden");

    companion object {
        @JvmStatic
        fun fromKey(key: String?): HomeTopDownloadMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

object HomeLayoutConfig {
    private const val CURRENT_VERSION = 1
    const val MINIMUM_VISIBLE_BOTTOM_ITEMS = 2

    val defaultBottomOrder: List<HomeBottomBarItemId> = listOf(
        HomeBottomBarItemId.NEWS,
        HomeBottomBarItemId.CHATS,
        HomeBottomBarItemId.CONTACTS,
        HomeBottomBarItemId.SETTINGS,
        HomeBottomBarItemId.CALLS,
        HomeBottomBarItemId.PROFILE,
    )

    data class Snapshot(
        val isBottomBarVisible: Boolean,
        val customTabs: Boolean,
        val bottomOrder: List<HomeBottomBarItemId>,
        val hiddenItems: Set<HomeBottomBarItemId>,
        val showLabels: Boolean,
        val widthFillRatio: Int,
        val alignment: HomeBottomBarAlignment,
        val topPullDownSearchVisible: Boolean,
        val topSearchButtonVisible: Boolean,
        val topPasscodeButtonVisible: Boolean,
        val topDownloadMode: HomeTopDownloadMode,
        val topProxyButtonVisible: Boolean,
        val topMoreButtonVisible: Boolean,
    ) {
        fun effectiveVisibleItems(newsAvailable: Boolean, callsTabShown: Boolean): List<HomeBottomBarItemId> {
            if (!isBottomBarVisible) {
                return emptyList()
            }
            if (!customTabs) {
                val list = ArrayList<HomeBottomBarItemId>(4)
                if (newsAvailable) {
                    list.add(HomeBottomBarItemId.NEWS)
                    list.add(HomeBottomBarItemId.CHATS)
                } else {
                    list.add(HomeBottomBarItemId.CHATS)
                    list.add(HomeBottomBarItemId.CONTACTS)
                }
                list.add(if (callsTabShown) HomeBottomBarItemId.CALLS else HomeBottomBarItemId.SETTINGS)
                list.add(HomeBottomBarItemId.PROFILE)
                return list
            }
            val visible = bottomOrder.filter { item ->
                (item != HomeBottomBarItemId.NEWS || newsAvailable) && !hiddenItems.contains(item)
            }
            if (visible.size < MINIMUM_VISIBLE_BOTTOM_ITEMS) {
                return emptyList()
            }
            return visible
        }

        fun isEffectivelyBottomBarShown(newsAvailable: Boolean, callsTabShown: Boolean): Boolean =
            effectiveVisibleItems(newsAvailable, callsTabShown).isNotEmpty()

        fun isItemVisible(item: HomeBottomBarItemId, newsAvailable: Boolean, callsTabShown: Boolean): Boolean =
            effectiveVisibleItems(newsAvailable, callsTabShown).contains(item)

        fun canToggleItemOff(item: HomeBottomBarItemId, newsAvailable: Boolean, callsTabShown: Boolean): Boolean {
            if (!isItemVisible(item, newsAvailable, callsTabShown)) {
                return true
            }
            return item != HomeBottomBarItemId.CHATS
        }

        fun hasSettingsInBottomBar(newsAvailable: Boolean, callsTabShown: Boolean): Boolean =
            isItemVisible(HomeBottomBarItemId.SETTINGS, newsAvailable, callsTabShown)
    }

    @JvmStatic
    fun ensureMigrated() {
        if (NaConfig.homeLayoutVersion.Int() >= CURRENT_VERSION) {
            return
        }
        val legacyStyle = NaConfig.mainTabsStyle.Int()
        val isVisible = legacyStyle != MainTabsStyle.DISABLE.value
        val showLabels = legacyStyle != MainTabsStyle.TEXT_FREE.value
        val downloadMode = if (NaConfig.alwaysShowDownloadIcon.Bool()) {
            HomeTopDownloadMode.ALWAYS
        } else {
            HomeTopDownloadMode.AUTO
        }
        NaConfig.homeBottomBarVisible.setConfigBool(isVisible)
        NaConfig.homeBottomBarShowLabels.setConfigBool(showLabels)
        NaConfig.homeTopDownloadButtonMode.setConfigString(downloadMode.key)
        NaConfig.homeLayoutVersion.setConfigInt(CURRENT_VERSION)
    }

    @JvmStatic
    fun load(): Snapshot {
        ensureMigrated()
        val parsedOrder = parseItems(NaConfig.homeBottomBarItems.String())
        val normalizedOrder = normalizeOrder(parsedOrder)
        val parsedHidden = parseItems(NaConfig.homeBottomBarHiddenItems.String()).toMutableSet()
        return Snapshot(
            isBottomBarVisible = NaConfig.homeBottomBarVisible.Bool(),
            customTabs = NaConfig.homeBottomBarCustomTabs.Bool(),
            bottomOrder = normalizedOrder,
            hiddenItems = parsedHidden,
            showLabels = NaConfig.homeBottomBarShowLabels.Bool(),
            widthFillRatio = NaConfig.homeBottomBarWidthRatio.Int().coerceIn(0, 100),
            alignment = HomeBottomBarAlignment.fromKey(NaConfig.homeBottomBarAlignment.String()),
            topPullDownSearchVisible = !NekoConfig.disablePullDownSearch.Bool(),
            topSearchButtonVisible = NaConfig.homeTopSearchButtonVisible.Bool(),
            topPasscodeButtonVisible = NaConfig.homeTopPasscodeButtonVisible.Bool(),
            topDownloadMode = HomeTopDownloadMode.fromKey(NaConfig.homeTopDownloadButtonMode.String()),
            topProxyButtonVisible = NaConfig.homeTopProxyButtonVisible.Bool(),
            topMoreButtonVisible = NaConfig.homeTopMoreButtonVisible.Bool(),
        )
    }

    @JvmStatic
    fun isBottomBarShown(account: Int): Boolean {
        val snapshot = load()
        val mc = MessagesController.getInstance(account)
        return snapshot.isEffectivelyBottomBarShown(mc.newsFeedAllowed(), mc.callsTabShown())
    }

    @JvmStatic
    fun isTextFreeMode(): Boolean {
        val snapshot = load()
        return !snapshot.showLabels
    }

    @JvmStatic
    fun hasSettingsInBottomBar(account: Int): Boolean {
        val snapshot = load()
        val mc = MessagesController.getInstance(account)
        return snapshot.hasSettingsInBottomBar(mc.newsFeedAllowed(), mc.callsTabShown())
    }

    @JvmStatic
    fun hasVisibleSettingsEntry(account: Int): Boolean {
        val snapshot = load()
        val mc = MessagesController.getInstance(account)
        return hasVisibleSettingsEntry(snapshot, mc.newsFeedAllowed(), mc.callsTabShown())
    }

    @JvmStatic
    fun hasVisibleSettingsEntry(snapshot: Snapshot, newsAvailable: Boolean, callsTabShown: Boolean): Boolean {
        if (snapshot.hasSettingsInBottomBar(newsAvailable, callsTabShown)) {
            return true
        }
        if (NaConfig.sidebarSettingsActivity.Bool()) {
            return true
        }
        if (snapshot.topMoreButtonVisible) {
            return true
        }
        return false
    }

    @JvmStatic
    fun toggleBottomItem(
        item: HomeBottomBarItemId,
        newsAvailable: Boolean,
        callsTabShown: Boolean,
        account: Int,
    ): Snapshot {
        val current = load()
        val materialized = materializeCustomTabs(current, newsAvailable, callsTabShown)
        val currentlyVisible = materialized.effectiveVisibleItems(newsAvailable, callsTabShown)
        val isVisibleNow = currentlyVisible.contains(item)

        val nextOrder = materialized.bottomOrder.toMutableList()
        val nextHidden = materialized.hiddenItems.toMutableSet()
        var nextBarVisible = materialized.isBottomBarVisible

        if (isVisibleNow) {
            if (!materialized.canToggleItemOff(item, newsAvailable, callsTabShown)) {
                return current
            }
            if (currentlyVisible.size <= MINIMUM_VISIBLE_BOTTOM_ITEMS) {
                nextHidden.addAll(currentlyVisible)
                nextBarVisible = false
            } else {
                nextHidden.add(item)
            }
        } else {
            nextHidden.remove(item)
            if (!nextOrder.contains(item)) {
                nextOrder.add(item)
            }
            if (!nextBarVisible) {
                nextBarVisible = true
                if (item != HomeBottomBarItemId.CHATS) {
                    nextHidden.remove(HomeBottomBarItemId.CHATS)
                    if (!nextOrder.contains(HomeBottomBarItemId.CHATS)) {
                        nextOrder.add(0, HomeBottomBarItemId.CHATS)
                    }
                } else {
                    val partner = defaultBottomOrder.firstOrNull { candidate ->
                        candidate != HomeBottomBarItemId.CHATS &&
                            (candidate != HomeBottomBarItemId.NEWS || newsAvailable) &&
                            nextHidden.contains(candidate)
                    } ?: HomeBottomBarItemId.SETTINGS
                    nextHidden.remove(partner)
                }
            } else {
                val visibleAfter = nextOrder.filter {
                    (it != HomeBottomBarItemId.NEWS || newsAvailable) && !nextHidden.contains(it)
                }
                if (visibleAfter.size < MINIMUM_VISIBLE_BOTTOM_ITEMS) {
                    nextHidden.remove(HomeBottomBarItemId.CHATS)
                }
            }
        }

        val updated = materialized.copy(
            isBottomBarVisible = nextBarVisible,
            customTabs = true,
            bottomOrder = normalizeOrder(nextOrder),
            hiddenItems = nextHidden,
        )
        saveAndNotify(updated, account, syncCallsTab = (item == HomeBottomBarItemId.CALLS || !nextBarVisible))
        return updated
    }

    @JvmStatic
    fun moveVisibleBottomItem(
        item: HomeBottomBarItemId,
        targetVisibleIndex: Int,
        newsAvailable: Boolean,
        callsTabShown: Boolean,
        account: Int,
    ): Snapshot {
        val current = load()
        val materialized = materializeCustomTabs(current, newsAvailable, callsTabShown)
        val visible = materialized.effectiveVisibleItems(newsAvailable, callsTabShown).toMutableList()
        val oldIndex = visible.indexOf(item)
        if (oldIndex < 0) {
            return current
        }
        val clampedTarget = targetVisibleIndex.coerceIn(0, visible.size - 1)
        if (oldIndex == clampedTarget) {
            return current
        }
        visible.removeAt(oldIndex)
        visible.add(clampedTarget, item)

        val remainingHidden = materialized.bottomOrder.filter { !visible.contains(it) }
        val nextOrder = normalizeOrder(visible + remainingHidden)
        val updated = materialized.copy(
            customTabs = true,
            bottomOrder = nextOrder,
        )
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setShowLabels(showLabels: Boolean, account: Int): Snapshot {
        val updated = load().copy(showLabels = showLabels)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setWidthFillRatio(ratio: Int, account: Int): Snapshot {
        val updated = load().copy(widthFillRatio = ratio.coerceIn(0, 100))
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setAlignment(alignment: HomeBottomBarAlignment, account: Int): Snapshot {
        val updated = load().copy(alignment = alignment)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setTopPullDownSearchVisible(visible: Boolean, account: Int): Snapshot {
        NekoConfig.disablePullDownSearch.setConfigBool(!visible)
        val updated = load()
        notifyLayoutUpdated()
        return updated
    }

    @JvmStatic
    fun setTopSearchButtonVisible(visible: Boolean, account: Int): Snapshot {
        val updated = load().copy(topSearchButtonVisible = visible)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setTopPasscodeButtonVisible(visible: Boolean, account: Int): Snapshot {
        val updated = load().copy(topPasscodeButtonVisible = visible)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setTopDownloadMode(mode: HomeTopDownloadMode, account: Int): Snapshot {
        val updated = load().copy(topDownloadMode = mode)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setTopProxyButtonVisible(visible: Boolean, account: Int): Snapshot {
        val updated = load().copy(topProxyButtonVisible = visible)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun setTopMoreButtonVisible(visible: Boolean, account: Int): Snapshot {
        val updated = load().copy(topMoreButtonVisible = visible)
        saveAndNotify(updated, account, syncCallsTab = false)
        return updated
    }

    @JvmStatic
    fun syncCallsTabHiddenFromSystem(account: Int) {
        val current = load()
        if (!current.customTabs) {
            return
        }
        val mc = MessagesController.getInstance(account)
        if (!current.isItemVisible(HomeBottomBarItemId.CALLS, mc.newsFeedAllowed(), mc.callsTabShown())) {
            return
        }
        toggleBottomItem(HomeBottomBarItemId.CALLS, mc.newsFeedAllowed(), mc.callsTabShown(), account)
    }

    @JvmStatic
    fun resetAll(account: Int): Snapshot {
        NaConfig.customTitle.setConfigString(NaConfig.customTitle.defaultValue as String)
        NaConfig.customTitleUserName.setConfigBool(false)
        NaConfig.useSystemFontInTitle.setConfigBool(false)
        NaConfig.alwaysShowDownloadIcon.setConfigBool(false)
        NaConfig.disableDialogsFloatingButton.setConfigBool(false)
        NaConfig.hideTabBarPermissionWarnings.setConfigBool(false)
        NaConfig.showRecentChatsOnTabLongPress.setConfigBool(false)
        NaConfig.sidebarSettingsActivity.setConfigBool(true)
        NekoConfig.disablePullDownSearch.setConfigBool(false)
        NekoConfig.actionBarDecoration.setConfigInt(0)
        NekoConfig.newYear.setConfigBool(false)
        NekoConfig.disableAppBarShadow.setConfigBool(false)

        val reset = Snapshot(
            isBottomBarVisible = true,
            customTabs = false,
            bottomOrder = defaultBottomOrder,
            hiddenItems = emptySet(),
            showLabels = true,
            widthFillRatio = 0,
            alignment = HomeBottomBarAlignment.CENTER,
            topPullDownSearchVisible = true,
            topSearchButtonVisible = true,
            topPasscodeButtonVisible = true,
            topDownloadMode = HomeTopDownloadMode.AUTO,
            topProxyButtonVisible = false,
            topMoreButtonVisible = true,
        )
        saveAndNotify(reset, account, syncCallsTab = false)
        return reset
    }

    @JvmStatic
    fun notifyLayoutUpdated() {
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.homeLayoutUpdated)
    }

    private fun materializeCustomTabs(
        snapshot: Snapshot,
        newsAvailable: Boolean,
        callsTabShown: Boolean,
    ): Snapshot {
        if (snapshot.customTabs) {
            return snapshot
        }
        val visible = snapshot.effectiveVisibleItems(newsAvailable, callsTabShown)
        val hidden = defaultBottomOrder.filter { !visible.contains(it) }.toSet()
        val order = normalizeOrder(visible + defaultBottomOrder.filter { !visible.contains(it) })
        return snapshot.copy(
            customTabs = true,
            bottomOrder = order,
            hiddenItems = hidden,
        )
    }

    private fun saveAndNotify(snapshot: Snapshot, account: Int, syncCallsTab: Boolean) {
        NaConfig.homeLayoutVersion.setConfigInt(CURRENT_VERSION)
        NaConfig.homeBottomBarVisible.setConfigBool(snapshot.isBottomBarVisible)
        NaConfig.homeBottomBarCustomTabs.setConfigBool(snapshot.customTabs)
        NaConfig.homeBottomBarItems.setConfigString(snapshot.bottomOrder.joinToString(",") { it.key })
        NaConfig.homeBottomBarHiddenItems.setConfigString(
            defaultBottomOrder.filter { snapshot.hiddenItems.contains(it) }.joinToString(",") { it.key }
        )
        NaConfig.homeBottomBarShowLabels.setConfigBool(snapshot.showLabels)
        NaConfig.homeBottomBarWidthRatio.setConfigInt(snapshot.widthFillRatio.coerceIn(0, 100))
        NaConfig.homeBottomBarAlignment.setConfigString(snapshot.alignment.key)
        NaConfig.homeTopSearchButtonVisible.setConfigBool(snapshot.topSearchButtonVisible)
        NaConfig.homeTopPasscodeButtonVisible.setConfigBool(snapshot.topPasscodeButtonVisible)
        NaConfig.homeTopDownloadButtonMode.setConfigString(snapshot.topDownloadMode.key)
        NaConfig.homeTopProxyButtonVisible.setConfigBool(snapshot.topProxyButtonVisible)
        NaConfig.homeTopMoreButtonVisible.setConfigBool(snapshot.topMoreButtonVisible)

        val legacyStyle = when {
            !snapshot.isBottomBarVisible -> MainTabsStyle.DISABLE.value
            !snapshot.showLabels -> MainTabsStyle.TEXT_FREE.value
            else -> MainTabsStyle.DEFAULT.value
        }
        NaConfig.mainTabsStyle.setConfigInt(legacyStyle)
        NaConfig.alwaysShowDownloadIcon.setConfigBool(snapshot.topDownloadMode == HomeTopDownloadMode.ALWAYS)

        if (syncCallsTab && account >= 0) {
            val showCalls = snapshot.isBottomBarVisible && !snapshot.hiddenItems.contains(HomeBottomBarItemId.CALLS)
            val userConfig = UserConfig.getInstance(account)
            if (userConfig.showCallsTab != showCalls) {
                userConfig.setShowCallsTab(showCalls)
                NotificationCenter.getInstance(account)
                    .postNotificationName(NotificationCenter.callTabsVisibleToggled)
            }
        }
        notifyLayoutUpdated()
    }

    private fun parseItems(raw: String?): List<HomeBottomBarItemId> {
        if (raw.isNullOrBlank()) {
            return emptyList()
        }
        return raw.split(",").mapNotNull { HomeBottomBarItemId.fromKey(it.trim()) }
    }

    private fun normalizeOrder(items: List<HomeBottomBarItemId>): List<HomeBottomBarItemId> {
        val result = ArrayList<HomeBottomBarItemId>(defaultBottomOrder.size)
        val seen = HashSet<HomeBottomBarItemId>()
        for (item in items) {
            if (seen.add(item)) {
                result.add(item)
            }
        }
        for (item in defaultBottomOrder) {
            if (seen.add(item)) {
                result.add(item)
            }
        }
        return result
    }
}
