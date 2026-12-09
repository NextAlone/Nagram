package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.Components.Premium.LimitReachedBottomSheet.TYPE_ACCOUNTS;

import org.telegram.messenger.FileLog;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ShapeDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EdgeToEdgeSupportMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.CollapseTextCell;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FolderDrawable;
import org.telegram.ui.Components.HintsController;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.chat.ViewPositionWatcher;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Stories.recorder.HintView2;
import org.telegram.ui.Wallet.WalletActivity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Collections;
import java.util.List;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import tw.nekomimi.nekogram.BackButtonMenuRecent;
import tw.nekomimi.nekogram.helpers.PasscodeHelper;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.HomeBottomBarAlignment;
import xyz.nextalone.nagram.helper.HomeBottomBarItemId;
import xyz.nextalone.nagram.helper.HomeLayoutConfig;

public class MainTabsActivity extends ViewPagerActivity implements NotificationCenter.NotificationCenterDelegate, FactorAnimator.Target {

    private static final int COLLAPSED_ACCOUNT_COUNT = 5;
    private static final String ACCOUNT_LIST_COLLAPSED_KEY = "account_list_collapsed";

    static boolean isAccountListCollapsed() {
        return MessagesController.getGlobalMainSettings().getBoolean(ACCOUNT_LIST_COLLAPSED_KEY, false);
    }

    static void setAccountListCollapsed(boolean collapsed) {
        MessagesController.getGlobalMainSettings().edit().putBoolean(ACCOUNT_LIST_COLLAPSED_KEY, collapsed).apply();
    }

    private enum PageKind {
        SIDEBAR_SETTINGS,
        NEWS,
        CHATS,
        CONTACTS,
        SETTINGS,
        CALLS,
        PROFILE;

        @Nullable
        HomeBottomBarItemId toItemId() {
            switch (this) {
                case NEWS: return HomeBottomBarItemId.NEWS;
                case CHATS: return HomeBottomBarItemId.CHATS;
                case CONTACTS: return HomeBottomBarItemId.CONTACTS;
                case SETTINGS: return HomeBottomBarItemId.SETTINGS;
                case CALLS: return HomeBottomBarItemId.CALLS;
                case PROFILE: return HomeBottomBarItemId.PROFILE;
                default: return null;
            }
        }

        static PageKind fromItemId(HomeBottomBarItemId id) {
            switch (id) {
                case NEWS: return NEWS;
                case CHATS: return CHATS;
                case CONTACTS: return CONTACTS;
                case SETTINGS: return SETTINGS;
                case CALLS: return CALLS;
                case PROFILE: return PROFILE;
            }
            return CHATS;
        }
    }

    private final ArrayList<PageKind> activePages = new ArrayList<>();
    private List<HomeBottomBarItemId> visibleBottomItems = new ArrayList<>();
    private final ArrayList<HomeBottomBarItemId> attachedTabsOrder = new ArrayList<>();
    private final EnumMap<HomeBottomBarItemId, GlassTabView> tabViewsById = new EnumMap<>(HomeBottomBarItemId.class);
    private HomeLayoutConfig.Snapshot homeLayoutSnapshot;

    private int positionOf(PageKind kind) {
        return activePages.indexOf(kind);
    }

    private int positionChats() {
        final int pos = positionOf(PageKind.CHATS);
        return Math.max(0, pos);
    }

    private static boolean isEnabledSettingsSlide() {
        return NaConfig.INSTANCE.getSidebarSettingsActivity().Bool();
    }

    private void rebuildPagesModel() {
        homeLayoutSnapshot = HomeLayoutConfig.load();
        visibleBottomItems = new ArrayList<>(homeLayoutSnapshot.effectiveVisibleItems(newsTabShown, callsTabShown));
        activePages.clear();
        if (isEnabledSettingsSlide()) {
            activePages.add(PageKind.SIDEBAR_SETTINGS);
        }
        for (HomeBottomBarItemId item : visibleBottomItems) {
            activePages.add(PageKind.fromItemId(item));
        }
        if (!activePages.contains(PageKind.CHATS)) {
            activePages.add(PageKind.CHATS);
        }
    }

    private boolean newsTabShown, callsTabShown;
    private boolean optionalTabsPending;
    private boolean tabsVisibleByDialogs = true;
    private boolean tabsVisibleByTab = true;

    private static final int ANIMATOR_ID_TABS_VISIBLE = 0;
    private final BoolAnimator animatorTabsVisible = new BoolAnimator(ANIMATOR_ID_TABS_VISIBLE,
        this, CubicBezierInterpolator.EASE_OUT_QUINT, 380, true);


    private IUpdateLayout updateLayout;

    private UpdateLayoutWrapper updateLayoutWrapper;
    private FrameLayout tabsViewWrapper;
    private MainTabsLayout tabsView;
    private BlurredBackgroundDrawable tabsViewBackground;
    private View fadeView;

    public MainTabsActivity() {
        super();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            iBlur3SourceTabGlass = createTabSource(false);
            iBlur3SourceTabFrosted = createTabSource(true);
        } else {
            iBlur3SourceTabGlass = null;
            iBlur3SourceTabFrosted = null;
        }

        iBlur3SourceColor = new GlassSourceColor();

        newsTabShown = getMessagesController().newsFeedAllowed();
        callsTabShown = getMessagesController().callsTabShown();
        rebuildPagesModel();
        animatorTabsVisible.setValue(!visibleBottomItems.isEmpty(), false);

        Bulletin.Delegate delegate = new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                if (visibleBottomItems.isEmpty()) {
                    return navigationBarHeight;
                }
                final int tabHeight = isTextFreeMode() ? 36 : DialogsActivity.MAIN_TABS_HEIGHT;
                final int tabMargin = isTextFreeMode() ? 4 : DialogsActivity.MAIN_TABS_MARGIN;
                return navigationBarHeight + dp(tabHeight + tabMargin);
            }
        };

        Bulletin.addDelegate(this, delegate);
        Bulletin.addDelegate(contentView, delegate);
    }

    /** The pages under the tabs: an intermediate node over one or two of them, their glass or their frosted glass. */
    @RequiresApi(api = Build.VERSION_CODES.S)
    private GlassSourceRenderNode createTabSource(boolean frosted) {
        final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
        source.setupRenderer(new RenderNodeWithHash.Renderer() {
            @Override
            public void renderNodeCalculateHash(IBlur3Hash hash) {
                hash.add(getThemedColor(Theme.key_windowBackgroundWhite));
                hash.add(SharedConfig.chatBlurEnabled());

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            hash.addF(fragmentPosition.left);
                            hash.addF(fragmentPosition.top);
                            hash.add(fragment.getClassGuid());
                        }
                    }
                }
            }

            @Override
            public void renderNodeUpdateDisplayList(Canvas canvas) {
                final int width = fragmentView.getMeasuredWidth();
                final int height = fragmentView.getMeasuredHeight();

                canvas.drawColor(getThemedColor(Theme.key_windowBackgroundWhite));

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            canvas.save();
                            canvas.translate(fragmentPosition.left, fragmentPosition.top);
                            pageSource.draw(canvas, 0, 0, width, height);
                            canvas.restore();
                        }
                    }
                }
            }
        });
        return source;
    }

    @Override
    protected FrameLayout createContentView(Context context) {
        return new FrameLayout(context) {
            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                checkUi_tabsPosition();
                checkUi_fadeView();
                blur3_updateFragmentsGlass();
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                final int color = getEstBackgroundColor();
                if (insetLeft != 0) {
                    canvas.drawRect(0, 0, insetLeft, getHeight(), Theme.fillingPaint(color));
                }
                if (insetRight != 0) {
                    canvas.drawRect(getWidth() - insetRight, 0, getWidth(), getHeight(), Theme.fillingPaint(color));
                }

                super.dispatchDraw(canvas);
                blur3_invalidateBlur();
                blur3_updateFadeColors();
            }
        };
    }

    private int getEstBackgroundColor() {
        return ColorUtils.blendARGB(
                getThemedColor(Theme.key_windowBackgroundGray),
                getThemedColor(Theme.key_windowBackgroundWhite),
                viewPager != null ? viewPager.getPositionVisibility(positionChats()) : 1);
    }

    /** The fade over the content behind the tabs; a menu's item lifted out of the content passes under it too. */
    private static class FadeView extends View implements ItemOptions.ScrimOverlay {
        FadeView(Context context) {
            super(context);
        }
    }

    private boolean tabletLayout;
    public void updateLayout() {
//        if (tabletLayout == AndroidUtilities.isTablet()) return;
//        tabletLayout = AndroidUtilities.isTablet();
//
//        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
//        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
//        int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
//        if (tabletLayout) {
//            bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
//        }
//        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL);
//        if (tabletLayout) {
//            lp.leftMargin = dp(6);
//            lp.rightMargin = dp(6);
//            lp.topMargin = dp(6);
//        }
//        lp.bottomMargin = bottomMargin;
//
//        viewPager.setLayoutParams(lp);
//        viewPager.setTabletLayout(tabletLayout);
//        checkUi_fadeView();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateLayout();
    }

    @Override
    public void onResume() {
        super.onResume();
        blur3_updateColors();
        checkContactsTabBadge();
        checkUnreadCount(true);
        applyHomeLayout(false);

        showAccountChangeHint();
    }

    private void checkContactsTabBadge() {
        final GlassTabView contactsTab = tabViewsById.get(HomeBottomBarItemId.CONTACTS);
        if (tabsView == null || contactsTab == null) {
            return;
        }
        if (!visibleBottomItems.contains(HomeBottomBarItemId.CONTACTS)) {
            contactsTab.setCounter(null, true, false);
            return;
        }
        final boolean hasPermission = ContactsController.hasContactsPermission();
        if (hasPermission) {
            MessagesController.getGlobalNotificationsSettings().edit().putBoolean("askAboutContacts2", true).apply();
        }
        if (!NaConfig.INSTANCE.getHideTabBarPermissionWarnings().Bool() && UserConfig.getInstance(currentAccount).syncContacts && !hasPermission && MessagesController.getGlobalNotificationsSettings().getBoolean("askAboutContacts2", true)) {
            contactsTab.setCounter("!", true, true);
        } else {
            contactsTab.setCounter(null, true, true);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (accountSwitchHint != null) {
            accountSwitchHint.hide();
        }
    }

    @Override
    public View createView(Context context) {
        super.createView(context);
        tabletLayout = false;

        final int tabHeight = isTextFreeMode() ? 36 : DialogsActivity.MAIN_TABS_HEIGHT;
        final int tabMargin = isTextFreeMode() ? 4 : DialogsActivity.MAIN_TABS_MARGIN;
        final int tabHeightWithMargins = tabHeight + tabMargin * 2;

        tabsView = new MainTabsLayout(context, resourceProvider);
        tabsView.setClipChildren(false);
        tabsView.setPadding(dp(tabMargin + 4), dp(tabMargin + 4), dp(tabMargin + 4), dp(tabMargin + 4));
        tabsView.setMaxWidth(dp(328 + tabMargin * 2));

        tabViewsById.clear();
        attachedTabsOrder.clear();
        tabViewsById.put(HomeBottomBarItemId.CHATS, GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CHATS, R.string.MainTabsChats));
        tabViewsById.put(HomeBottomBarItemId.NEWS, GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.NEWS, R.string.NewsTitle));
        tabViewsById.put(HomeBottomBarItemId.CONTACTS, GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CONTACTS, R.string.MainTabsContacts));
        tabViewsById.put(HomeBottomBarItemId.SETTINGS, GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.SETTINGS, R.string.Settings));
        tabViewsById.put(HomeBottomBarItemId.CALLS, GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CALLS, R.string.MainTabsCalls));
        tabViewsById.put(HomeBottomBarItemId.PROFILE, GlassTabView.createAvatar(context, resourceProvider, currentAccount, R.string.MainTabsProfile));

        tabViewsById.get(HomeBottomBarItemId.CHATS).setOnLongClickListener(v -> {
            if (NaConfig.INSTANCE.getShowRecentChatsOnTabLongPress().Bool()) {
                BackButtonMenuRecent.show(currentAccount, this, v);
                return true;
            }
            return openFoldersSelector(v);
        });
        tabViewsById.get(HomeBottomBarItemId.NEWS).setOnLongClickListener(this::openNewsSettings);
        tabViewsById.get(HomeBottomBarItemId.CONTACTS).setOnLongClickListener(this::openContactsSelector);
        tabViewsById.get(HomeBottomBarItemId.CALLS).setOnLongClickListener(this::openCallsSelector);
        tabViewsById.get(HomeBottomBarItemId.PROFILE).setOnLongClickListener(this::openAccountSelector);

        tabsView.addTabToIgnoreClick(tabViewsById.get(HomeBottomBarItemId.CHATS));
        tabsView.addTabToIgnoreClick(tabViewsById.get(HomeBottomBarItemId.NEWS));
        tabsView.addTabToIgnoreClick(tabViewsById.get(HomeBottomBarItemId.CONTACTS));
        tabsView.addTabToIgnoreClick(tabViewsById.get(HomeBottomBarItemId.CALLS));
        tabsView.addTabToIgnoreClick(tabViewsById.get(HomeBottomBarItemId.PROFILE));

        for (final HomeBottomBarItemId itemId : HomeBottomBarItemId.values()) {
            final GlassTabView view = tabViewsById.get(itemId);
            if (view == null) continue;
            view.setOnClickListener(v -> {
                if (viewPager.isManualScrolling() || viewPager.isTouch()) {
                    return;
                }
                final int position = positionOf(PageKind.fromItemId(itemId));
                if (position < 0) {
                    return;
                }
                if (viewPager.getCurrentPosition() == position) {
                    final BaseFragment fragment = getCurrentVisibleFragment();
                    if (fragment instanceof MainTabsActivity.TabFragmentDelegate) {
                        ((MainTabsActivity.TabFragmentDelegate) fragment).onParentScrollToTop();
                    }
                    return;
                }
                selectTab(position, true);
                viewPager.scrollToPosition(position);
            });
        }

        iBlur3SourceColor.setColor(getThemedColor(Theme.key_windowBackgroundWhite));

        final ViewPositionWatcher viewPositionWatcher = new ViewPositionWatcher(contentView);

        BlurredBackgroundDrawableViewFactory iBlur3FactoryGlass = new BlurredBackgroundDrawableViewFactory(
            iBlur3SourceTabGlass != null ? iBlur3SourceTabGlass : iBlur3SourceColor,
            iBlur3SourceTabFrosted != null ? iBlur3SourceTabFrosted : iBlur3SourceColor,
            iBlur3SourceColor);
        iBlur3FactoryGlass.setSourceRootView(viewPositionWatcher, contentView);
        iBlur3FactoryGlass.setLiquidGlassEffectAllowed(true);

        tabsViewBackground = iBlur3FactoryGlass.create(tabsView, BlurredBackgroundProviderImpl.mainTabs(resourceProvider));
        tabsViewBackground.setRadius(dp(tabHeight / 2f));
        tabsViewBackground.setPadding(dp(tabMargin - 0.334f));
        tabsView.setBackground(tabsViewBackground);

        BlurredBackgroundDrawableViewFactory iBlur3FactoryFade = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        iBlur3FactoryFade.setSourceRootView(viewPositionWatcher, contentView);

        fadeView = new FadeView(context);
        BlurredBackgroundWithFadeDrawable fadeDrawable = new BlurredBackgroundWithFadeDrawable(iBlur3FactoryFade.create(fadeView, null));
        fadeDrawable.setFadeHeight(dp(60), true);
        fadeView.setBackground(fadeDrawable);

        contentView.addView(fadeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM));

        tabsViewWrapper = new FrameLayout(context);
        tabsViewWrapper.setOnClickListener(v -> {});
        tabsViewWrapper.addView(tabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, tabHeightWithMargins, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        tabsViewWrapper.setClipToPadding(false);
        contentView.addView(tabsViewWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        syncTabsOrderAndStyle(false);
        selectTab(viewPager.getCurrentPosition(), false);

        updateLayoutWrapper = new UpdateLayoutWrapper(context);
        contentView.addView(updateLayoutWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayout = ApplicationLoader.applicationLoaderInstance.takeUpdateLayout(getParentActivity(), updateLayoutWrapper);
        if (updateLayout != null) {
            updateLayout.updateAppUpdateViews(currentAccount, false);
        }

        updateLayout();
        checkUi_tabsPosition();
        checkUi_fadeView();
        checkUnreadCount(false);
        return contentView;
    }

    private void checkUnreadCount(boolean animated) {
        final GlassTabView chatsTab = tabViewsById.get(HomeBottomBarItemId.CHATS);
        if (tabsView == null || chatsTab == null) {
            return;
        }

        final int unreadCount = MessagesStorage.getInstance(currentAccount).getMainUnreadCount();
        if (unreadCount > 0) {
            final String unreadCountFmt = LocaleController.formatNumber(unreadCount, ',');
            chatsTab.setCounter(unreadCountFmt, false, animated);
        } else {
            chatsTab.setCounter(null, false, animated);
        }
    }

    public boolean openContactsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.msg_contact_add, getString(R.string.NewContact), () -> {
            new NewContactBottomSheet(this, getContext()).show();
        });
        o.add(R.drawable.msg_calls, getString(R.string.VoipChatRecentCalls), () -> {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            presentFragment(new CallLogActivity(args));
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        o.setGravity(Gravity.LEFT);
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    /** [NEWS-SETTINGS] A long press on News opens its settings, through the feed when it is open (it follows a change). */
    private boolean openNewsSettings(View anchor) {
        if (getContext() == null || getParentActivity() == null || !newsTabShown) return false;
        anchor.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS, android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            if (fragment instanceof NewsActivity) {
                ((NewsActivity) fragment).openNewsSettings();
                return true;
            }
        }
        presentFragment(new NewsSettingsActivity(null));
        return true;
    }

    public boolean openCallsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.menu_call_create, getString(R.string.GroupCallCreate2), () -> CallLogActivity.openCreateCall(this));
        o.add(R.drawable.msg_archive_hide, getString(R.string.HideCallTab), () -> {
            getUserConfig().setShowCallsTab(false);
            HomeLayoutConfig.syncCallsTabHiddenFromSystem(currentAccount);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    private Integer pendingFolderId;

    private boolean openFoldersSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ArrayList<MessagesController.DialogFilter> filters = getMessagesController().getDialogFilters();
        if (filters == null || filters.size() <= 1) return false;

        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        for (int i = 0; i < filters.size(); i++) {
            final MessagesController.DialogFilter folder = filters.get(i);
            final ActionBarMenuSubItem folderItem = new ActionBarMenuSubItem(getParentActivity(), 2, false, false, getResourceProvider());
            folderItem.setPadding(dp(18), 0, dp(18), 0);
            CharSequence title = folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name;
            title = Emoji.replaceEmoji(title, folderItem.getTextView().getPaint().getFontMetricsInt(), false);
            if (!folder.isDefault()) {
                title = MessageObject.replaceAnimatedEmoji(title, folder.entities, folderItem.getTextView().getPaint().getFontMetricsInt());
            }
            final int unreadCount = folder.isDefault()
                    ? MessagesStorage.getInstance(currentAccount).getMainUnreadCount()
                    : folder.unreadCount;
            if (unreadCount > 0) {
                final SpannableStringBuilder titleWithCounter = new SpannableStringBuilder(title);
                final int counterStart = titleWithCounter.length();
                titleWithCounter.append(String.valueOf(unreadCount));
                titleWithCounter.setSpan(
                        new FolderCounterSpan(unreadCount, hasUnmutedUnreadDialogs(folder)),
                        counterStart,
                        titleWithCounter.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                title = titleWithCounter;
                folderItem.setContentDescription(
                        TextUtils.concat(
                                folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name,
                                "\n",
                                LocaleController.formatPluralString("AccDescrUnreadCount", unreadCount)
                        )
                );
            }
            folderItem.setEmojiCacheType(folder.title_noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES);
            final int color = getMessagesController().folderTags ? folder.color : -1;
            folderItem.setTextAndIcon(title, 0, new FolderDrawable(getContext(), R.drawable.msg_folders, color));
            folderItem.getTextView().setEmojiColor(getThemedColor(Theme.key_featuredStickers_addButton));
            folderItem.setMinimumWidth(160);
            folderItem.setOnClickListener(e -> {
                o.dismiss();
                openFolder(folder.id);
            });
            o.addView(folderItem, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
//        o.setBlur(true);
        o.translate(-dp(8), -dp(4));
        o.setMaxHeight(dp(400));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.setGravity(Gravity.LEFT);
        o.show();

        return true;
    }

    private boolean hasUnmutedUnreadDialogs(MessagesController.DialogFilter folder) {
        final MessagesController messagesController = getMessagesController();
        final ArrayList<TLRPC.Dialog> dialogs = folder.isDefault()
                ? messagesController.getDialogs(0)
                : messagesController.getAllDialogs();
        for (int i = 0; i < dialogs.size(); i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (!folder.isDefault()) {
                long dialogId = dialog.id;
                if (DialogObject.isEncryptedDialog(dialogId)) {
                    final TLRPC.EncryptedChat encryptedChat = messagesController.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
                    if (encryptedChat != null) {
                        dialogId = encryptedChat.user_id;
                    }
                }
                if (!folder.includesDialog(getAccountInstance(), dialogId, dialog)) {
                    continue;
                }
            }
            if ((messagesController.getDialogUnreadCount(dialog) > 0 || dialog.unread_mark)
                    && !messagesController.isDialogMuted(dialog.id, 0)) {
                return true;
            }
        }
        return false;
    }

    private class FolderCounterSpan extends ReplacementSpan {

        private static final float HEIGHT_DP = 17.333f;
        private final String count;
        private final boolean hasUnmutedUnreadDialogs;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float counterWidth;

        FolderCounterSpan(int count, boolean hasUnmutedUnreadDialogs) {
            this.count = String.valueOf(count);
            this.hasUnmutedUnreadDialogs = hasUnmutedUnreadDialogs;
            textPaint.setTextSize(AndroidUtilities.dpf2(11));
            textPaint.setTypeface(AndroidUtilities.bold());
            counterWidth = Math.max(dp(HEIGHT_DP - 10), textPaint.measureText(this.count)) + dp(10);
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            return (int) Math.ceil(dp(5) + counterWidth);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            final float left = x + dp(5);
            final float centerY = (top + bottom) / 2f + dp(1);
            final float halfHeight = dp(HEIGHT_DP) / 2f;
            backgroundPaint.setColor(getThemedColor(
                hasUnmutedUnreadDialogs ?
                    Theme.key_featuredStickers_addButton :
                    Theme.key_chats_tabUnreadUnactiveBackground
            ));
            textPaint.setColor(getThemedColor(Theme.key_actionBarDefault));
            AndroidUtilities.rectTmp.set(left, centerY - halfHeight, left + counterWidth, centerY + halfHeight);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, halfHeight, halfHeight, backgroundPaint);
            final Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            final float baseline = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f;
            canvas.drawText(count, left + (counterWidth - textPaint.measureText(count)) / 2f, baseline, textPaint);
        }
    }

    private void openFolder(int folderId) {
        if (viewPager.getCurrentPosition() == positionChats() && dialogsActivity != null) {
            dialogsActivity.scrollToFolder(folderId);
        } else {
            if (dialogsActivity == null) {
                prepareDialogsActivity(null);
            }
            pendingFolderId = folderId;
            selectTab(positionChats(), true);
            viewPager.scrollToPosition(positionChats());
        }
    }

    public static void makeAccountSelector(BaseFragment fragment, int currentAccount, ItemOptions o) {
        final ArrayList<Integer> accountNumbers = new ArrayList<>();

        accountNumbers.clear();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (PasscodeHelper.isAccountHidden(a)) continue;
            if (UserConfig.getInstance(a).isClientActivated()) {
                accountNumbers.add(a);
            }
        }
        UserConfig.sortAccounts(accountNumbers);

        if (UserConfig.getActivatedAccountsCount() < UserConfig.MAX_ACCOUNT_COUNT) {
            o.add(R.drawable.msg_addbot, getString(R.string.AddAccount), () -> {
                int availableAccount = UserConfig.requestAccountSlot();
                if (availableAccount >= 0) {
                    fragment.presentFragment(new LoginActivity(availableAccount));
                } else {
                    fragment.showDialog(new LimitReachedBottomSheet(fragment, fragment.getContext(), TYPE_ACCOUNTS, currentAccount, null));
                }
            });
        }

        if (BuildConfig.DEBUG) {
            o.add(R.drawable.menu_download_round, "Dump Canvas", () -> AndroidUtilities.runOnUIThread(fragment::dumpCanvas, 1000));
            o.add(R.drawable.menu_feature_paid, "Test", () -> fragment.presentFragment(new NestedRecyclerCoordinatorTestActivity()));
        }

        if (accountNumbers.size() > 0) {
            if (o.getItemsCount() > 0) o.addGap();
            final LinearLayout accountsContainer = new LinearLayout(fragment.getContext());
            accountsContainer.setOrientation(LinearLayout.VERTICAL);
            final LinearLayout overflowContainer = new LinearLayout(fragment.getContext());
            overflowContainer.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < accountNumbers.size(); i++) {
                final int acc = accountNumbers.get(i);
                final int account = acc;
                final View btn = accountView(fragment, acc, currentAccount == acc);
                btn.setOnClickListener(v -> {
                    if (currentAccount == account) return;
                    o.dismiss();
                    if (LaunchActivity.instance != null) {
                        LaunchActivity.instance.switchToAccount(account, true);
                    }
                });
                if (i >= COLLAPSED_ACCOUNT_COUNT) {
                    overflowContainer.addView(btn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
                } else {
                    accountsContainer.addView(btn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
                }
            }
            if (overflowContainer.getChildCount() > 0) {
                accountsContainer.addView(overflowContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
                final CollapseTextCell collapseButton = new CollapseTextCell(fragment.getContext(), fragment.getResourceProvider());
                final boolean[] collapsed = {isAccountListCollapsed()};
                overflowContainer.setVisibility(collapsed[0] ? View.GONE : View.VISIBLE);
                collapseButton.set(
                        getString(collapsed[0] ? R.string.ShowMore : R.string.ShowLess),
                        collapsed[0]);
                collapseButton.setBackground(Theme.createRadSelectorDrawable(fragment.getThemedColor(Theme.key_listSelector), 0, 0));
                collapseButton.setOnClickListener(v -> {
                    collapsed[0] = !collapsed[0];
                    setAccountListCollapsed(collapsed[0]);
                    collapseButton.set(
                            getString(collapsed[0] ? R.string.ShowMore : R.string.ShowLess),
                            collapsed[0]);
                    animateAccountOverflow(o, accountsContainer, overflowContainer, collapseButton, !collapsed[0]);
                });
                accountsContainer.addView(collapseButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 46));
            }
            o.addView(accountsContainer, LayoutHelper.createLinear(230, LayoutHelper.WRAP_CONTENT));
        }
    }

    private static void animateAccountOverflow(
            ItemOptions options,
            LinearLayout accountsContainer,
            LinearLayout overflowContainer,
            CollapseTextCell collapseButton,
            boolean expand
    ) {
        collapseButton.setEnabled(false);
        final ViewGroup.LayoutParams layoutParams = overflowContainer.getLayoutParams();
        final int startHeight = overflowContainer.getVisibility() == View.VISIBLE ? overflowContainer.getHeight() : 0;

        overflowContainer.setVisibility(View.VISIBLE);
        layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        overflowContainer.measure(
                View.MeasureSpec.makeMeasureSpec(accountsContainer.getMeasuredWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int endHeight = expand ? overflowContainer.getMeasuredHeight() : 0;
        layoutParams.height = startHeight;

        ValueAnimator animator = ValueAnimator.ofInt(startHeight, endHeight);
        animator.addUpdateListener(animation -> {
            layoutParams.height = (int) animation.getAnimatedValue();
            overflowContainer.requestLayout();
            options.reposition();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                overflowContainer.setVisibility(expand ? View.VISIBLE : View.GONE);
                collapseButton.setEnabled(true);
                overflowContainer.requestLayout();
                options.reposition();
            }
        });
        animator.setDuration(340);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.start();
    }

    public boolean openAccountSelector(View button) {
        ItemOptions o = ItemOptions.makeOptions(this, button);
        makeAccountSelector(this, currentAccount, o);

        o.disableHoverRelease();
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();

        HintsController.Hint.AccountSwitchHint.doNotShowAgain();

        return true;
    }

    public static LinearLayout accountView(BaseFragment fragment, int account, boolean selected) {
        final LinearLayout btn = new LinearLayout(fragment.getContext());
        btn.setOrientation(LinearLayout.HORIZONTAL);
        ThemeBind.selectorBackground(btn, Theme.createRadSelectorDrawable(fragment.getThemedColor(Theme.key_listSelector), 0, 0), null, ThemeBind.of(Theme.key_listSelector), fragment.getResourceProvider());

        final TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();

        final AvatarDrawable avatarDrawable = new AvatarDrawable();
        avatarDrawable.setInfo(user);

        final FrameLayout avatarContainer = new FrameLayout(fragment.getContext()) {
            private final Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (selected) {
                    selectedPaint.setStyle(Paint.Style.STROKE);
                    selectedPaint.setStrokeWidth(dp(1.33f));
                    selectedPaint.setColor(fragment.getThemedColor(Theme.key_featuredStickers_addButton));
                    canvas.drawCircle(getWidth() / 2.0f, getHeight() / 2.0f, dp(16), selectedPaint);
                }
                super.dispatchDraw(canvas);
            }
        };
        btn.addView(avatarContainer, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));

        final BackupImageView avatarView = new BackupImageView(fragment.getContext());
        if (selected) {
            avatarView.setScaleX(0.833f);
            avatarView.setScaleY(0.833f);
        }
        avatarView.setRoundRadius(dp(16));
        avatarView.getImageReceiver().setCurrentAccount(account);
        avatarView.setForUserOrChat(user, avatarDrawable);
        avatarContainer.addView(avatarView, LayoutHelper.createLinear(32, 32, Gravity.CENTER, 1, 1, 1, 1));

        final TextView textView = new TextView(fragment.getContext());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        ThemeBind.textColor(textView, Theme.key_dialogTextBlack, fragment.getResourceProvider());
        textView.setText(UserObject.getUserName(user));
        textView.setMaxLines(2);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(textView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 13, 0, 14, 0));

        return btn;
    }

    @Override
    protected void onViewPagerScrollEnd() {
        if (tabsView != null) {
            selectTab(viewPager.getCurrentPosition(), true);
            setGestureSelectedOverride(0, false);
        }
        blur3_invalidateBlur();

        if (viewPager != null) {
            final int currentPosition = viewPager.getCurrentPosition();
            final int profilePos = positionOf(PageKind.PROFILE);
            if (profilePos >= 0 && currentPosition != profilePos) {
                dropFragmentAtPosition(profilePos);
            }
            if (pendingFolderId != null && currentPosition == positionChats() && dialogsActivity != null) {
                dialogsActivity.scrollToFolder(pendingFolderId);
                pendingFolderId = null;
            }
        }
        if (optionalTabsPending) {
            optionalTabsPending = false;
            AndroidUtilities.runOnUIThread(() -> applyHomeLayout(true));
        }
    }

    @Override
    protected void onViewPagerTabAnimationUpdate(boolean manual) {
        final boolean isDragByGesture = !manual;

        if (tabsView != null) {
            final float position = viewPager.getPositionAnimated();
            setGestureSelectedOverride(position, isDragByGesture);
            if (isDragByGesture) {
                selectTab(Math.round(position), true);
            }
        }

        checkUi_fadeView();
        blur3_invalidateBlur();
        contentView.invalidate();
    }


    @Override
    protected int getFragmentsCount() {
        return activePages.size();
    }

    @Override
    protected int getStartPosition() {
        return positionChats();
    }

    private DialogsActivity dialogsActivity;

    @Override
    public boolean onBackPressed(boolean invoked) {
        final boolean result = super.onBackPressed(invoked);
        if (result) {
            final int startPosition = getStartPosition();
            if (viewPager.getCurrentPosition() != startPosition) {
                if (invoked) {
                    viewPager.scrollToPosition(startPosition);
                }
                return false;
            }
        }
        return result;
    }

    public DialogsActivity prepareDialogsActivity(Bundle bundle) {
        if (bundle == null) {
            bundle = new Bundle();
        }

        bundle.putBoolean("hasMainTabs", true);
        dialogsActivity = new DialogsActivity(bundle);
        dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
        putFragmentAtPosition(positionChats(), dialogsActivity);
        return dialogsActivity;
    }

    @Override
    protected BaseFragment createBaseFragmentAt(int position) {
        if (position < 0 || position >= activePages.size()) {
            return null;
        }
        final PageKind kind = activePages.get(position);
        switch (kind) {
            case NEWS:
                return new NewsActivity();
            case CONTACTS: {
                Bundle args = new Bundle();
                args.putBoolean("needPhonebook", true);
                args.putBoolean("needFinishFragment", false);
                args.putBoolean("hasMainTabs", true);
                return new ContactsActivity(args);
            }
            case CALLS: {
                Bundle args = new Bundle();
                args.putBoolean("needFinishFragment", false);
                args.putBoolean("hasMainTabs", true);
                return new CallLogActivity(args);
            }
            case SETTINGS:
            case SIDEBAR_SETTINGS: {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", true);
                return new SettingsActivity(args);
            }
            case CHATS: {
                Bundle args = new Bundle();
                args.putBoolean("hasMainTabs", true);
                dialogsActivity = new DialogsActivity(args);
                dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
                return dialogsActivity;
            }
            case PROFILE: {
                Bundle args = new Bundle();
                args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
                args.putBoolean("my_profile", true);
                args.putBoolean("hasMainTabs", true);
                return new ProfileActivity(args);
            }
        }
        return null;
    }

    /** [NEWS-PREVIEW] A tab (News) hides the tab bar while its preview stands over the blurred screen. */
    public void setTabsVisibleByTab(boolean visible) {
        tabsVisibleByTab = visible;
        updateAnimatorTabsVisible(true);
    }

    private void updateAnimatorTabsVisible(boolean animated) {
        final boolean shouldShow = !visibleBottomItems.isEmpty() && tabsVisibleByDialogs && tabsVisibleByTab;
        animatorTabsVisible.setValue(shouldShow, animated);
    }

    public DialogsActivity getDialogsActivity() {
        return dialogsActivity;
    }

    /* */

    public void selectTab(int position, boolean animated) {
        for (EnumMap.Entry<HomeBottomBarItemId, GlassTabView> entry : tabViewsById.entrySet()) {
            final int tabPos = positionOf(PageKind.fromItemId(entry.getKey()));
            entry.getValue().setSelected(tabPos >= 0 && tabPos == position, animated);
        }
    }

    public void setGestureSelectedOverride(float animatedPosition, boolean allow) {
        for (EnumMap.Entry<HomeBottomBarItemId, GlassTabView> entry : tabViewsById.entrySet()) {
            final int position = positionOf(PageKind.fromItemId(entry.getKey()));
            final float visibility = position >= 0 ? Math.max(0, 1f - Math.abs(position - animatedPosition)) : 0f;
            entry.getValue().setGestureSelectedOverride(visibility, allow);
        }
        tabsView.invalidate();
    }


    /* * */

    public interface TabFragmentDelegate {
        default boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
            return false;
        }

        default void onParentScrollToTop() {

        }

        default void onParentTabAppear() {

        }

        default GlassSourceRenderNode getGlassSource() {
            return null;
        }

        default GlassSourceRenderNode getFrostedGlassSource() {
            return null;
        }
    }

    @Override
    protected boolean canScrollForward(MotionEvent ev) {
        return canScrollInternal(ev, true);
    }

    @Override
    protected boolean canScrollBackward(MotionEvent ev) {
        return canScrollInternal(ev, false);
    }

    private boolean canScrollInternal(MotionEvent ev, boolean forward) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment instanceof TabFragmentDelegate) {
            final TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
            return delegate.canParentTabsSlide(ev, forward);

        }

        return false;
    }


    /* * */

    private int navigationBarHeight;
    private int insetLeft;
    private int insetRight;

    @NonNull
    @Override
    protected WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);

        insetLeft = systemInsets.left;
        insetRight = systemInsets.right;

        navigationBarHeight = systemInsets.bottom;
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        updateLayoutWrapper.setPadding(0, 0, 0, navigationBarHeight);

        // 根据textFreeMode设置调整底部导航栏高度
        final int tabHeight = isTextFreeMode() ? 36 : DialogsActivity.MAIN_TABS_HEIGHT;
        final int tabMargin = isTextFreeMode() ? 4 : DialogsActivity.MAIN_TABS_MARGIN;
        final int tabHeightWithMargins = tabHeight + tabMargin * 2;

        ViewGroup.MarginLayoutParams lp;
        {
            final int height = navigationBarHeight + updateLayoutHeight + dp(tabHeightWithMargins);
            lp = (ViewGroup.MarginLayoutParams) fadeView.getLayoutParams();
            if (lp.height != height) {
                lp.height = height;
                fadeView.setLayoutParams(lp);
            }
        }
        {
            int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
            if (tabletLayout) {
                bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
            }
            lp = (ViewGroup.MarginLayoutParams) viewPager.getLayoutParams();
            if (lp.bottomMargin != bottomMargin || lp.leftMargin != systemInsets.left || lp.rightMargin != systemInsets.right) {
                lp.leftMargin = systemInsets.left;
                lp.rightMargin = systemInsets.right;
                lp.bottomMargin = bottomMargin;
                viewPager.setLayoutParams(lp);
            }
        }

        tabsViewWrapper.setPadding(systemInsets.left, 0, systemInsets.right, navigationBarHeight);

        final WindowInsetsCompat consumed = isUpdateLayoutVisible ?
            insets.inset(0, 0, 0, navigationBarHeight) : insets;

        checkUi_tabsPosition();
        checkUi_fadeView();

        return super.onApplyWindowInsets(v, consumed);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.notificationsCountUpdated || id == NotificationCenter.updateInterfaces) {
            checkUnreadCount(fragmentView != null && fragmentView.isAttachedToWindow());
        } else if (id == NotificationCenter.appUpdateLoading) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(null);
                updateLayout.updateAppUpdateViews(currentAccount, true);
            }
        } else if (id == NotificationCenter.fileLoaded) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadProgressChanged) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(args);
            }
        } else if (id == NotificationCenter.appUpdateAvailable) {
            if (updateLayout != null && LaunchActivity.instance != null) {
                updateLayout.updateAppUpdateViews(currentAccount, LaunchActivity.instance.getMainFragmentsStackSize() == 1);
            }
        } else if (id == NotificationCenter.needSetDayNightTheme) {
            clearAllHiddenFragments();
        } else if (id == NotificationCenter.mainUserInfoChanged) {
            final GlassTabView profileTab = tabViewsById.get(HomeBottomBarItemId.PROFILE);
            if (profileTab != null) {
                profileTab.updateUserAvatar(currentAccount);
            }
        } else if (id == NotificationCenter.contactsPermissionBadgeCheck) {
            checkContactsTabBadge();
        } else if (id == NotificationCenter.appConfigUpdated || id == NotificationCenter.currentUserPremiumStatusChanged || id == NotificationCenter.callTabsVisibleToggled || id == NotificationCenter.homeLayoutUpdated) {
            applyHomeLayout(fragmentView != null && fragmentView.isAttachedToWindow());
        }
    }

    private void syncTabsOrderAndStyle(boolean animated) {
        if (tabsView == null || homeLayoutSnapshot == null) {
            return;
        }
        final List<HomeBottomBarItemId> desiredOrder = homeLayoutSnapshot.getBottomOrder();
        if (!attachedTabsOrder.equals(desiredOrder)) {
            tabsView.removeAllViews();
            attachedTabsOrder.clear();
            for (HomeBottomBarItemId itemId : desiredOrder) {
                final GlassTabView view = tabViewsById.get(itemId);
                if (view != null) {
                    tabsView.addView(view);
                    attachedTabsOrder.add(itemId);
                }
            }
            animated = false;
        }

        final boolean showLabels = homeLayoutSnapshot.getShowLabels();
        for (HomeBottomBarItemId itemId : desiredOrder) {
            final GlassTabView view = tabViewsById.get(itemId);
            if (view != null) {
                view.setShowLabel(showLabels);
                tabsView.setViewVisible(view, visibleBottomItems.contains(itemId), animated);
            }
        }

        final int tabHeight = isTextFreeMode() ? 36 : DialogsActivity.MAIN_TABS_HEIGHT;
        final int tabMargin = isTextFreeMode() ? 4 : DialogsActivity.MAIN_TABS_MARGIN;
        final int tabHeightWithMargins = tabHeight + tabMargin * 2;
        final int fillRatio = homeLayoutSnapshot.getWidthFillRatio();

        tabsView.setPadding(dp(tabMargin + 4), dp(tabMargin + 4), dp(tabMargin + 4), dp(tabMargin + 4));
        tabsView.setMaxWidth(dp(328 + tabMargin * 2));
        tabsView.setWidthFillRatio(fillRatio);
        if (tabsViewBackground != null) {
            tabsViewBackground.setRadius(dp(tabHeight / 2f));
            tabsViewBackground.setPadding(dp(tabMargin - 0.334f));
        }

        final int horizontalGravity;
        if (fillRatio >= 100) {
            horizontalGravity = Gravity.CENTER_HORIZONTAL;
        } else {
            final HomeBottomBarAlignment alignment = homeLayoutSnapshot.getAlignment();
            if (alignment == HomeBottomBarAlignment.LEFT) {
                horizontalGravity = Gravity.LEFT;
            } else if (alignment == HomeBottomBarAlignment.RIGHT) {
                horizontalGravity = Gravity.RIGHT;
            } else {
                horizontalGravity = Gravity.CENTER_HORIZONTAL;
            }
        }

        ViewGroup.LayoutParams rawLp = tabsView.getLayoutParams();
        if (rawLp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rawLp;
            final int targetWidth = LayoutHelper.WRAP_CONTENT;
            final int targetGravity = Gravity.BOTTOM | horizontalGravity;
            final int sideMargin = dp(4);
            if (lp.width != targetWidth || lp.height != dp(tabHeightWithMargins) || lp.gravity != targetGravity || lp.leftMargin != sideMargin || lp.rightMargin != sideMargin) {
                lp.width = targetWidth;
                lp.height = dp(tabHeightWithMargins);
                lp.gravity = targetGravity;
                lp.leftMargin = sideMargin;
                lp.rightMargin = sideMargin;
                tabsView.setLayoutParams(lp);
            }
        }

        if (fadeView != null && updateLayoutWrapper != null) {
            final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
            final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
            final int fadeHeight = navigationBarHeight + updateLayoutHeight + dp(tabHeightWithMargins);
            ViewGroup.MarginLayoutParams fadeLp = (ViewGroup.MarginLayoutParams) fadeView.getLayoutParams();
            if (fadeLp != null && fadeLp.height != fadeHeight) {
                fadeLp.height = fadeHeight;
                fadeView.setLayoutParams(fadeLp);
            }
        }

        tabsView.requestLayout();
        updateAnimatorTabsVisible(animated);
        checkUi_tabsPosition();
        checkUi_fadeView();
        blur3_updateFragmentsGlass();
    }

    private void applyHomeLayout(boolean animated) {
        if (destroyed) {
            return;
        }
        if (fragmentView != null && viewPager != null && (viewPager.isTouch() || viewPager.isManualScrolling())) {
            optionalTabsPending = true;
            return;
        }

        final boolean nextNews = getMessagesController().newsFeedAllowed();
        final boolean nextCalls = getMessagesController().callsTabShown();
        final ArrayList<PageKind> oldPages = new ArrayList<>(activePages);
        final int oldCurrentPos = viewPager != null ? viewPager.getCurrentPosition() : positionChats();
        final PageKind oldCurrentKind = (oldCurrentPos >= 0 && oldCurrentPos < oldPages.size()) ? oldPages.get(oldCurrentPos) : PageKind.CHATS;

        newsTabShown = nextNews;
        callsTabShown = nextCalls;
        rebuildPagesModel();

        if (!oldPages.equals(activePages)) {
            final SparseArray<FragmentState> remapped = new SparseArray<>();
            for (int oldPos = 0; oldPos < oldPages.size(); oldPos++) {
                final FragmentState state = fragmentsArr.get(oldPos);
                if (state == null) continue;
                final int newPos = activePages.indexOf(oldPages.get(oldPos));
                if (newPos >= 0) {
                    remapped.put(newPos, state);
                }
            }
            int targetPos = activePages.indexOf(oldCurrentKind);
            if (targetPos < 0) {
                targetPos = positionChats();
            }
            final PageKind targetKind = activePages.get(targetPos);
            final boolean forceRebind = targetKind != oldCurrentKind;
            remapFragments(remapped, targetPos, forceRebind);
        }

        if (fragmentView != null && tabsView != null) {
            syncTabsOrderAndStyle(animated);
            checkContactsTabBadge();
            if (viewPager != null) {
                selectTab(viewPager.getCurrentPosition(), false);
            }
        }
    }

    private NotificationCenter.ObserversGroup observersGroup;

    @Override
    public boolean onFragmentCreate() {
        observersGroup = NotificationCenter.getInstance(currentAccount)
            .createObserversGroup(this)
            .add(NotificationCenter.fileLoaded)
            .add(NotificationCenter.fileLoadProgressChanged)
            .add(NotificationCenter.fileLoadFailed)
            .add(NotificationCenter.notificationsCountUpdated)
            .add(NotificationCenter.updateInterfaces)
            .add(NotificationCenter.mainUserInfoChanged)
            .add(NotificationCenter.contactsPermissionBadgeCheck)
            .add(NotificationCenter.appConfigUpdated)
            .add(NotificationCenter.currentUserPremiumStatusChanged)
            .add(NotificationCenter.callTabsVisibleToggled)
            .addGlobal(NotificationCenter.appUpdateAvailable)
            .addGlobal(NotificationCenter.appUpdateLoading)
            .addGlobal(NotificationCenter.needSetDayNightTheme)
            .addGlobal(NotificationCenter.homeLayoutUpdated);

        applyHomeLayout(false);

        return super.onFragmentCreate();
    }

    private boolean destroyed;

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        Bulletin.removeDelegate(this);
        Bulletin.removeDelegate(contentView);

        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }

        super.onFragmentDestroy();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_TABS_VISIBLE) {
            checkUi_tabsPosition();
            checkUi_fadeView();
        }
    }

    private void checkUi_fadeView() {
        if (viewPager == null || fadeView == null) {
            return;
        }

        final float animatedPosition = viewPager.getPositionAnimated();
        final int profilePos = positionOf(PageKind.PROFILE);
        final float isProfile = profilePos >= 0 ? (1f - MathUtils.clamp(Math.abs(profilePos - animatedPosition), 0, 1)) : 0f;
        final float hide = 1f - AndroidUtilities.getNavigationBarThirdButtonsFactor(0, 1f, navigationBarHeight);
        float alpha = (1f - isProfile * hide) * animatorTabsVisible.getFloatValue();
        if (tabletLayout) {
            alpha = 0.0f;
        }

        fadeView.setAlpha(alpha);
        fadeView.setTranslationY(isProfile * dp(48));
        fadeView.setVisibility(alpha > 0 ? View.VISIBLE : View.GONE);
    }

    private void checkUi_tabsPosition() {
        // The tabs animator can fire synchronously while super.createView() is still
        // creating the dialogs page, before the views below exist.
        if (tabsViewWrapper == null || tabsView == null || updateLayoutWrapper == null) {
            return;
        }
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int normalY = -(updateLayoutHeight);
        final int hiddenY = normalY + dp(isTextFreeMode() ? 30 : 40);

        final float factor = animatorTabsVisible.getFloatValue();
        final float scale = lerp(0.85f, 1f, factor);

        tabsViewWrapper.setTranslationY(lerp(hiddenY, normalY, factor));
        tabsView.setClickable(factor > 1);
        tabsView.setEnabled(factor > 1);
        tabsView.setAlpha(factor);
        tabsView.setVisibility(factor > 0 ? View.VISIBLE : View.GONE);
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = super.getThemeDescriptions();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::blur3_updateColors;

        return themeDescriptions;
    }

    /* * */

    private class MainTabsActivityControllerImpl implements MainTabsActivityController {
        @Override
        public void setTabsVisible(boolean visible) {
            tabsVisibleByDialogs = visible;
            updateAnimatorTabsVisible(true);
        }
    }


    /* Slide */

    @Override
    public boolean canBeginSlide() {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null && fragment.canBeginSlide();
    }

    @Override
    public void onBeginSlide() {
        super.onBeginSlide();
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onBeginSlide();
        }
    }

    @Override
    public void onSlideProgress(boolean isOpen, float progress) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onSlideProgress(isOpen, progress);
        }
    }

    @Override
    public Animator getCustomSlideTransition(boolean topFragment, boolean backAnimation, float distanceToMove) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null ? fragment.getCustomSlideTransition(topFragment, backAnimation, distanceToMove) : null;
    }

    @Override
    public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.prepareFragmentToSlide(topFragment, beginSlide);
        }
    }


    private HintView2 accountSwitchHint;
    private boolean accountSwitchHintShown;

    private void showAccountChangeHint() {
        if (accountSwitchHintShown) return;
        if (!visibleBottomItems.contains(HomeBottomBarItemId.PROFILE)) return;

        if (accountSwitchHint == null && HintsController.Hint.AccountSwitchHint.show()) {
            AndroidUtilities.runOnUIThread(() -> {
                final GlassTabView v = tabViewsById.get(HomeBottomBarItemId.PROFILE);
                if (getContext() == null || v == null || !visibleBottomItems.contains(HomeBottomBarItemId.PROFILE)) return;
                final float translate = (contentView.getWidth() - ((tabsView.getX() + v.getX()) + v.getWidth()) + v.getWidth() / 2f) / AndroidUtilities.density;

                accountSwitchHint = new HintView2(getContext(), HintView2.DIRECTION_BOTTOM);
                accountSwitchHint.setTranslationY(-navigationBarHeight + dp(4));
                accountSwitchHint.setPadding(dp(7.33f), 0, dp(7.33f), 0);
                accountSwitchHint.setMultilineText(false);
                accountSwitchHint.setCloseButton(true);
                accountSwitchHint.setText(getString(R.string.SwitchAccountHint));
                accountSwitchHint.setJoint(1, -translate + 7.33f);
                contentView.addView(accountSwitchHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 0, 0, 0, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
                accountSwitchHint.setOnHiddenListener(() -> AndroidUtilities.removeFromParent(accountSwitchHint));
                accountSwitchHint.setDuration(8000);
                accountSwitchHint.show();

                HintsController.Hint.AccountSwitchHint.increment();
            }, 1500);
        }

        accountSwitchHintShown = true;
    }


    /* * */

    private final @NonNull GlassSourceColor iBlur3SourceColor;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabGlass;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabFrosted;

    /** The one the tabs draw now; null with the blur off, they are on the color then. */
    @Nullable
    private GlassSourceRenderNode getActiveTabSource() {
        final GlassSettings settings = GlassEngine.getCurrentGlassSettings();
        if (!settings.isBlurEnabled) {
            return null;
        }
        return settings.isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33 ? iBlur3SourceTabGlass : iBlur3SourceTabFrosted;
    }

    private final RectF fragmentPosition = new RectF();
    private final RectF tabsCapturePosition = new RectF();
    private final Runnable onFragmentGlassCaptured = this::blur3_onFragmentGlassCaptured;

    private void blur3_onFragmentGlassCaptured() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && iBlur3SourceTabGlass != null) {
            iBlur3SourceTabGlass.invalidateRenderer();
            iBlur3SourceTabFrosted.invalidateRenderer();
            blur3_invalidateBlur();
        }
    }

    /** The tabs go to the capture of the page under them: the full width, the place of the shown tabs whatever they do. */
    private void blur3_updateFragmentsGlass() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || contentView == null) {
            return;
        }

        final int tabHeight = isTextFreeMode() ? 36 : DialogsActivity.MAIN_TABS_HEIGHT;
        final int tabMargin = isTextFreeMode() ? 4 : DialogsActivity.MAIN_TABS_MARGIN;
        final int updateLayoutHeight = updateLayoutWrapper != null && updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int bottom = contentView.getHeight() - navigationBarHeight - updateLayoutHeight - dp(tabMargin);
        final int top = bottom - dp(tabHeight);

        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            final View view = fragment.fragmentView;
            if (view == null || view.getWidth() <= 0 || !(fragment instanceof TabFragmentDelegate)) {
                continue;
            }
            if (top >= view.getHeight()) {
                fragment.setParentGlass(null, null);
            } else {
                tabsCapturePosition.set(0, top - dp(1), view.getWidth(), bottom + dp(1));
                fragment.setParentGlass(tabsCapturePosition, onFragmentGlassCaptured);
            }
        }
    }

    private void blur3_invalidateBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || fragmentView == null) {
            return;
        }

        final int width = fragmentView.getMeasuredWidth();
        final int height = fragmentView.getMeasuredHeight();

        blur3_updateFragmentsGlass();
        final GlassSourceRenderNode source = getActiveTabSource();
        if (source != null) {
            source.setSize(width, height);
            source.updateDisplayListIfNeeded();
        }
    }

    private void blur3_updateFadeColors() {
        iBlur3SourceColor.setColor(getEstBackgroundColor());
        if (fadeView != null) {
            fadeView.invalidate();
        }
    }

    private void blur3_updateColors() {
        blur3_updateFadeColors();
        if (tabsViewBackground != null) {
            tabsViewBackground.updateColors();
        }
        blur3_invalidateBlur();
        if (fadeView != null) {
            fadeView.invalidate();
        }
        if (tabsView != null) {
            tabsView.invalidate();
        }
        for (GlassTabView tabView : tabViewsById.values()) {
            tabView.updateColorsLottie();
        }
    }

    private boolean isTextFreeMode() {
        return homeLayoutSnapshot != null ? !homeLayoutSnapshot.getShowLabels() : HomeLayoutConfig.isTextFreeMode();
    }

    @Override
    public EdgeToEdgeSupportMode getEdgeToEdgeSupportMode() {
        return EdgeToEdgeSupportMode.FULL;
    }

    @Override
    public void onThemeColorsChanged() {
        try {
            super.onThemeColorsChanged();
            blur3_updateColors();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhite);
    }
}
