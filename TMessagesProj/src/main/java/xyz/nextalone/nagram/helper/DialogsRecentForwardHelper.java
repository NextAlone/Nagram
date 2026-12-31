package xyz.nextalone.nagram.helper;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.DialogsActivity;
import org.telegram.tlgen.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final public class DialogsRecentForwardHelper {

    public static boolean shouldShowRecentTab(int initialDialogsType, boolean onlySelect) {
        return shouldShowRecentTab(initialDialogsType, onlySelect, true);
    }

    public static boolean shouldShowRecentTab(int initialDialogsType, boolean onlySelect, boolean enabled) {
        return enabled && initialDialogsType == DialogsActivity.DIALOGS_TYPE_FORWARD && onlySelect;
    }

    public static boolean isSwipeTargetTabId(int tabId) {
        return tabId != -1;
    }

    public static ArrayList<Integer> buildTabOrder(int filterCount, int recentTabId, boolean showRecentTab) {
        ArrayList<Integer> tabOrder = new ArrayList<>();
        if (showRecentTab) {
            tabOrder.add(recentTabId);
        }
        for (int i = 0; i < filterCount; i++) {
            tabOrder.add(i);
        }
        return tabOrder;
    }

    public static ArrayList<TLGen_Dialog> buildRecentDialogs(List<Long> recentDialogIds, List<TLGen_Dialog> knownDialogs, Set<Long> allowedDialogIds) {
        ArrayList<TLGen_Dialog> dialogs = new ArrayList<>();
        if (recentDialogIds == null || recentDialogIds.isEmpty() || allowedDialogIds == null || allowedDialogIds.isEmpty()) {
            return dialogs;
        }

        HashMap<Long, TLGen_Dialog> knownDialogsById = new HashMap<>();
        if (knownDialogs != null) {
            for (TLGen_Dialog dialog : knownDialogs) {
                if (dialog != null && dialog.id != 0) {
                    knownDialogsById.put(dialog.id, dialog);
                }
            }
        }

        HashSet<Long> added = new HashSet<>();
        for (Long dialogId : recentDialogIds) {
            if (dialogId == null || dialogId == 0 || !allowedDialogIds.contains(dialogId) || !added.add(dialogId)) {
                continue;
            }
            TLGen_Dialog dialog = knownDialogsById.get(dialogId);
            dialogs.add(dialog != null ? dialog : createDialog(dialogId));
        }
        return dialogs;
    }

    public static HashSet<Long> dialogIdSet(List<TLGen_Dialog> dialogs) {
        HashSet<Long> ids = new HashSet<>();
        if (dialogs == null) {
            return ids;
        }
        for (TLGen_Dialog dialog : dialogs) {
            if (dialog != null && dialog.id != 0) {
                ids.add(dialog.id);
            }
        }
        return ids;
    }

    private static TLGen_Dialog createDialog(long dialogId) {
        TLGen_Dialog_dialog dialog = new TLGen_Dialog_dialog();
        dialog.id = dialogId;
        dialog.notify_settings = new TLGen_PeerNotifySettings_peerNotifySettings();
        return dialog;
    }
}
