package tw.nekomimi.nekogram.settings.cell;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ProxyDrawable;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.MainTabsLayout;
import org.telegram.tlgen.*;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import tw.nekomimi.nekogram.NekoConfig;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.HomeBottomBarAlignment;
import xyz.nextalone.nagram.helper.HomeBottomBarItemId;
import xyz.nextalone.nagram.helper.HomeLayoutConfig;
import xyz.nextalone.nagram.helper.HomeTopDownloadMode;

@SuppressLint("ViewConstructor")
public class HomeLayoutPreviewCell extends LinearLayout implements NotificationCenter.NotificationCenterDelegate {

    public interface OnBottomItemMovedListener {
        void onBottomItemMoved(HomeBottomBarItemId itemId, int targetVisibleIndex);
    }

    private final int currentAccount;
    private final Theme.ResourcesProvider resourcesProvider;
    private final TextView topSectionLabel;
    private final ActionBar actionBar;
    private final ActionBarMenuItem searchItem;
    private final ActionBarMenuItem passcodeItem;
    private final ActionBarMenuItem proxyItem;
    private final ProxyDrawable proxyDrawable;
    private final ActionBarMenuItem downloadsItem;
    private final ActionBarMenuItem optionsItem;
    private final GradientDrawable topCardBackground;
    private final TextView pullSearchBanner;
    private final GradientDrawable pullSearchBackground;

    private final TextView bottomSectionLabel;
    private final FrameLayout bottomPreviewHost;
    private final MainTabsLayout tabsPreview;
    private final GradientDrawable tabsCapsuleBackground;
    private final TextView emptyBottomView;
    private final GradientDrawable emptyBottomBackground;

    private final EnumMap<HomeBottomBarItemId, GlassTabView> previewTabs = new EnumMap<>(HomeBottomBarItemId.class);
    private final ArrayList<HomeBottomBarItemId> currentVisibleItems = new ArrayList<>();
    private final ArrayList<HomeBottomBarItemId> attachedOrder = new ArrayList<>();

    private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable statusDrawable;
    private Drawable premiumStar;
    private Drawable currentStatusDrawable;

    private OnBottomItemMovedListener movedListener;
    private HomeLayoutConfig.Snapshot lastSnapshot;
    private boolean newsAvailable;
    private boolean callsTabShown;

    private final int touchSlop;
    private HomeBottomBarItemId draggingItem;
    private GlassTabView draggingView;
    private float dragStartX;
    private boolean isDragging;

    public HomeLayoutPreviewCell(Context context, int currentAccount, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.currentAccount = currentAccount;
        this.resourcesProvider = resourcesProvider;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        setOrientation(VERTICAL);
        setWillNotDraw(false);
        setPadding(dp(14), dp(12), dp(14), dp(12));

        topSectionLabel = new TextView(context);
        topSectionLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        topSectionLabel.setText(LocaleController.getString(R.string.HomeLayoutTopBar));
        addView(topSectionLabel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 4, 0, 4, 6));

        statusDrawable = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(null, dp(26));
        statusDrawable.center = true;

        actionBar = new ActionBar(context, resourcesProvider);
        actionBar.setOccupyStatusBar(false);
        actionBar.setSupportsHolidayImage(true);
        actionBar.setUseContainerForTitles();

        ActionBarMenu menu = actionBar.createMenu();
        searchItem = menu.addItem(0, R.drawable.outline_header_search);
        passcodeItem = menu.addItem(1, R.drawable.outline_header_lock_24);
        proxyDrawable = new ProxyDrawable(context);
        proxyItem = menu.addItem(2, proxyDrawable);
        downloadsItem = menu.addItem(3, R.drawable.msg_download);
        optionsItem = menu.addItem(4, R.drawable.ic_ab_other);

        topCardBackground = new GradientDrawable();
        topCardBackground.setCornerRadius(dp(16));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            actionBar.setClipToOutline(true);
        }
        actionBar.setBackground(topCardBackground);
        addView(actionBar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 56, 0, 0, 0, 8));

        pullSearchBackground = new GradientDrawable();
        pullSearchBackground.setCornerRadius(dp(18));
        pullSearchBanner = new TextView(context);
        pullSearchBanner.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        pullSearchBanner.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        pullSearchBanner.setMinHeight(dp(34));
        pullSearchBanner.setPadding(dp(14), dp(7), dp(14), dp(7));
        pullSearchBanner.setBackground(pullSearchBackground);
        addView(pullSearchBanner, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        bottomSectionLabel = new TextView(context);
        bottomSectionLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        bottomSectionLabel.setText(LocaleController.getString(R.string.HomeLayoutBottomBarPreviewHint));
        addView(bottomSectionLabel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 4, 0, 4, 6));

        bottomPreviewHost = new FrameLayout(context) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                return handleDragTouch(ev, true);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                return handleDragTouch(ev, false);
            }
        };
        bottomPreviewHost.setClipChildren(false);
        bottomPreviewHost.setClipToPadding(false);

        tabsCapsuleBackground = new GradientDrawable();
        tabsPreview = new MainTabsLayout(context, resourcesProvider) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                return false;
            }
        };
        tabsPreview.setClipChildren(false);
        tabsPreview.setBackground(tabsCapsuleBackground);

        previewTabs.put(HomeBottomBarItemId.CHATS, GlassTabView.createMainTab(context, resourcesProvider, GlassTabView.TabAnimation.CHATS, R.string.MainTabsChats));
        previewTabs.put(HomeBottomBarItemId.NEWS, GlassTabView.createMainTab(context, resourcesProvider, GlassTabView.TabAnimation.NEWS, R.string.NewsTitle));
        previewTabs.put(HomeBottomBarItemId.CONTACTS, GlassTabView.createMainTab(context, resourcesProvider, GlassTabView.TabAnimation.CONTACTS, R.string.MainTabsContacts));
        previewTabs.put(HomeBottomBarItemId.SETTINGS, GlassTabView.createMainTab(context, resourcesProvider, GlassTabView.TabAnimation.SETTINGS, R.string.Settings));
        previewTabs.put(HomeBottomBarItemId.CALLS, GlassTabView.createMainTab(context, resourcesProvider, GlassTabView.TabAnimation.CALLS, R.string.MainTabsCalls));
        previewTabs.put(HomeBottomBarItemId.PROFILE, GlassTabView.createAvatar(context, resourcesProvider, currentAccount, R.string.MainTabsProfile));

        for (GlassTabView tab : previewTabs.values()) {
            tab.setClickable(false);
            tab.setFocusable(false);
        }

        bottomPreviewHost.addView(tabsPreview, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, DialogsActivity.MAIN_TABS_HEIGHT + 16, Gravity.CENTER));

        emptyBottomBackground = new GradientDrawable();
        emptyBottomBackground.setCornerRadius(dp(16));
        emptyBottomView = new TextView(context);
        emptyBottomView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        emptyBottomView.setGravity(Gravity.CENTER);
        emptyBottomView.setText(LocaleController.getString(R.string.HomeLayoutEmptyBottom));
        emptyBottomView.setBackground(emptyBottomBackground);
        emptyBottomView.setVisibility(GONE);
        bottomPreviewHost.addView(emptyBottomView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 56, Gravity.CENTER));

        addView(bottomPreviewHost, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 76));

        updateColors();
    }

    public void setOnBottomItemMovedListener(OnBottomItemMovedListener listener) {
        this.movedListener = listener;
    }

    public void updatePreview(HomeLayoutConfig.Snapshot snapshot, boolean newsAvailable, boolean callsTabShown) {
        this.lastSnapshot = snapshot;
        this.newsAvailable = newsAvailable;
        this.callsTabShown = callsTabShown;

        if (NekoConfig.newYear.Bool()) {
            if (Theme.dialogs_holidayDrawable == null && getContext() != null) {
                Theme.dialogs_holidayDrawable = ContextCompat.getDrawable(getContext(), R.drawable.newyear);
            }
        } else if (Theme.getEventType() != 0) {
            Theme.dialogs_holidayDrawable = null;
        }

        updateTitle(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            actionBar.setElevation(NekoConfig.disableAppBarShadow.Bool() ? 0f : dp(2));
        }

        searchItem.setVisibility(snapshot.getTopSearchButtonVisible() ? VISIBLE : GONE);
        passcodeItem.setVisibility(snapshot.getTopPasscodeButtonVisible() && !SharedConfig.passcodeHash.isEmpty() ? VISIBLE : GONE);
        proxyItem.setVisibility(snapshot.getTopProxyButtonVisible() ? VISIBLE : GONE);
        final SharedPreferences mainPrefs = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        final boolean proxyEnabled = mainPrefs.getBoolean("proxy_enabled", false);
        proxyDrawable.setConnected(proxyEnabled, proxyEnabled, false);

        final HomeTopDownloadMode downloadMode = snapshot.getTopDownloadMode();
        downloadsItem.setVisibility(downloadMode == HomeTopDownloadMode.ALWAYS ? VISIBLE : GONE);
        optionsItem.setVisibility(snapshot.getTopMoreButtonVisible() ? VISIBLE : GONE);

        pullSearchBanner.setText(LocaleController.getString(
                snapshot.getTopPullDownSearchVisible()
                        ? R.string.HomeLayoutTopSearchHintVisible
                        : R.string.HomeLayoutTopSearchHintHidden
        ));
        pullSearchBanner.setAlpha(snapshot.getTopPullDownSearchVisible() ? 1.0f : 0.45f);

        updateBottomTabsPreview(snapshot, newsAvailable, callsTabShown);

        actionBar.invalidate();
        invalidate();
    }

    private void updateBottomTabsPreview(HomeLayoutConfig.Snapshot snapshot, boolean newsAvailable, boolean callsTabShown) {
        final List<HomeBottomBarItemId> visible = snapshot.effectiveVisibleItems(newsAvailable, callsTabShown);
        currentVisibleItems.clear();
        currentVisibleItems.addAll(visible);

        if (visible.isEmpty()) {
            tabsPreview.setVisibility(GONE);
            emptyBottomView.setVisibility(VISIBLE);
            return;
        }

        emptyBottomView.setVisibility(GONE);
        tabsPreview.setVisibility(VISIBLE);

        final List<HomeBottomBarItemId> desiredOrder = snapshot.getBottomOrder();
        if (!attachedOrder.equals(desiredOrder)) {
            tabsPreview.removeAllViews();
            attachedOrder.clear();
            for (HomeBottomBarItemId itemId : desiredOrder) {
                final GlassTabView tab = previewTabs.get(itemId);
                if (tab != null) {
                    tabsPreview.addView(tab);
                    attachedOrder.add(itemId);
                }
            }
        }

        final boolean showLabels = snapshot.getShowLabels();
        for (HomeBottomBarItemId itemId : desiredOrder) {
            final GlassTabView tab = previewTabs.get(itemId);
            if (tab != null) {
                tab.setShowLabel(showLabels);
                tab.setSelected(itemId == HomeBottomBarItemId.CHATS, false);
                tabsPreview.setViewVisible(tab, visible.contains(itemId), false);
            }
        }

        final int tabHeight = showLabels ? DialogsActivity.MAIN_TABS_HEIGHT : 36;
        final int pad = showLabels ? 6 : 4;
        final int totalHeight = tabHeight + pad * 2;
        tabsPreview.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        tabsPreview.setMaxWidth(dp(328));
        tabsPreview.setWidthFillRatio(snapshot.getWidthFillRatio());
        tabsCapsuleBackground.setCornerRadius(dp(totalHeight / 2f));

        final int horizontalGravity;
        if (snapshot.getWidthFillRatio() >= 100) {
            horizontalGravity = Gravity.CENTER_HORIZONTAL;
        } else {
            final HomeBottomBarAlignment alignment = snapshot.getAlignment();
            if (alignment == HomeBottomBarAlignment.LEFT) {
                horizontalGravity = Gravity.LEFT;
            } else if (alignment == HomeBottomBarAlignment.RIGHT) {
                horizontalGravity = Gravity.RIGHT;
            } else {
                horizontalGravity = Gravity.CENTER_HORIZONTAL;
            }
        }
        tabsPreview.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, totalHeight, Gravity.CENTER_VERTICAL | horizontalGravity));
        tabsPreview.requestLayout();
    }

    private boolean handleDragTouch(MotionEvent ev, boolean fromIntercept) {
        if (currentVisibleItems.size() <= 1 || tabsPreview.getVisibility() != VISIBLE) {
            return false;
        }
        final int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                final HomeBottomBarItemId hit = findItemAt(ev.getX(), ev.getY());
                draggingItem = hit;
                draggingView = hit != null ? previewTabs.get(hit) : null;
                dragStartX = ev.getX();
                isDragging = false;
                return !fromIntercept && hit != null;
            }
            case MotionEvent.ACTION_MOVE: {
                if (draggingItem == null || draggingView == null) {
                    return false;
                }
                final float dx = ev.getX() - dragStartX;
                if (!isDragging && Math.abs(dx) > touchSlop) {
                    isDragging = true;
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    draggingView.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
                    draggingView.setElevation(dp(4));
                }
                if (isDragging) {
                    draggingView.setTranslationX(dx);
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (draggingView != null) {
                    final HomeBottomBarItemId movedItem = draggingItem;
                    final boolean commit = action == MotionEvent.ACTION_UP && isDragging && movedItem != null;
                    final float dropX = ev.getX();

                    draggingView.animate().scaleX(1f).scaleY(1f).translationX(0f).setDuration(120).start();
                    draggingView.setElevation(0f);
                    draggingItem = null;
                    draggingView = null;
                    isDragging = false;

                    if (commit && movedListener != null) {
                        final int targetIndex = findDropVisibleIndex(dropX, movedItem);
                        movedListener.onBottomItemMoved(movedItem, targetIndex);
                    }
                    return commit;
                }
                draggingItem = null;
                isDragging = false;
                return false;
            }
        }
        return false;
    }

    private HomeBottomBarItemId findItemAt(float hostX, float hostY) {
        final float localX = hostX - tabsPreview.getLeft();
        final float localY = hostY - tabsPreview.getTop();
        for (HomeBottomBarItemId itemId : currentVisibleItems) {
            final GlassTabView tab = previewTabs.get(itemId);
            if (tab == null || tab.getVisibility() != VISIBLE) continue;
            if (localX >= tab.getLeft() - dp(4) && localX <= tab.getRight() + dp(4)
                    && localY >= tab.getTop() - dp(4) && localY <= tab.getBottom() + dp(4)) {
                return itemId;
            }
        }
        return null;
    }

    private int findDropVisibleIndex(float hostX, HomeBottomBarItemId movedItem) {
        final float localX = hostX - tabsPreview.getLeft();
        final ArrayList<HomeBottomBarItemId> others = new ArrayList<>();
        for (HomeBottomBarItemId id : currentVisibleItems) {
            if (id != movedItem) {
                others.add(id);
            }
        }
        for (int i = 0; i < others.size(); i++) {
            final GlassTabView tab = previewTabs.get(others.get(i));
            if (tab == null) continue;
            final float centerX = (tab.getLeft() + tab.getRight()) * 0.5f;
            if (localX < centerX) {
                return i;
            }
        }
        return others.size();
    }

    public void updateColors() {
        final int bg = Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
        final int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        final int secondaryColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
        final int cardColor = Theme.blendOver(bg, Theme.multAlpha(textColor, 0.06f));
        final int strokeColor = Theme.blendOver(bg, Theme.multAlpha(textColor, 0.12f));

        topSectionLabel.setTextColor(secondaryColor);
        bottomSectionLabel.setTextColor(secondaryColor);

        topCardBackground.setColor(cardColor);
        topCardBackground.setStroke(dp(1), strokeColor);

        pullSearchBackground.setColor(cardColor);
        pullSearchBackground.setStroke(dp(1), strokeColor);
        pullSearchBanner.setTextColor(secondaryColor);

        tabsCapsuleBackground.setColor(cardColor);
        tabsCapsuleBackground.setStroke(dp(1), strokeColor);

        emptyBottomBackground.setColor(cardColor);
        emptyBottomBackground.setStroke(dp(1), strokeColor);
        emptyBottomView.setTextColor(secondaryColor);

        actionBar.setItemsColor(textColor, false);
        actionBar.setTitleColor(textColor);
        for (GlassTabView tab : previewTabs.values()) {
            tab.updateColorsLottie();
        }
        if (premiumStar != null) {
            premiumStar.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider), PorterDuff.Mode.MULTIPLY));
        }
        statusDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
        updateTitle(false);
    }

    private void updateTitle(boolean animated) {
        updateStatus(animated);
        String title = NaConfig.INSTANCE.getCustomTitle().String();
        if (NaConfig.INSTANCE.getCustomTitleUserName().Bool()) {
            TLGen_User self = UserConfig.getInstance(currentAccount).getCurrentUser();
            if (self != null && self.first_name != null) {
                title = self.first_name;
            }
        }
        if (title.equals(LocaleController.getString(R.string.NekoX)) && !NaConfig.INSTANCE.getUseSystemFontInTitle().Bool()) {
            Drawable logoDrawable = ContextCompat.getDrawable(getContext(), R.drawable.nagram_logo_2);
            if (logoDrawable != null) {
                logoDrawable = logoDrawable.mutate();
                logoDrawable.setBounds(0, dp(2), logoDrawable.getIntrinsicWidth(), dp(2) + logoDrawable.getIntrinsicHeight());
                logoDrawable.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_telegram_color_dialogsLogo, resourcesProvider), PorterDuff.Mode.MULTIPLY));
                SpannableStringBuilder ssb = new SpannableStringBuilder(title);
                ssb.setSpan(new ImageSpan(logoDrawable), 0, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                actionBar.setTitle(ssb, currentStatusDrawable);
                return;
            }
        }
        actionBar.setTitle(title, currentStatusDrawable);
    }

    private void updateStatus(boolean animated) {
        TLGen_User currentUser = UserConfig.getInstance(currentAccount).getCurrentUser();
        currentStatusDrawable = null;
        if (currentUser != null) {
            Long emojiStatusDocumentId = UserObject.getEmojiStatusDocumentId(currentUser);
            if (emojiStatusDocumentId != null) {
                final boolean isCollectible = currentUser.emoji_status instanceof TLRPC.TL_emojiStatusCollectible;
                statusDrawable.set(emojiStatusDocumentId, animated);
                statusDrawable.setParticles(isCollectible, animated);
                statusDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
                currentStatusDrawable = statusDrawable;
            } else if (currentUser.premium || MessagesController.getInstance(currentAccount).isPremiumUser(currentUser)) {
                if (premiumStar == null) {
                    Drawable star = ContextCompat.getDrawable(getContext(), R.drawable.msg_premium_liststar);
                    if (star != null) {
                        star = star.mutate();
                        premiumStar = new AnimatedEmojiDrawable.WrapSizeDrawable(star, dp(18), dp(18)) {
                            @Override
                            public void draw(@NonNull Canvas canvas) {
                                canvas.save();
                                canvas.translate(0f, dp(1));
                                super.draw(canvas);
                                canvas.restore();
                            }
                        };
                    }
                }
                if (premiumStar != null) {
                    premiumStar.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider), PorterDuff.Mode.MULTIPLY));
                }
                statusDrawable.set(premiumStar, animated);
                statusDrawable.setParticles(false, animated);
                statusDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
                currentStatusDrawable = statusDrawable;
            } else {
                statusDrawable.set((Drawable) null, animated);
                statusDrawable.setParticles(false, animated);
            }
        } else {
            statusDrawable.set((Drawable) null, animated);
            statusDrawable.setParticles(false, animated);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        statusDrawable.attach();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.didSetNewTheme);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        statusDrawable.detach();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didSetNewTheme);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.didSetNewTheme) {
            updateColors();
            if (lastSnapshot != null) {
                updatePreview(lastSnapshot, newsAvailable, callsTabShown);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
    }
}
