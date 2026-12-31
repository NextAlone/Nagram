package tw.nekomimi.nekogram.utils

import android.content.Context
import android.content.DialogInterface
import android.widget.TextView
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tlgen.TLGen_InputPrivacyKey
import org.telegram.tlgen.TLGen_InputPrivacyRule
import org.telegram.tlgen.TLGen_InputPrivacyRule_inputPrivacyValueAllowContacts
import org.telegram.tlgen.TLGen_InputPrivacyRule_inputPrivacyValueDisallowAll
import org.telegram.tlgen.TLGen_PrivacyRule_privacyValueAllowAll
import org.telegram.tlgen.TLGen_account_Password
import org.telegram.tlgen.TLGen_account_PrivacyRules
import org.telegram.tlgen.TLMethod_account_getPassword
import org.telegram.tlgen.TLMethod_account_getPrivacy
import org.telegram.tlgen.TLMethod_account_setPrivacy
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
            postCheckPrivacy(account, TLGen_InputPrivacyKey.inputPrivacyKeyPhoneNumber) { showPrivacyAlert(ctx, account, 0) }
        }
        if (!settings.getBoolean("privacy_warning_skip_add_by_phone", false)) {
            postCheckPrivacy(account, TLGen_InputPrivacyKey.inputPrivacyKeyAddedByPhone) { showPrivacyAlert(ctx, account, 1) }
        }
        if (!settings.getBoolean("privacy_warning_skip_p2p", false)) {
            postCheckPrivacy(account, TLGen_InputPrivacyKey.inputPrivacyKeyPhoneP2P) { showPrivacyAlert(ctx, account, 2) }
        }
        if (!settings.getBoolean("privacy_warning_skip_2fa", false)) {
            postCheckAllow2fa(ctx, account)
        }
    }

    /**
     * 查询一项隐私设置，未设置规则或对所有人开放时在主线程回调 onOpenToAll。
     * 请求回调是在 stageQueue 线程执行的，弹窗必须切回主线程，不能直接在回调里 show。
     */
    private fun postCheckPrivacy(account: Int, privacyKey: TLGen_InputPrivacyKey, onOpenToAll: Runnable) {
        ConnectionsManager.getInstance(account).sendRequest(
            TLMethod_account_getPrivacy().apply { this.key = privacyKey },
            { response, _ ->
                val openToAll = response is TLGen_account_PrivacyRules &&
                        (response.rules.isEmpty() || response.rules.any { it is TLGen_PrivacyRule_privacyValueAllowAll })
                if (openToAll) {
                    AndroidUtilities.runOnUIThread(onOpenToAll)
                }
            },
            ConnectionsManager.RequestFlagFailOnServerErrors
        )
    }

    private fun postCheckAllow2fa(ctx: Context, account: Int) {
        ConnectionsManager.getInstance(account).sendRequest(
            TLMethod_account_getPassword(),
            { response, _ ->
                if (response is TLGen_account_Password && !response.has_password) {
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
            ConnectionsManager.getInstance(account).sendRequest(TLMethod_account_setPrivacy().apply {
                key = when (type) {
                    0 -> TLGen_InputPrivacyKey.inputPrivacyKeyPhoneNumber
                    1 -> TLGen_InputPrivacyKey.inputPrivacyKeyAddedByPhone
                    else -> TLGen_InputPrivacyKey.inputPrivacyKeyPhoneP2P
                }
                rules = arrayListOf<TLGen_InputPrivacyRule>(when (type) {
                    0 -> TLGen_InputPrivacyRule_inputPrivacyValueDisallowAll()
                    1 -> TLGen_InputPrivacyRule_inputPrivacyValueAllowContacts()
                    else -> TLGen_InputPrivacyRule_inputPrivacyValueDisallowAll()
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
    private fun show2faAlert(ctx: Context, account: Int, password: TLGen_account_Password) {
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
