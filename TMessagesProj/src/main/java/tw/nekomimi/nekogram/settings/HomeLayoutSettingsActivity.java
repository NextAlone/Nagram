package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static tw.nekomimi.nekogram.settings.NekoChatSettingsActivity.showConfigMenuAlert;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SeekBarView;

import java.util.ArrayList;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextCheck;
import tw.nekomimi.nekogram.settings.cell.HomeBottomBarChipsCell;
import tw.nekomimi.nekogram.settings.cell.HomeLayoutPreviewCell;
import tw.nekomimi.nekogram.ui.PopupBuilder;
import tw.nekomimi.nekogram.utils.AlertUtil;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.HomeBottomBarAlignment;
import xyz.nextalone.nagram.helper.HomeBottomBarItemId;
import xyz.nextalone.nagram.helper.HomeLayoutConfig;
import xyz.nextalone.nagram.helper.HomeTopDownloadMode;

public class HomeLayoutSettingsActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    private static final int TYPE_PREVIEW = 100;
    private static final int TYPE_CHIPS = 101;
    private static final int TYPE_WIDTH_SLIDER = 102;

    private int previewRow;
    private int previewShadowRow;

    private int topHeaderRow;
    private int customTitleRow;
    private int customTitleUserNameRow;
    private int useSystemFontInTitleRow;
    private int topPullDownSearchRow;
    private int topSearchButtonRow;
    private int topPasscodeButtonRow;
    private int topDownloadModeRow;
    private int topProxyButtonRow;
    private int topMoreButtonRow;
    private int customDialogsMenuRow;
    private int actionBarDecorationRow;
    private int newYearRow;
    private int appBarShadowRow;
    private int disableDialogsFloatingButtonRow;
    private int topShadowRow;

    private int bottomHeaderRow;
    private int bottomChipsRow;
    private int bottomShowLabelsRow;
    private int bottomWidthSliderRow;
    private int bottomAlignmentRow;
    private int hideTabBarPermissionWarningsRow;
    private int showRecentChatsOnTabLongPressRow;
    private int sidebarSettingsActivityRow;
    private int bottomShadowRow;

    private int resetRow;
    private int footerInfoRow;

    private HomeLayoutConfig.Snapshot snapshot;
    private boolean newsAvailable;
    private boolean callsTabShown;
    private boolean isDraggingWidthSlider;

    @Override
    public boolean onFragmentCreate() {
        refreshState();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.homeLayoutUpdated);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.appConfigUpdated);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.callTabsVisibleToggled);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.homeLayoutUpdated);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.appConfigUpdated);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.callTabsVisibleToggled);
    }

    private void refreshState() {
        snapshot = HomeLayoutConfig.load();
        newsAvailable = getMessagesController().newsFeedAllowed();
        callsTabShown = getMessagesController().callsTabShown();
    }

    @SuppressLint("NotifyDataSetChanged")
    private void reloadUi() {
        refreshState();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.homeLayoutUpdated
                || id == NotificationCenter.appConfigUpdated
                || id == NotificationCenter.currentUserPremiumStatusChanged
                || id == NotificationCenter.callTabsVisibleToggled) {
            if (isDraggingWidthSlider && id == NotificationCenter.homeLayoutUpdated) {
                refreshState();
                if (listAdapter != null) {
                    listAdapter.notifyItemChanged(previewRow);
                    listAdapter.notifyItemChanged(bottomAlignmentRow);
                }
                return;
            }
            reloadUi();
        }
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.HomeLayout);
    }

    @Override
    protected String getKey() {
        return "home_layout";
    }

    public java.util.HashMap<Integer, String> getSearchRowMap() {
        updateRows();
        return rowMapReverse;
    }

    @Override
    protected void updateRows() {
        super.updateRows();

        previewRow = addRow();
        previewShadowRow = addRow();

        topHeaderRow = addRow();
        customTitleRow = addRow(NaConfig.INSTANCE.getCustomTitle().getKey());
        customTitleUserNameRow = addRow(NaConfig.INSTANCE.getCustomTitleUserName().getKey());
        useSystemFontInTitleRow = addRow(NaConfig.INSTANCE.getUseSystemFontInTitle().getKey());
        topPullDownSearchRow = addRow("HomeLayoutTopSearch", NekoConfig.disablePullDownSearch.getKey());
        topSearchButtonRow = addRow("HomeLayoutTopSearchButton", NaConfig.INSTANCE.getHomeTopSearchButtonVisible().getKey());
        topPasscodeButtonRow = addRow("HomeLayoutTopPasscodeButton", NaConfig.INSTANCE.getHomeTopPasscodeButtonVisible().getKey());
        topDownloadModeRow = addRow("HomeLayoutDownloadButton", NaConfig.INSTANCE.getHomeTopDownloadButtonMode().getKey(), NaConfig.INSTANCE.getAlwaysShowDownloadIcon().getKey());
        topProxyButtonRow = addRow("HomeLayoutTopProxyButton", NaConfig.INSTANCE.getHomeTopProxyButtonVisible().getKey());
        topMoreButtonRow = addRow("HomeLayoutTopMoreButton", NaConfig.INSTANCE.getHomeTopMoreButtonVisible().getKey());
        customDialogsMenuRow = addRow(NaConfig.INSTANCE.getCustomDialogsMenu().getKey());
        actionBarDecorationRow = addRow(NekoConfig.actionBarDecoration.getKey());
        newYearRow = addRow(NekoConfig.newYear.getKey());
        appBarShadowRow = addRow(NekoConfig.disableAppBarShadow.getKey());
        disableDialogsFloatingButtonRow = addRow(NaConfig.INSTANCE.getDisableDialogsFloatingButton().getKey());
        topShadowRow = addRow();

        bottomHeaderRow = addRow();
        bottomChipsRow = addRow("HomeLayoutBottomVisibility", NaConfig.INSTANCE.getMainTabsStyle().getKey());
        bottomShowLabelsRow = addRow("HomeLayoutShowLabels", NaConfig.INSTANCE.getHomeBottomBarShowLabels().getKey());
        bottomWidthSliderRow = addRow("HomeLayoutButtonWidth", NaConfig.INSTANCE.getHomeBottomBarWidthRatio().getKey());
        bottomAlignmentRow = addRow("HomeLayoutAlignment", NaConfig.INSTANCE.getHomeBottomBarAlignment().getKey());
        hideTabBarPermissionWarningsRow = addRow(NaConfig.INSTANCE.getHideTabBarPermissionWarnings().getKey());
        showRecentChatsOnTabLongPressRow = addRow(NaConfig.INSTANCE.getShowRecentChatsOnTabLongPress().getKey());
        sidebarSettingsActivityRow = addRow(NaConfig.INSTANCE.getSidebarSettingsActivity().getKey());
        bottomShadowRow = addRow();

        resetRow = addRow("HomeLayoutReset");
        footerInfoRow = addRow();
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (getParentActivity() == null) {
            return;
        }
        if (position == customTitleRow) {
            if (NaConfig.INSTANCE.getCustomTitleUserName().Bool()) {
                return;
            }
            showCustomTitleInputDialog();
        } else if (position == customTitleUserNameRow) {
            NaConfig.INSTANCE.getCustomTitleUserName().toggleConfigBool();
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == useSystemFontInTitleRow) {
            NaConfig.INSTANCE.getUseSystemFontInTitle().toggleConfigBool();
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == topPullDownSearchRow) {
            HomeLayoutConfig.setTopPullDownSearchVisible(!snapshot.getTopPullDownSearchVisible(), currentAccount);
        } else if (position == topSearchButtonRow) {
            HomeLayoutConfig.setTopSearchButtonVisible(!snapshot.getTopSearchButtonVisible(), currentAccount);
        } else if (position == topPasscodeButtonRow) {
            HomeLayoutConfig.setTopPasscodeButtonVisible(!snapshot.getTopPasscodeButtonVisible(), currentAccount);
        } else if (position == topDownloadModeRow) {
            showDownloadModePopup(view);
        } else if (position == topProxyButtonRow) {
            HomeLayoutConfig.setTopProxyButtonVisible(!snapshot.getTopProxyButtonVisible(), currentAccount);
        } else if (position == topMoreButtonRow) {
            final boolean nextVisible = !snapshot.getTopMoreButtonVisible();
            if (!nextVisible && !snapshot.hasSettingsInBottomBar(newsAvailable, callsTabShown) && !NaConfig.INSTANCE.getSidebarSettingsActivity().Bool()) {
                confirmHideLastSettingsEntry(() -> HomeLayoutConfig.setTopMoreButtonVisible(false, currentAccount));
                return;
            }
            HomeLayoutConfig.setTopMoreButtonVisible(nextVisible, currentAccount);
        } else if (position == customDialogsMenuRow) {
            showDialog(showConfigMenuAlert(getParentActivity(), NaConfig.INSTANCE.getCustomDialogsMenu().getKey(), new ArrayList<>() {{
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuTheme()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getShowRecentChatsInSidebar()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuNewGroup()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuNewMessage()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuSavedMessages()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuMyProfile()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuSettings()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuProxy()));
                add(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomDialogsMenuAccount()));
            }}));
        } else if (position == actionBarDecorationRow) {
            showActionBarDecorationPopup(view);
        } else if (position == newYearRow) {
            NekoConfig.newYear.toggleConfigBool();
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == appBarShadowRow) {
            boolean newValue = NekoConfig.disableAppBarShadow.toggleConfigBool();
            if (parentLayout != null && parentLayout.getParentActivity() != null) {
                ActionBarLayout.headerShadowDrawable = newValue ? null : parentLayout.getParentActivity().getResources().getDrawable(R.drawable.header_shadow).mutate();
                parentLayout.rebuildFragments(INavigationLayout.REBUILD_FLAG_REBUILD_LAST | INavigationLayout.REBUILD_FLAG_REBUILD_ONLY_LAST);
            }
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == disableDialogsFloatingButtonRow) {
            NaConfig.INSTANCE.getDisableDialogsFloatingButton().toggleConfigBool();
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == bottomShowLabelsRow) {
            HomeLayoutConfig.setShowLabels(!snapshot.getShowLabels(), currentAccount);
        } else if (position == bottomAlignmentRow) {
            if (snapshot.getWidthFillRatio() >= 100) {
                return;
            }
            showAlignmentPopup(view);
        } else if (position == hideTabBarPermissionWarningsRow) {
            NaConfig.INSTANCE.getHideTabBarPermissionWarnings().toggleConfigBool();
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.contactsPermissionBadgeCheck);
            reloadUi();
        } else if (position == showRecentChatsOnTabLongPressRow) {
            NaConfig.INSTANCE.getShowRecentChatsOnTabLongPress().toggleConfigBool();
            reloadUi();
        } else if (position == sidebarSettingsActivityRow) {
            final boolean nextEnabled = !NaConfig.INSTANCE.getSidebarSettingsActivity().Bool();
            if (!nextEnabled && !snapshot.hasSettingsInBottomBar(newsAvailable, callsTabShown) && !snapshot.getTopMoreButtonVisible()) {
                confirmHideLastSettingsEntry(() -> {
                    NaConfig.INSTANCE.getSidebarSettingsActivity().setConfigBool(false);
                    HomeLayoutConfig.notifyLayoutUpdated();
                });
                return;
            }
            NaConfig.INSTANCE.getSidebarSettingsActivity().setConfigBool(nextEnabled);
            HomeLayoutConfig.notifyLayoutUpdated();
        } else if (position == resetRow) {
            AlertUtil.showConfirm(
                    getParentActivity(),
                    LocaleController.getString(R.string.HomeLayoutResetConfirm),
                    R.drawable.msg_reset,
                    LocaleController.getString(R.string.Reset),
                    true,
                    () -> {
                        boolean wasShadowDisabled = NekoConfig.disableAppBarShadow.Bool();
                        HomeLayoutConfig.resetAll(currentAccount);
                        if (wasShadowDisabled && parentLayout != null && parentLayout.getParentActivity() != null) {
                            ActionBarLayout.headerShadowDrawable = parentLayout.getParentActivity().getResources().getDrawable(R.drawable.header_shadow).mutate();
                            parentLayout.rebuildFragments(INavigationLayout.REBUILD_FLAG_REBUILD_LAST | INavigationLayout.REBUILD_FLAG_REBUILD_ONLY_LAST);
                        }
                    }
            );
        }
    }

    private void confirmHideLastSettingsEntry(Runnable onConfirm) {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.HomeLayoutHideSettingsWarningTitle));
        builder.setMessage(LocaleController.getString(R.string.HomeLayoutHideSettingsWarningText));
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> onConfirm.run());
        showDialog(builder.create());
    }

    private void showCustomTitleInputDialog() {
        Context context = getParentActivity();
        if (context == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.CustomTitle));
        LinearLayout ll = new LinearLayout(context);
        ll.setOrientation(LinearLayout.VERTICAL);

        final EditTextBoldCursor editText = new EditTextBoldCursor(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(64), MeasureSpec.EXACTLY));
            }
        };
        editText.setTextSize(18);
        editText.setText(NaConfig.INSTANCE.getCustomTitle().String());
        editText.setHint(LocaleController.getString(R.string.CustomTitleHint));
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
        editText.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, getResourceProvider()));
        editText.setHeaderHintColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, getResourceProvider()));
        editText.setSingleLine(true);
        editText.setFocusable(true);
        editText.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, getResourceProvider()),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, getResourceProvider()),
                Theme.getColor(Theme.key_text_RedRegular, getResourceProvider())
        );
        editText.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        editText.setBackground(null);
        editText.requestFocus();
        editText.setPadding(0, 0, 0, 0);
        ll.addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 0, 24, 0, 24, 0));

        builder.setView(ll);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            String input = editText.getText().toString();
            String value = input.isEmpty() ? (String) NaConfig.INSTANCE.getCustomTitle().defaultValue : input;
            NaConfig.INSTANCE.getCustomTitle().setConfigString(value);
            HomeLayoutConfig.notifyLayoutUpdated();
        });
        AlertDialog dialog = builder.create();
        showDialog(dialog);
        AndroidUtilities.runOnUIThread(() -> {
            editText.requestFocus();
            AndroidUtilities.showKeyboard(editText);
        }, 120);
    }

    private void showDownloadModePopup(View anchor) {
        final HomeTopDownloadMode[] modes = new HomeTopDownloadMode[]{
                HomeTopDownloadMode.AUTO,
                HomeTopDownloadMode.ALWAYS,
                HomeTopDownloadMode.HIDDEN
        };
        final String[] labels = new String[]{
                LocaleController.getString(R.string.HomeLayoutDownloadModeAuto),
                LocaleController.getString(R.string.HomeLayoutDownloadModeAlways),
                LocaleController.getString(R.string.HomeLayoutDownloadModeHidden)
        };
        PopupBuilder builder = new PopupBuilder(anchor);
        builder.setItems(labels, (index, text) -> {
            HomeLayoutConfig.setTopDownloadMode(modes[index], currentAccount);
            return kotlin.Unit.INSTANCE;
        });
        builder.show();
    }

    private void showAlignmentPopup(View anchor) {
        final HomeBottomBarAlignment[] alignments = new HomeBottomBarAlignment[]{
                HomeBottomBarAlignment.LEFT,
                HomeBottomBarAlignment.CENTER,
                HomeBottomBarAlignment.RIGHT
        };
        final String[] labels = new String[]{
                LocaleController.getString(R.string.HomeLayoutAlignmentLeft),
                LocaleController.getString(R.string.HomeLayoutAlignmentCenter),
                LocaleController.getString(R.string.HomeLayoutAlignmentRight)
        };
        PopupBuilder builder = new PopupBuilder(anchor);
        builder.setItems(labels, (index, text) -> {
            HomeLayoutConfig.setAlignment(alignments[index], currentAccount);
            return kotlin.Unit.INSTANCE;
        });
        builder.show();
    }

    private void showActionBarDecorationPopup(View anchor) {
        final String[] labels = new String[]{
                LocaleController.getString(R.string.DependsOnDate),
                LocaleController.getString(R.string.Snowflakes),
                LocaleController.getString(R.string.Fireworks),
                LocaleController.getString(R.string.DecorationNone)
        };
        PopupBuilder builder = new PopupBuilder(anchor);
        builder.setItems(labels, (index, text) -> {
            NekoConfig.actionBarDecoration.setConfigInt(index);
            HomeLayoutConfig.notifyLayoutUpdated();
            return kotlin.Unit.INSTANCE;
        });
        builder.show();
    }

    private String getDownloadModeLabel(HomeTopDownloadMode mode) {
        switch (mode) {
            case ALWAYS:
                return LocaleController.getString(R.string.HomeLayoutDownloadModeAlways);
            case HIDDEN:
                return LocaleController.getString(R.string.HomeLayoutDownloadModeHidden);
            case AUTO:
            default:
                return LocaleController.getString(R.string.HomeLayoutDownloadModeAuto);
        }
    }

    private String getAlignmentLabel(HomeBottomBarAlignment alignment) {
        switch (alignment) {
            case LEFT:
                return LocaleController.getString(R.string.HomeLayoutAlignmentLeft);
            case RIGHT:
                return LocaleController.getString(R.string.HomeLayoutAlignmentRight);
            case CENTER:
            default:
                return LocaleController.getString(R.string.HomeLayoutAlignmentCenter);
        }
    }

    private String getActionBarDecorationLabel(int value) {
        switch (value) {
            case 1:
                return LocaleController.getString(R.string.Snowflakes);
            case 2:
                return LocaleController.getString(R.string.Fireworks);
            case 3:
                return LocaleController.getString(R.string.DecorationNone);
            case 0:
            default:
                return LocaleController.getString(R.string.DependsOnDate);
        }
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    private class BottomBarWidthSeekBarCell extends FrameLayout {
        private final SeekBarView seekBar;
        private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint valuePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private boolean needDivider;

        BottomBarWidthSeekBarCell(Context context) {
            super(context);
            setWillNotDraw(false);
            titlePaint.setTextSize(dp(15));
            valuePaint.setTextSize(dp(14));

            seekBar = new SeekBarView(context, getResourceProvider());
            seekBar.setReportChanges(true);
            seekBar.setDelegate(new SeekBarView.SeekBarViewDelegate() {
                @Override
                public void onSeekBarDrag(boolean stop, float progress) {
                    int ratio = Math.round(progress * 100f);
                    if (ratio != snapshot.getWidthFillRatio()) {
                        snapshot = HomeLayoutConfig.setWidthFillRatio(ratio, currentAccount);
                        invalidate();
                    }
                }

                @Override
                public void onSeekBarPressed(boolean pressed) {
                    isDraggingWidthSlider = pressed;
                    if (!pressed) {
                        reloadUi();
                    }
                }
            });
            addView(seekBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 38, Gravity.LEFT | Gravity.TOP, 12, 26, 56, 6));
        }

        void bind(int ratio, boolean divider) {
            needDivider = divider;
            seekBar.setProgress(ratio / 100f);
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(70), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            titlePaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
            valuePaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteValueText, getResourceProvider()));
            canvas.drawText(LocaleController.getString(R.string.HomeLayoutButtonWidth), dp(21), dp(22), titlePaint);
            String valueText = snapshot.getWidthFillRatio() + "%";
            canvas.drawText(valueText, getMeasuredWidth() - dp(50), dp(50), valuePaint);
            if (needDivider) {
                canvas.drawLine(dp(20), getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        }
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_PREVIEW || type == TYPE_CHIPS || type == TYPE_WIDTH_SLIDER) {
                return false;
            }
            int pos = holder.getAdapterPosition();
            if (pos == customTitleRow && NaConfig.INSTANCE.getCustomTitleUserName().Bool()) {
                return false;
            }
            if (pos == bottomAlignmentRow && snapshot.getWidthFillRatio() >= 100) {
                return false;
            }
            return super.isEnabled(holder);
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_PREVIEW) {
                HomeLayoutPreviewCell previewCell = new HomeLayoutPreviewCell(mContext, currentAccount, getResourceProvider());
                previewCell.setOnBottomItemMovedListener((itemId, targetIndex) ->
                        HomeLayoutConfig.moveVisibleBottomItem(itemId, targetIndex, newsAvailable, callsTabShown, currentAccount)
                );
                previewCell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(previewCell);
            } else if (viewType == TYPE_CHIPS) {
                HomeBottomBarChipsCell chipsCell = new HomeBottomBarChipsCell(mContext, getResourceProvider());
                chipsCell.setOnChipClickListener(itemId -> {
                    final boolean removingSettings = itemId == HomeBottomBarItemId.SETTINGS
                            && snapshot.isItemVisible(HomeBottomBarItemId.SETTINGS, newsAvailable, callsTabShown);
                    final boolean collapsingSettingsWithLastTwo = snapshot.isItemVisible(HomeBottomBarItemId.SETTINGS, newsAvailable, callsTabShown)
                            && snapshot.isItemVisible(itemId, newsAvailable, callsTabShown)
                            && snapshot.effectiveVisibleItems(newsAvailable, callsTabShown).size() <= HomeLayoutConfig.MINIMUM_VISIBLE_BOTTOM_ITEMS;
                    if ((removingSettings || collapsingSettingsWithLastTwo)
                            && !snapshot.getTopMoreButtonVisible()
                            && !NaConfig.INSTANCE.getSidebarSettingsActivity().Bool()) {
                        confirmHideLastSettingsEntry(() ->
                                HomeLayoutConfig.toggleBottomItem(itemId, newsAvailable, callsTabShown, currentAccount)
                        );
                        return;
                    }
                    HomeLayoutConfig.toggleBottomItem(itemId, newsAvailable, callsTabShown, currentAccount);
                });
                chipsCell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(chipsCell);
            } else if (viewType == TYPE_WIDTH_SLIDER) {
                BottomBarWidthSeekBarCell seekCell = new BottomBarWidthSeekBarCell(mContext);
                seekCell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(seekCell);
            }
            return super.onCreateViewHolder(parent, viewType);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean partial, boolean divider) {
            switch (holder.getItemViewType()) {
                case TYPE_PREVIEW: {
                    ((HomeLayoutPreviewCell) holder.itemView).updatePreview(snapshot, newsAvailable, callsTabShown);
                    break;
                }
                case TYPE_CHIPS: {
                    ((HomeBottomBarChipsCell) holder.itemView).setData(snapshot, newsAvailable, callsTabShown, divider);
                    break;
                }
                case TYPE_WIDTH_SLIDER: {
                    ((BottomBarWidthSeekBarCell) holder.itemView).bind(snapshot.getWidthFillRatio(), divider);
                    break;
                }
                case TYPE_HEADER: {
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    if (position == topHeaderRow) {
                        headerCell.setText(LocaleController.getString(R.string.HomeLayoutTopBar));
                    } else if (position == bottomHeaderRow) {
                        headerCell.setText(LocaleController.getString(R.string.HomeLayoutBottomBar));
                    }
                    break;
                }
                case TYPE_SETTINGS: {
                    TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                    cell.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
                    cell.setCanDisable(true);
                    cell.setEnabled(true, null);
                    if (position == customTitleRow) {
                        String value = NaConfig.INSTANCE.getCustomTitle().String();
                        if (value != null && value.length() > 20) {
                            value = value.substring(0, 20) + "...";
                        }
                        cell.setTextAndValue(LocaleController.getString(R.string.CustomTitle), value, divider);
                        cell.setEnabled(!NaConfig.INSTANCE.getCustomTitleUserName().Bool(), null);
                    } else if (position == topDownloadModeRow) {
                        cell.setTextAndValue(LocaleController.getString(R.string.HomeLayoutDownloadButton), getDownloadModeLabel(snapshot.getTopDownloadMode()), divider);
                    } else if (position == customDialogsMenuRow) {
                        cell.setText(LocaleController.getString(R.string.CustomDialogsMenu), divider);
                    } else if (position == actionBarDecorationRow) {
                        cell.setTextAndValue(LocaleController.getString(R.string.ActionBarDecoration), getActionBarDecorationLabel(NekoConfig.actionBarDecoration.Int()), divider);
                    } else if (position == bottomAlignmentRow) {
                        boolean disabled = snapshot.getWidthFillRatio() >= 100;
                        String value = disabled
                                ? LocaleController.getString(R.string.HomeLayoutAlignmentDisabled)
                                : getAlignmentLabel(snapshot.getAlignment());
                        cell.setTextAndValue(LocaleController.getString(R.string.HomeLayoutAlignment), value, divider);
                        cell.setEnabled(!disabled, null);
                    } else if (position == resetRow) {
                        cell.setTextColor(Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
                        cell.setText(LocaleController.getString(R.string.HomeLayoutReset), divider);
                    }
                    break;
                }
                case TYPE_CHECK: {
                    TextCheckCell cell = (TextCheckCell) holder.itemView;
                    if (position == customTitleUserNameRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.CustomTitleUserName), NaConfig.INSTANCE.getCustomTitleUserName().Bool(), divider);
                    } else if (position == useSystemFontInTitleRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.UseSystemFontInTitle), NaConfig.INSTANCE.getUseSystemFontInTitle().Bool(), divider);
                    } else if (position == topPullDownSearchRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopSearch), snapshot.getTopPullDownSearchVisible(), divider);
                    } else if (position == topSearchButtonRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopSearchButton), snapshot.getTopSearchButtonVisible(), divider);
                    } else if (position == topPasscodeButtonRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopPasscodeButton), snapshot.getTopPasscodeButtonVisible(), divider);
                    } else if (position == topProxyButtonRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopProxyButton), snapshot.getTopProxyButtonVisible(), divider);
                    } else if (position == topMoreButtonRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopMoreButton), snapshot.getTopMoreButtonVisible(), divider);
                    } else if (position == newYearRow) {
                        cell.setTextAndCheck(LocaleController.getString(NekoConfig.newYear.getKey()), NekoConfig.newYear.Bool(), divider);
                    } else if (position == appBarShadowRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.DisableAppBarShadow), NekoConfig.disableAppBarShadow.Bool(), divider);
                    } else if (position == disableDialogsFloatingButtonRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.DisableDialogsFloatingButton), NaConfig.INSTANCE.getDisableDialogsFloatingButton().Bool(), divider);
                    } else if (position == bottomShowLabelsRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutShowLabels), snapshot.getShowLabels(), divider);
                    } else if (position == hideTabBarPermissionWarningsRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.HideTabBarPermissionWarnings), NaConfig.INSTANCE.getHideTabBarPermissionWarnings().Bool(), divider);
                    } else if (position == showRecentChatsOnTabLongPressRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.ShowRecentChatsOnTabLongPress), NaConfig.INSTANCE.getShowRecentChatsOnTabLongPress().Bool(), divider);
                    } else if (position == sidebarSettingsActivityRow) {
                        cell.setTextAndCheck(LocaleController.getString(R.string.SidebarSettingsActivity), NaConfig.INSTANCE.getSidebarSettingsActivity().Bool(), divider);
                    }
                    break;
                }
                case TYPE_INFO_PRIVACY: {
                    TextInfoPrivacyCell infoCell = (TextInfoPrivacyCell) holder.itemView;
                    infoCell.setText(LocaleController.getString(R.string.HomeLayoutFooter));
                    break;
                }
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == previewRow) {
                return TYPE_PREVIEW;
            } else if (position == bottomChipsRow) {
                return TYPE_CHIPS;
            } else if (position == bottomWidthSliderRow) {
                return TYPE_WIDTH_SLIDER;
            } else if (position == previewShadowRow || position == topShadowRow || position == bottomShadowRow) {
                return TYPE_SHADOW;
            } else if (position == topHeaderRow || position == bottomHeaderRow) {
                return TYPE_HEADER;
            } else if (position == footerInfoRow) {
                return TYPE_INFO_PRIVACY;
            } else if (position == customTitleRow
                    || position == topDownloadModeRow
                    || position == customDialogsMenuRow
                    || position == actionBarDecorationRow
                    || position == bottomAlignmentRow
                    || position == resetRow) {
                return TYPE_SETTINGS;
            }
            return TYPE_CHECK;
        }
    }
}
