package tw.nekomimi.nekogram.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.TextCheckCell;

import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.config.cell.ConfigCellDivider;
import tw.nekomimi.nekogram.config.cell.ConfigCellHeader;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextCheck;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextInput;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.ContactOriginalNameHelper;

@SuppressLint("RtlHardcoded")
public class NekoContactOriginalNameSettingsActivity extends BaseNekoXSettingsActivity {

    private final CellGroup a = cellGroup = new CellGroup(this);

    private final AbstractConfigCell headerGeneral = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.General)));
    private final AbstractConfigCell showContactOriginalNameRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getShowContactOriginalName()));
    private final AbstractConfigCell autoFetchContactOriginalNameRow = cellGroup.appendCell(
            new ConfigCellTextCheck(NaConfig.INSTANCE.getAutoFetchContactOriginalName(), LocaleController.getString(R.string.AutoFetchContactOriginalNameAbout))
    );
    private final AbstractConfigCell dividerGeneral = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell headerBot = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.ContactOriginalNameBotSection)));
    private final AbstractConfigCell allowBotContactOriginalNameRow = cellGroup.appendCell(
            new ConfigCellTextCheck(NaConfig.INSTANCE.getAllowBotContactOriginalName(), LocaleController.getString(R.string.AllowBotContactOriginalNameAbout))
    );
    private final AbstractConfigCell contactOriginalNameBotRow = cellGroup.appendCell(new ConfigCellTextInput(
            null,
            NaConfig.INSTANCE.getContactOriginalNameBot(),
            "MissRose_bot",
            null,
            (input) -> {
                String normalized = ContactOriginalNameHelper.normalizeBotUsername(input);
                return normalized.isEmpty() ? (String) NaConfig.INSTANCE.getContactOriginalNameBot().defaultValue : normalized;
            }
    ));
    private final AbstractConfigCell deleteBotContactOriginalNameMessagesRow = cellGroup.appendCell(
            new ConfigCellTextCheck(NaConfig.INSTANCE.getDeleteBotContactOriginalNameMessages())
    );
    private final AbstractConfigCell dividerBot = cellGroup.appendCell(new ConfigCellDivider());

    @Override
    public String getTitle() {
        return LocaleController.getString(R.string.ContactOriginalNameSettings);
    }

    @Override
    public View createView(Context context) {
        View view = super.createView(context);

        setCanNotChange();
        listAdapter = new ListAdapter(context);
        listView.setAdapter(listAdapter);
        cellGroup.setListAdapter(listView, listAdapter);

        listView.setOnItemClickListener((v, position) -> {
            AbstractConfigCell row = cellGroup.rows.get(position);
            if (row instanceof ConfigCellTextCheck) {
                ((ConfigCellTextCheck) row).onClick((TextCheckCell) v);
            } else if (row instanceof ConfigCellTextInput) {
                ((ConfigCellTextInput) row).onClick();
            }
        });

        cellGroup.callBackSettingsChanged = (key, newValue) -> {
            if (key.equals(NaConfig.INSTANCE.getShowContactOriginalName().getKey())
                    || key.equals(NaConfig.INSTANCE.getAllowBotContactOriginalName().getKey())) {
                updateRows();
            }
        };

        addRowsToMap();
        return view;
    }

    @Override
    protected void setCanNotChange() {
        super.setCanNotChange();

        boolean enabled = NaConfig.INSTANCE.getShowContactOriginalName().Bool();
        boolean botEnabled = enabled && NaConfig.INSTANCE.getAllowBotContactOriginalName().Bool();

        cellGroup.rows.remove(autoFetchContactOriginalNameRow);
        cellGroup.rows.remove(dividerGeneral);
        cellGroup.rows.remove(headerBot);
        cellGroup.rows.remove(allowBotContactOriginalNameRow);
        cellGroup.rows.remove(contactOriginalNameBotRow);
        cellGroup.rows.remove(deleteBotContactOriginalNameMessagesRow);
        cellGroup.rows.remove(dividerBot);

        int idx = cellGroup.rows.indexOf(showContactOriginalNameRow) + 1;
        if (idx > 0) {
            if (enabled) {
                cellGroup.rows.add(idx++, autoFetchContactOriginalNameRow);
                cellGroup.rows.add(idx++, dividerGeneral);
                cellGroup.rows.add(idx++, headerBot);
                cellGroup.rows.add(idx++, allowBotContactOriginalNameRow);
                if (botEnabled) {
                    cellGroup.rows.add(idx++, contactOriginalNameBotRow);
                    cellGroup.rows.add(idx++, deleteBotContactOriginalNameMessagesRow);
                }
                cellGroup.rows.add(idx, dividerBot);
            } else {
                cellGroup.rows.add(idx, dividerGeneral);
            }
        }

        addRowsToMap();
    }

    private class ListAdapter extends BaseListAdapter {
        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean partial, boolean divider) {
            AbstractConfigCell row = cellGroup.rows.get(position);
            if (row != null) {
                row.onBindViewHolder(holder);
            }
        }
    }
}
