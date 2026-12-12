package tw.nekomimi.nekogram.utils

import android.content.Context
import android.content.DialogInterface
import android.widget.TextView
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_account
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.LaunchActivity
import org.telegram.ui.TwoStepVerificationActivity
import androidx.core.content.edit

object PrivacyUtil {

    @JvmStatic
    fun postCheckAll(ctx: Context, account: Int) {
        val settings = MessagesController.getMainSettings(account)
        if (!settings.getBoolean("privacy_warning_skip_phone_number", false)) {
            postCheckPrivacy(account, TLRPC.TL_inputPrivacyKeyPhoneNumber()) { showPrivacyAlert(ctx, account, 0) }
        }
        if (!settings.getBoolean("privacy_warning_skip_add_by_phone", false)) {
            postCheckPrivacy(account, TLRPC.TL_inputPrivacyKeyAddedByPhone()) { showPrivacyAlert(ctx, account, 1) }
        }
        if (!settings.getBoolean("privacy_warning_skip_p2p", false)) {
            postCheckPrivacy(account, TLRPC.TL_inputPrivacyKeyPhoneP2P()) { showPrivacyAlert(ctx, account, 2) }
        }
        if (!settings.getBoolean("privacy_warning_skip_2fa", false)) {
            postCheckAllow2fa(ctx, account)
        }
    }

    /**
     * 查询一项隐私设置，未设置规则或对所有人开放时在主线程回调 onOpenToAll。
     * 请求回调是在 stageQueue 线程执行的，弹窗必须切回主线程，不能直接在回调里 show。
     */
    private fun postCheckPrivacy(account: Int, key: TLRPC.InputPrivacyKey, onOpenToAll: Runnable) {
        ConnectionsManager.getInstance(account).sendRequest(
            TL_account.getPrivacy().apply { this.key = key },
            { response, _ ->
                val openToAll = response is TL_account.privacyRules &&
                        (response.rules.isEmpty() || response.rules.any { it is TLRPC.TL_privacyValueAllowAll })
                if (openToAll) {
                    AndroidUtilities.runOnUIThread(onOpenToAll)
                }
            },
            ConnectionsManager.RequestFlagFailOnServerErrors
        )
    }

    private fun postCheckAllow2fa(ctx: Context, account: Int) {
        ConnectionsManager.getInstance(account).sendRequest(
            TL_account.getPassword(),
            { response, _ ->
                if (response is TL_account.Password && !response.has_password) {
                    AndroidUtilities.runOnUIThread { show2faAlert(ctx, account, response) }
                }
            },
            ConnectionsManager.RequestFlagFailOnServerErrors
        )
    }

    /** 只能在主线程调用 */
    private fun showPrivacyAlert(ctx: Context, account: Int, type: Int) {
        val builder = AlertDialog.Builder(ctx)

        builder.setTitle(LocaleController.getString(R.string.PrivacyNotice))
        builder.setMessage(AndroidUtilities.replaceTags(when (type) {
            0 -> LocaleController.getString(R.string.PrivacyNoticePhoneVisible)
            1 -> LocaleController.getString(R.string.PrivacyNoticeAddByPhone)
            else -> LocaleController.getString(R.string.PrivacyNoticeP2p)
        }))

        builder.setPositiveButton(LocaleController.getString(R.string.ApplySuggestion)) { _, _ ->
            ConnectionsManager.getInstance(account).sendRequest(TL_account.setPrivacy().apply {
                key = when (type) {
                    0 -> TLRPC.TL_inputPrivacyKeyPhoneNumber()
                    1 -> TLRPC.TL_inputPrivacyKeyAddedByPhone()
                    else -> TLRPC.TL_inputPrivacyKeyPhoneP2P()
                }
                rules = arrayListOf(when (type) {
                    0 -> TLRPC.TL_inputPrivacyValueDisallowAll()
                    1 -> TLRPC.TL_inputPrivacyValueAllowContacts()
                    else -> TLRPC.TL_inputPrivacyValueDisallowAll()
                })
            }) { _, _ -> /* ignored */ }
        }

        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null)
        builder.setNeutralButton(LocaleController.getString(R.string.DoNotRemindAgain)) { _, _ ->
            MessagesController.getMainSettings(account).edit {
                putBoolean(
                    "privacy_warning_skip_${
                        when (type) {
                            0 -> "phone_number"
                            1 -> "add_by_phone"
                            2 -> "p2p"
                            else -> "2fa"
                        }
                    }", true
                )
            }
        }

        runCatching {
            (builder.show().getButton(DialogInterface.BUTTON_NEUTRAL) as TextView?)?.setTextColor(Theme.getColor(Theme.key_dialogTextRed))
        }
    }

    /** 只能在主线程调用 */
    private fun show2faAlert(ctx: Context, account: Int, password: TL_account.Password) {
        val builder = AlertDialog.Builder(ctx)

        builder.setTitle(LocaleController.getString(R.string.PrivacyNotice))
        builder.setMessage(AndroidUtilities.replaceTags(LocaleController.getString(R.string.PrivacyNotice2fa)))

        builder.setPositiveButton(LocaleController.getString(R.string.Set)) { _, _ ->
            if (ctx is LaunchActivity) {
                ctx.presentFragment(TwoStepVerificationActivity(account, password))
            }
        }

        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null)
        builder.setNeutralButton(LocaleController.getString(R.string.DoNotRemindAgain)) { _, _ ->
            MessagesController.getMainSettings(account).edit {
                putBoolean(
                    "privacy_warning_skip_2fa",
                    true
                )
            }
        }

        runCatching {
            (builder.show().getButton(DialogInterface.BUTTON_NEUTRAL) as TextView?)?.setTextColor(Theme.getColor(Theme.key_dialogTextRed))
        }
    }
}
