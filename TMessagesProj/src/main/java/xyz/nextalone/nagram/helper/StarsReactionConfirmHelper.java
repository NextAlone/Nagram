package xyz.nextalone.nagram.helper;

import android.content.Context;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;

public final class StarsReactionConfirmHelper {
    private StarsReactionConfirmHelper() {
    }

    public static AlertDialog createDialog(
            Context context,
            Theme.ResourcesProvider resourcesProvider,
            long count,
            Runnable onConfirm,
            Runnable onCancel) {
        final boolean[] decided = new boolean[]{false};
        String message = count == 1
                ? LocaleController.getString(R.string.ConfirmSendStarsReactionOne)
                : LocaleController.formatString(R.string.ConfirmSendStarsReactionMany, count);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.ConfirmStarsReaction));
        builder.setMessage(message);
        builder.setPositiveButton(LocaleController.getString(R.string.Send), (dialog, which) -> {
            if (!decided[0]) {
                decided[0] = true;
                if (onConfirm != null) {
                    onConfirm.run();
                }
            }
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), (dialog, which) -> {
            if (!decided[0]) {
                decided[0] = true;
                if (onCancel != null) {
                    onCancel.run();
                }
            }
        });
        AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(d -> {
            if (!decided[0]) {
                decided[0] = true;
                if (onCancel != null) {
                    onCancel.run();
                }
            }
        });
        return dialog;
    }
}
