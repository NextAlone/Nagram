package tw.nekomimi.nekogram.settings.cell;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.List;

import xyz.nextalone.nagram.helper.HomeBottomBarItemId;
import xyz.nextalone.nagram.helper.HomeLayoutConfig;

@SuppressLint("ViewConstructor")
public class HomeBottomBarChipsCell extends FrameLayout {

    public interface OnChipClickListener {
        void onChipClick(HomeBottomBarItemId itemId);
    }

    private final TextView titleView;
    private final ArrayList<ChipHolder> chipHolders = new ArrayList<>();
    private final Theme.ResourcesProvider resourcesProvider;
    private OnChipClickListener listener;
    private boolean needDivider;

    private static class ChipHolder {
        final HomeBottomBarItemId itemId;
        final TextView view;
        final GradientDrawable background;
        boolean selected;
        boolean enabled;

        ChipHolder(HomeBottomBarItemId itemId, TextView view, GradientDrawable background) {
            this.itemId = itemId;
            this.view = view;
            this.background = background;
        }
    }

    public HomeBottomBarChipsCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        titleView.setText(LocaleController.getString(R.string.HomeLayoutBottomVisibility));
        addView(titleView);
    }

    public void setOnChipClickListener(OnChipClickListener listener) {
        this.listener = listener;
    }

    public void setData(HomeLayoutConfig.Snapshot snapshot, boolean newsAvailable, boolean callsTabShown, boolean divider) {
        this.needDivider = divider;
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));

        final List<HomeBottomBarItemId> displayOrder = new ArrayList<>(6);
        displayOrder.add(HomeBottomBarItemId.CHATS);
        if (newsAvailable) {
            displayOrder.add(HomeBottomBarItemId.NEWS);
        }
        displayOrder.add(HomeBottomBarItemId.CONTACTS);
        displayOrder.add(HomeBottomBarItemId.CALLS);
        displayOrder.add(HomeBottomBarItemId.SETTINGS);
        displayOrder.add(HomeBottomBarItemId.PROFILE);

        for (ChipHolder holder : chipHolders) {
            removeView(holder.view);
        }
        chipHolders.clear();

        final int selectedBg = Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
        final int unselectedBg = Theme.blendOver(
                Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider),
                Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), 0.06f)
        );
        final int unselectedStroke = Theme.getColor(Theme.key_divider, resourcesProvider);
        final int unselectedText = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);

        for (HomeBottomBarItemId itemId : displayOrder) {
            final boolean isSelected = snapshot.isItemVisible(itemId, newsAvailable, callsTabShown);
            final boolean isEnabled = snapshot.canToggleItemOff(itemId, newsAvailable, callsTabShown);

            final GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(16));
            if (isSelected) {
                bg.setColor(selectedBg);
                bg.setStroke(dp(1), selectedBg);
            } else {
                bg.setColor(unselectedBg);
                bg.setStroke(dp(1), unselectedStroke);
            }

            final TextView chip = new TextView(getContext());
            chip.setText(getItemTitle(itemId));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            chip.setTypeface(AndroidUtilities.bold());
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setBackground(bg);
            chip.setTextColor(isSelected ? Color.WHITE : unselectedText);
            chip.setEnabled(isEnabled);
            chip.setAlpha(isEnabled ? 1.0f : 0.35f);
            chip.setOnClickListener(v -> {
                if (listener != null && isEnabled) {
                    listener.onChipClick(itemId);
                }
            });

            addView(chip);
            ChipHolder holder = new ChipHolder(itemId, chip, bg);
            holder.selected = isSelected;
            holder.enabled = isEnabled;
            chipHolders.add(holder);
        }

        requestLayout();
        invalidate();
    }

    public static String getItemTitle(HomeBottomBarItemId itemId) {
        switch (itemId) {
            case NEWS:
                return LocaleController.getString(R.string.NewsTitle);
            case CHATS:
                return LocaleController.getString(R.string.MainTabsChats);
            case CONTACTS:
                return LocaleController.getString(R.string.MainTabsContacts);
            case CALLS:
                return LocaleController.getString(R.string.MainTabsCalls);
            case SETTINGS:
                return LocaleController.getString(R.string.Settings);
            case PROFILE:
                return LocaleController.getString(R.string.MainTabsProfile);
        }
        return "";
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int sidePadding = dp(21);
        final int availableWidth = Math.max(dp(120), width - sidePadding * 2);

        titleView.measure(
                MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(24), MeasureSpec.AT_MOST)
        );

        final int gap = dp(8);
        final int chipHeight = dp(32);
        final int count = chipHolders.size();
        final int columns = Math.min(3, Math.max(1, count));
        final int rows = (count + columns - 1) / columns;
        final int chipWidth = (availableWidth - gap * (columns - 1)) / columns;

        for (ChipHolder holder : chipHolders) {
            holder.view.measure(
                    MeasureSpec.makeMeasureSpec(chipWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(chipHeight, MeasureSpec.EXACTLY)
            );
        }

        final int totalHeight = dp(12) + titleView.getMeasuredHeight() + dp(10)
                + rows * chipHeight + Math.max(0, rows - 1) * gap + dp(14);
        setMeasuredDimension(width, totalHeight);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int sidePadding = dp(21);
        final int titleTop = dp(12);
        titleView.layout(sidePadding, titleTop, sidePadding + titleView.getMeasuredWidth(), titleTop + titleView.getMeasuredHeight());

        final int count = chipHolders.size();
        if (count == 0) {
            return;
        }
        final int gap = dp(8);
        final int chipHeight = dp(32);
        final int columns = Math.min(3, Math.max(1, count));
        final int startY = titleTop + titleView.getMeasuredHeight() + dp(10);

        for (int i = 0; i < count; i++) {
            final ChipHolder holder = chipHolders.get(i);
            final int col = i % columns;
            final int row = i / columns;
            final int w = holder.view.getMeasuredWidth();
            final int x = sidePadding + col * (w + gap);
            final int y = startY + row * (chipHeight + gap);
            holder.view.layout(x, y, x + w, y + chipHeight);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (needDivider) {
            canvas.drawLine(dp(20), getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
        }
    }
}
