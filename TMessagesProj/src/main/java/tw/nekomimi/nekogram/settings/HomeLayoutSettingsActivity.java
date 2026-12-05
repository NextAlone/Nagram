package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static tw.nekomimi.nekogram.settings.NekoChatSettingsActivity.showConfigMenuAlert;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;

import java.util.ArrayList;

import kotlin.Unit;
import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.config.cell.ConfigCellCustom;
import tw.nekomimi.nekogram.config.cell.ConfigCellDivider;
import tw.nekomimi.nekogram.config.cell.ConfigCellHeader;
import tw.nekomimi.nekogram.config.cell.ConfigCellSelectBox;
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

public class HomeLayoutSettingsActivity extends BaseNekoXSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    private final CellGroup a = cellGroup = new CellGroup(this);

    private final AbstractConfigCell previewRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutPreview", ConfigCellCustom.CUSTOM_ITEM_HomeLayoutPreview, false));
    private final AbstractConfigCell dividerPreview = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell headerTop = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.HomeLayoutTopBar)));
    private final AbstractConfigCell customTitleRow = cellGroup.appendCell(new ConfigCellCustom(NaConfig.INSTANCE.getCustomTitle(), CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell customTitleUserNameRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getCustomTitleUserName()));
    private final AbstractConfigCell useSystemFontInTitleRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseSystemFontInTitle()));
    private final AbstractConfigCell topPullDownSearchRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutTopSearch", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell topSearchButtonRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutTopSearchButton", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell topPasscodeButtonRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutTopPasscodeButton", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell topDownloadModeRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutDownloadButton", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell topProxyButtonRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutTopProxyButton", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell topMoreButtonRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutTopMoreButton", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell customDialogsMenuRow = cellGroup.appendCell(new ConfigCellSelectBox("CustomDialogsMenu", null, null, () -> {
        if (getParentActivity() == null) return;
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
    }));
    private final AbstractConfigCell actionBarDecorationRow = cellGroup.appendCell(new ConfigCellCustom("ActionBarDecoration", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell newYearRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.newYear));
    private final AbstractConfigCell appBarShadowRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableAppBarShadow));
    private final AbstractConfigCell disableDialogsFloatingButtonRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableDialogsFloatingButton()));
    private final AbstractConfigCell dividerTop = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell headerBottom = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.HomeLayoutBottomBar)));
    private final AbstractConfigCell bottomChipsRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutBottomVisibility", ConfigCellCustom.CUSTOM_ITEM_HomeBottomBarChips, false));
    private final AbstractConfigCell bottomShowLabelsRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutShowLabels", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell bottomWidthSliderRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutButtonWidth", ConfigCellCustom.CUSTOM_ITEM_HomeBottomBarWidth, false));
    private final AbstractConfigCell bottomAlignmentRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutAlignment", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell hideTabBarPermissionWarningsRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getHideTabBarPermissionWarnings()));
    private final AbstractConfigCell showRecentChatsOnTabLongPressRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getShowRecentChatsOnTabLongPress()));
    private final AbstractConfigCell sidebarSettingsActivityRow = cellGroup.appendCell(new ConfigCellCustom(NaConfig.INSTANCE.getSidebarSettingsActivity(), CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell dividerBottom = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell resetRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutReset", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell footerInfoRow = cellGroup.appendCell(new ConfigCellCustom("HomeLayoutFooter", CellGroup.ITEM_TYPE_TEXT, false));

    private HomeLayoutConfig.Snapshot snapshot;
    private boolean newsAvailable;
    private boolean callsTabShown;
    private boolean isDraggingWidthSlider;

    public HomeLayoutSettingsActivity() {
        updateRows();
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        refreshState();

        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.homeLayoutUpdated);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.appConfigUpdated);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.callTabsVisibleToggled);

        updateRows();
        return true;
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
        updateEnabledStates();
    }

    private void updateEnabledStates() {
        ((ConfigCellCustom) customTitleRow).setEnabled(!NaConfig.INSTANCE.getCustomTitleUserName().Bool());
        ((ConfigCellCustom) bottomAlignmentRow).setEnabled(snapshot == null || snapshot.getWidthFillRatio() < 100);
    }

    private void notifyRows(AbstractConfigCell... cells) {
        if (listAdapter == null) {
            return;
        }
        for (AbstractConfigCell cell : cells) {
            int position = cellGroup.rows.indexOf(cell);
            if (position >= 0) {
                listAdapter.notifyItemChanged(position);
            }
        }
    }

    private void notifySnapshotRows() {
        notifyRows(
                previewRow,
                topPullDownSearchRow,
                topSearchButtonRow,
                topPasscodeButtonRow,
                topDownloadModeRow,
                topProxyButtonRow,
                topMoreButtonRow,
                bottomChipsRow,
                bottomShowLabelsRow,
                bottomWidthSliderRow,
                bottomAlignmentRow,
                sidebarSettingsActivityRow
        );
    }

    private void refreshAllRows() {
        if (listAdapter == null) {
            return;
        }
        for (int i = 0; i < cellGroup.rows.size(); i++) {
            listAdapter.notifyItemChanged(i);
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.homeLayoutUpdated) {
            refreshState();
            if (isDraggingWidthSlider) {
                notifyRows(previewRow, bottomAlignmentRow);
            } else {
                notifySnapshotRows();
            }
        } else if (id == NotificationCenter.appConfigUpdated
                || id == NotificationCenter.currentUserPremiumStatusChanged
                || id == NotificationCenter.callTabsVisibleToggled) {
            refreshState();
            notifyRows(previewRow, bottomChipsRow);
        }
    }

    @Override
    public int getBaseGuid() {
        return 14000;
    }

    @Override
    public int getDrawable() {
        return R.drawable.tabs_reorder;
    }

    @Override
    public String getTitle() {
        return LocaleController.getString(R.string.HomeLayout);
    }

    @Override
    protected String getRowKey(AbstractConfigCell row) {
        if (row == previewRow || row == footerInfoRow) {
            return null;
        }
        return super.getRowKey(row);
    }

    @Override
    protected void setCanNotChange() {
        super.setCanNotChange();
        updateEnabledStates();
        addRowsToMap();
    }

    @SuppressLint("NewApi")
    @Override
    public View createView(Context context) {
        var superView = super.createView(context);

        listAdapter = new ListAdapter(context);

        if (listView.getItemAnimator() != null) {
            ((DefaultItemAnimator) listView.getItemAnimator()).setSupportsChangeAnimations(false);
        }
        listView.setAdapter(listAdapter);
        listView.setItemSelectorColorProvider(position ->
                position == cellGroup.rows.indexOf(previewRow)
                        || position == cellGroup.rows.indexOf(bottomChipsRow)
                        || position == cellGroup.rows.indexOf(bottomWidthSliderRow) ? Color.TRANSPARENT : null);

        listView.setOnItemClickListener((view, position, x, y) -> {
            AbstractConfigCell cell = cellGroup.rows.get(position);
            if (cell instanceof ConfigCellTextCheck) {
                ((ConfigCellTextCheck) cell).onClick((TextCheckCell) view);
            } else if (cell instanceof ConfigCellSelectBox) {
                ((ConfigCellSelectBox) cell).onClick(view);
            } else if (cell instanceof ConfigCellCustom) {
                onCustomCellClick(view, position);
            }
        });
        listView.setOnItemLongClickListener((view, position, x, y) -> {
            var holder = listView.findViewHolderForAdapterPosition(position);
            if (holder != null && listAdapter.isEnabled(holder)) {
                createLongClickDialog(view, HomeLayoutSettingsActivity.this, "home_layout", position);
                return true;
            }
            return false;
        });

        // Cells: Set OnSettingChanged Callbacks
        cellGroup.callBackSettingsChanged = (key, newValue) -> {
            if (key.equals(NaConfig.INSTANCE.getCustomTitleUserName().getKey())) {
                updateEnabledStates();
                notifyRows(customTitleRow);
                HomeLayoutConfig.notifyLayoutUpdated();
            } else if (key.equals(NaConfig.INSTANCE.getUseSystemFontInTitle().getKey())) {
                HomeLayoutConfig.notifyLayoutUpdated();
            } else if (key.equals(NekoConfig.newYear.getKey())) {
                HomeLayoutConfig.notifyLayoutUpdated();
            } else if (key.equals(NekoConfig.disableAppBarShadow.getKey())) {
                boolean newValueBool = (boolean) newValue;
                if (parentLayout != null && parentLayout.getParentActivity() != null) {
                    ActionBarLayout.headerShadowDrawable = newValueBool ? null : parentLayout.getParentActivity().getResources().getDrawable(R.drawable.header_shadow).mutate();
                    parentLayout.rebuildFragments(INavigationLayout.REBUILD_FLAG_REBUILD_LAST | INavigationLayout.REBUILD_FLAG_REBUILD_ONLY_LAST);
                }
                HomeLayoutConfig.notifyLayoutUpdated();
            } else if (key.equals(NaConfig.INSTANCE.getDisableDialogsFloatingButton().getKey())) {
                HomeLayoutConfig.notifyLayoutUpdated();
            } else if (key.equals(NaConfig.INSTANCE.getHideTabBarPermissionWarnings().getKey())) {
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.contactsPermissionBadgeCheck);
            }
        };

        // Cells: Set ListAdapter
        cellGroup.setListAdapter(listView, listAdapter);

        return superView;
    }

    private void onCustomCellClick(View view, int position) {
        if (getParentActivity() == null) {
            return;
        }
        if (position == cellGroup.rows.indexOf(customTitleRow)) {
            if (NaConfig.INSTANCE.getCustomTitleUserName().Bool()) {
                return;
            }
            showCustomTitleInputDialog();
        } else if (position == cellGroup.rows.indexOf(topPullDownSearchRow)) {
            HomeLayoutConfig.setTopPullDownSearchVisible(!snapshot.getTopPullDownSearchVisible(), currentAccount);
        } else if (position == cellGroup.rows.indexOf(topSearchButtonRow)) {
            HomeLayoutConfig.setTopSearchButtonVisible(!snapshot.getTopSearchButtonVisible(), currentAccount);
        } else if (position == cellGroup.rows.indexOf(topPasscodeButtonRow)) {
            HomeLayoutConfig.setTopPasscodeButtonVisible(!snapshot.getTopPasscodeButtonVisible(), currentAccount);
        } else if (position == cellGroup.rows.indexOf(topDownloadModeRow)) {
            showDownloadModePopup(view);
        } else if (position == cellGroup.rows.indexOf(topProxyButtonRow)) {
            HomeLayoutConfig.setTopProxyButtonVisible(!snapshot.getTopProxyButtonVisible(), currentAccount);
        } else if (position == cellGroup.rows.indexOf(topMoreButtonRow)) {
            final boolean nextVisible = !snapshot.getTopMoreButtonVisible();
            if (!nextVisible && !snapshot.hasSettingsInBottomBar(newsAvailable, callsTabShown) && !NaConfig.INSTANCE.getSidebarSettingsActivity().Bool()) {
                confirmHideLastSettingsEntry(() -> HomeLayoutConfig.setTopMoreButtonVisible(false, currentAccount));
                return;
            }
            HomeLayoutConfig.setTopMoreButtonVisible(nextVisible, currentAccount);
        } else if (position == cellGroup.rows.indexOf(actionBarDecorationRow)) {
            showActionBarDecorationPopup(view);
        } else if (position == cellGroup.rows.indexOf(bottomShowLabelsRow)) {
            HomeLayoutConfig.setShowLabels(!snapshot.getShowLabels(), currentAccount);
        } else if (position == cellGroup.rows.indexOf(bottomAlignmentRow)) {
            if (snapshot.getWidthFillRatio() >= 100) {
                return;
            }
            showAlignmentPopup(view);
        } else if (position == cellGroup.rows.indexOf(sidebarSettingsActivityRow)) {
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
        } else if (position == cellGroup.rows.indexOf(resetRow)) {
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
                        refreshState();
                        refreshAllRows();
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
            notifyRows(customTitleRow);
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
            return Unit.INSTANCE;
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
            return Unit.INSTANCE;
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
            notifyRows(actionBarDecorationRow);
            return Unit.INSTANCE;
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
                        refreshState();
                        notifyRows(previewRow, bottomAlignmentRow);
                    }
                }
            });
            addView(seekBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 38, Gravity.LEFT | Gravity.TOP, 12, 26, 56, 6));
        }

        void bind(boolean divider) {
            needDivider = divider;
            seekBar.setProgress(snapshot.getWidthFillRatio() / 100f);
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

    //impl ListAdapter
    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            if (position == cellGroup.rows.indexOf(previewRow)
                    || position == cellGroup.rows.indexOf(bottomChipsRow)
                    || position == cellGroup.rows.indexOf(bottomWidthSliderRow)
                    || position == cellGroup.rows.indexOf(footerInfoRow)) {
                return false;
            }
            return super.isEnabled(holder);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean partial, boolean divider) {
            AbstractConfigCell cell = cellGroup.rows.get(position);
            if (!(cell instanceof ConfigCellCustom)) {
                cell.onBindViewHolder(holder);
                return;
            }

            View view = holder.itemView;
            if (view instanceof HomeLayoutPreviewCell) {
                ((HomeLayoutPreviewCell) view).updatePreview(snapshot, newsAvailable, callsTabShown);
            } else if (view instanceof HomeBottomBarChipsCell) {
                ((HomeBottomBarChipsCell) view).setData(snapshot, newsAvailable, callsTabShown, divider);
            } else if (view instanceof BottomBarWidthSeekBarCell) {
                ((BottomBarWidthSeekBarCell) view).bind(divider);
            } else if (view instanceof TextInfoPrivacyCell) {
                ((TextInfoPrivacyCell) view).setText(LocaleController.getString(R.string.HomeLayoutFooter));
            } else if (view instanceof TextCheckCell) {
                TextCheckCell checkCell = (TextCheckCell) view;
                checkCell.setEnabled(true, null);
                if (position == cellGroup.rows.indexOf(topPullDownSearchRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopSearch), snapshot.getTopPullDownSearchVisible(), divider);
                } else if (position == cellGroup.rows.indexOf(topSearchButtonRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopSearchButton), snapshot.getTopSearchButtonVisible(), divider);
                } else if (position == cellGroup.rows.indexOf(topPasscodeButtonRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopPasscodeButton), snapshot.getTopPasscodeButtonVisible(), divider);
                } else if (position == cellGroup.rows.indexOf(topProxyButtonRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopProxyButton), snapshot.getTopProxyButtonVisible(), divider);
                } else if (position == cellGroup.rows.indexOf(topMoreButtonRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutTopMoreButton), snapshot.getTopMoreButtonVisible(), divider);
                } else if (position == cellGroup.rows.indexOf(bottomShowLabelsRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.HomeLayoutShowLabels), snapshot.getShowLabels(), divider);
                } else if (position == cellGroup.rows.indexOf(sidebarSettingsActivityRow)) {
                    checkCell.setTextAndCheck(LocaleController.getString(R.string.SidebarSettingsActivity), NaConfig.INSTANCE.getSidebarSettingsActivity().Bool(), divider);
                }
            } else if (view instanceof TextSettingsCell) {
                TextSettingsCell textCell = (TextSettingsCell) view;
                textCell.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
                textCell.setCanDisable(true);
                textCell.setEnabled(true, null);
                if (position == cellGroup.rows.indexOf(customTitleRow)) {
                    String value = NaConfig.INSTANCE.getCustomTitle().String();
                    if (value != null && value.length() > 20) {
                        value = value.substring(0, 20) + "...";
                    }
                    textCell.setTextAndValue(LocaleController.getString(R.string.CustomTitle), value, divider);
                    textCell.setEnabled(!NaConfig.INSTANCE.getCustomTitleUserName().Bool(), null);
                } else if (position == cellGroup.rows.indexOf(topDownloadModeRow)) {
                    textCell.setTextAndValue(LocaleController.getString(R.string.HomeLayoutDownloadButton), getDownloadModeLabel(snapshot.getTopDownloadMode()), divider);
                } else if (position == cellGroup.rows.indexOf(actionBarDecorationRow)) {
                    textCell.setTextAndValue(LocaleController.getString(R.string.ActionBarDecoration), getActionBarDecorationLabel(NekoConfig.actionBarDecoration.Int()), divider);
                } else if (position == cellGroup.rows.indexOf(bottomAlignmentRow)) {
                    boolean disabled = snapshot.getWidthFillRatio() >= 100;
                    String value = disabled
                            ? LocaleController.getString(R.string.HomeLayoutAlignmentDisabled)
                            : getAlignmentLabel(snapshot.getAlignment());
                    textCell.setTextAndValue(LocaleController.getString(R.string.HomeLayoutAlignment), value, divider);
                    textCell.setEnabled(!disabled, null);
                } else if (position == cellGroup.rows.indexOf(resetRow)) {
                    textCell.setTextColor(Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
                    textCell.setText(LocaleController.getString(R.string.HomeLayoutReset), divider);
                }
            }
        }

        @Override
        public View onCreateViewHolderView(int viewType) {
            View view = null;
            switch (viewType) {
                case ConfigCellCustom.CUSTOM_ITEM_HomeLayoutPreview: {
                    HomeLayoutPreviewCell previewCell = new HomeLayoutPreviewCell(mContext, currentAccount, getResourceProvider());
                    previewCell.setOnBottomItemMovedListener((itemId, targetIndex) ->
                            HomeLayoutConfig.moveVisibleBottomItem(itemId, targetIndex, newsAvailable, callsTabShown, currentAccount)
                    );
                    view = previewCell;
                    break;
                }
                case ConfigCellCustom.CUSTOM_ITEM_HomeBottomBarChips: {
                    HomeBottomBarChipsCell chipsCell = new HomeBottomBarChipsCell(mContext, getResourceProvider());
                    chipsCell.setOnChipClickListener(this::onChipClick);
                    view = chipsCell;
                    break;
                }
                case ConfigCellCustom.CUSTOM_ITEM_HomeBottomBarWidth:
                    view = new BottomBarWidthSeekBarCell(mContext);
                    break;
            }
            if (view != null) {
                return view;
            }
            return super.onCreateViewHolderView(viewType);
        }

        private void onChipClick(HomeBottomBarItemId itemId) {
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
        }
    }
}
