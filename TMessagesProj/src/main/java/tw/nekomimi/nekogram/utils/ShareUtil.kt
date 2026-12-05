package tw.nekomimi.nekogram.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.collection.LongSparseArray
import org.telegram.messenger.BuildConfig
import org.telegram.messenger.SendMessagesHelper
import org.telegram.tgnet.TLRPC
import org.telegram.ui.LaunchActivity
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.ShareAlert
import java.io.File

object ShareUtil {

    @JvmStatic
    fun shareFile(fragment: BaseFragment, fileToShare: File) {
        val context = fragment.parentActivity ?: return
        val shareAlert = object : ShareAlert(context, null, null, false, null, false) {
            override fun onSend(
                dids: LongSparseArray<TLRPC.Dialog>,
                count: Int,
                topic: TLRPC.TL_forumTopic?,
                showToast: Boolean,
            ) {
                for (i in 0 until dids.size()) {
                    SendMessagesHelper.prepareSendingDocument(
                        fragment.accountInstance,
                        fileToShare.absolutePath,
                        fileToShare.absolutePath,
                        null, null, "application/json", dids.keyAt(i),
                        null, null, null, null, null, true, 0, null, null, false,
                    )
                }
            }
        }
        shareAlert.setCommentVisible(false)
        fragment.showDialog(shareAlert)
    }

    @JvmStatic
    @JvmOverloads
    fun shareText(ctx: Context, text: String, choose: Boolean = false) {

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }

        if (!choose) {

            intent.setClass(ctx, LaunchActivity::class.java)
            ctx.startActivity(intent)

        } else {

            ctx.startActivity(Intent.createChooser(intent, text))

        }

    }

    @JvmOverloads
    @JvmStatic
    fun shareFile(ctx: Context, fileToShare: File, caption: String = "") {

        val uri = if (Build.VERSION.SDK_INT >= 24) {
            FileProvider.getUriForFile(ctx, BuildConfig.APPLICATION_ID + ".provider", fileToShare)
        } else {
            Uri.fromFile(fileToShare)
        }

        val i = Intent(Intent.ACTION_SEND)

        if (Build.VERSION.SDK_INT >= 24) {

            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        }

        i.type = "message/rfc822"
        i.putExtra(Intent.EXTRA_EMAIL, "")

        if (caption.isNotBlank()) i.putExtra(Intent.EXTRA_SUBJECT, caption)

        i.putExtra(Intent.EXTRA_STREAM, uri)
        i.setClass(ctx, LaunchActivity::class.java)

        ctx.startActivity(i)

    }

    @JvmOverloads
    @JvmStatic
    fun openFile(ctx: Context, fileToOpen: File) {

        val uri = if (Build.VERSION.SDK_INT >= 24) {

            FileProvider.getUriForFile(ctx, BuildConfig.APPLICATION_ID + ".provider", fileToOpen)

        } else {

            Uri.fromFile(fileToOpen)

        }

        val intent = Intent(Intent.ACTION_VIEW)

        if (Build.VERSION.SDK_INT >= 24) {

            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        }

        if (fileToOpen.extension.isBlank()) {

            intent.type = "application/octet-stream"

        } else {

            intent.type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileToOpen.extension)

        }

        intent.data = uri

        ctx.startActivity(intent)

    }

}
