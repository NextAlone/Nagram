package xyz.nextalone.nagram.helper

import android.text.TextUtils
import androidx.core.text.HtmlCompat
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessageObject
import org.telegram.messenger.MessagesController
import org.telegram.messenger.MessagesStorage
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.SendMessagesHelper
import org.telegram.messenger.SharedConfig
import org.telegram.messenger.Utilities
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tlgen.TLGen_Contact
import org.telegram.tlgen.TLGen_Updates
import org.telegram.tlgen.TLGen_User
import org.telegram.tlgen.TLGen_contacts_ResolvedPeer
import org.telegram.tlgen.TLMethod_contacts_addContact
import org.telegram.tlgen.TLMethod_contacts_resolveUsername
import org.telegram.utils.proxy.ProxySettings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object ContactOriginalNameHelper {

    enum class Source {
        T_ME,
        BOT
    }

    enum class ErrorCode {
        NO_USERNAME,
        T_ME_FAILED,
        T_ME_PROXY_UNSUPPORTED,
        BOT_DISABLED,
        BOT_RESOLVE_FAILED,
        BOT_TIMEOUT,
        BOT_NOT_FOUND,
        BOT_COOLDOWN,
        BOT_BUSY,
        INVALID_BOT_USERNAME
    }

    data class Result(
        val firstName: String,
        val lastName: String,
        val fullName: String,
        val source: Source,
        val sourceLabel: String,
        val fetchedAt: Long
    )

    interface Callback {
        fun onSuccess(result: Result)
        fun onFailure(code: ErrorCode, detail: String?)
    }

    interface RestoreCallback {
        fun onSuccess()
        fun onFailure(error: String?)
    }

    private sealed class ProxyResolution {
        data object Direct : ProxyResolution()
        data class UseProxy(val proxy: Proxy) : ProxyResolution()
        data object Unsupported : ProxyResolution()
    }

    private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L
    private const val CACHE_MAX_ENTRIES = 200
    private const val T_ME_TIMEOUT_MS = 8000
    private const val BOT_TIMEOUT_MS = 8000L
    private const val BOT_COOLDOWN_MS = 3000L
    private const val LATE_DELETE_WINDOW_MS = 2500L

    private val cache = ConcurrentHashMap<Long, Result>()
    private val botQueryInFlight = AtomicBoolean(false)
    @Volatile
    private var lastBotQueryAt: Long = 0L

    private val tMeTitleRegex = Regex(
        """<div\s+class="tgme_page_title"[^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val idLineRegex = Regex("""(?im)^\s*(?:user\s*)?id\s*[:：]\s*(\d+)\b""")
    private val firstNameRegex = Regex("""(?im)^\s*(?:first\s*name|名|名字)\s*[:：]\s*(.+?)\s*$""")
    private val lastNameRegex = Regex("""(?im)^\s*(?:last\s*name|姓|姓氏)\s*[:：]\s*(.+?)\s*$""")
    private val botUsernameValidRegex = Regex("""^[A-Za-z][A-Za-z0-9_]{3,31}$""")

    @JvmStatic
    fun getCached(userId: Long): Result? {
        val entry = cache[userId] ?: return null
        if (System.currentTimeMillis() - entry.fetchedAt > CACHE_TTL_MS) {
            cache.remove(userId)
            return null
        }
        return entry
    }

    @JvmStatic
    fun clearCache(userId: Long) {
        cache.remove(userId)
    }

    @JvmStatic
    fun isSameAsCurrent(user: TLGen_User?, result: Result): Boolean {
        if (user == null) return false
        val currentFull = buildFullName(user.first_name, user.last_name)
        return currentFull == result.fullName
    }

    @JvmStatic
    fun normalizeBotUsername(raw: String?): String {
        return raw?.trim().orEmpty().removePrefix("@").trim()
    }

    @JvmStatic
    fun fetchFromTMe(userId: Long, username: String?, callback: Callback) {
        val cleanUsername = username?.trim().orEmpty().removePrefix("@")
        if (cleanUsername.isEmpty()) {
            AndroidUtilities.runOnUIThread { callback.onFailure(ErrorCode.NO_USERNAME, null) }
            return
        }
        val proxyResolution = resolveHttpProxy()
        if (proxyResolution is ProxyResolution.Unsupported) {
            AndroidUtilities.runOnUIThread { callback.onFailure(ErrorCode.T_ME_PROXY_UNSUPPORTED, null) }
            return
        }
        Utilities.globalQueue.postRunnable {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://t.me/$cleanUsername")
                connection = when (proxyResolution) {
                    is ProxyResolution.UseProxy -> url.openConnection(proxyResolution.proxy) as HttpURLConnection
                    ProxyResolution.Direct -> url.openConnection() as HttpURLConnection
                    ProxyResolution.Unsupported -> return@postRunnable
                }
                connection.connectTimeout = T_ME_TIMEOUT_MS
                connection.readTimeout = T_ME_TIMEOUT_MS
                connection.instanceFollowRedirects = true
                connection.requestMethod = "GET"
                connection.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")

                val code = connection.responseCode
                if (code !in 200..299) {
                    AndroidUtilities.runOnUIThread {
                        callback.onFailure(ErrorCode.T_ME_FAILED, "HTTP $code")
                    }
                    return@postRunnable
                }

                val html = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    val buf = CharArray(4096)
                    var total = 0
                    while (total < 131072) {
                        val read = reader.read(buf)
                        if (read <= 0) break
                        sb.append(buf, 0, read)
                        total += read
                    }
                    sb.toString()
                }

                val name = parseTMeTitle(html, cleanUsername)
                if (name.isNullOrEmpty()) {
                    AndroidUtilities.runOnUIThread {
                        callback.onFailure(ErrorCode.T_ME_FAILED, null)
                    }
                    return@postRunnable
                }

                val result = Result(
                    firstName = name,
                    lastName = "",
                    fullName = name,
                    source = Source.T_ME,
                    sourceLabel = "t.me",
                    fetchedAt = System.currentTimeMillis()
                )
                putCache(userId, result)
                AndroidUtilities.runOnUIThread { callback.onSuccess(result) }
            } catch (e: Exception) {
                FileLog.e(e)
                AndroidUtilities.runOnUIThread {
                    callback.onFailure(ErrorCode.T_ME_FAILED, e.message)
                }
            } finally {
                try {
                    connection?.disconnect()
                } catch (_: Exception) {
                }
            }
        }
    }

    @JvmStatic
    fun fetchFromBot(
        account: Int,
        userId: Long,
        botUsernameRaw: String?,
        deleteTempMessages: Boolean,
        callback: Callback
    ) {
        val cleanBot = normalizeBotUsername(botUsernameRaw)
        if (!botUsernameValidRegex.matches(cleanBot)) {
            AndroidUtilities.runOnUIThread { callback.onFailure(ErrorCode.INVALID_BOT_USERNAME, null) }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastBotQueryAt < BOT_COOLDOWN_MS) {
            AndroidUtilities.runOnUIThread { callback.onFailure(ErrorCode.BOT_COOLDOWN, null) }
            return
        }
        if (!botQueryInFlight.compareAndSet(false, true)) {
            AndroidUtilities.runOnUIThread { callback.onFailure(ErrorCode.BOT_BUSY, null) }
            return
        }
        lastBotQueryAt = now

        AndroidUtilities.runOnUIThread {
            val messagesController = MessagesController.getInstance(account)
            val existing = messagesController.getUserOrChat(cleanBot)
            if (existing is TLGen_User && existing.bot) {
                sendBotInfoQuery(account, userId, existing, cleanBot, deleteTempMessages, callback)
                return@runOnUIThread
            }

            val req = TLMethod_contacts_resolveUsername()
            req.username = cleanBot
            ConnectionsManager.getInstance(account).sendRequest(req) { response, error ->
                AndroidUtilities.runOnUIThread {
                    if (error != null || response !is TLGen_contacts_ResolvedPeer) {
                        botQueryInFlight.set(false)
                        callback.onFailure(ErrorCode.BOT_RESOLVE_FAILED, error?.text)
                        return@runOnUIThread
                    }
                    messagesController.putUsers(response.users, false)
                    val botUser = response.users.firstOrNull { it != null && it.bot }
                    if (botUser == null) {
                        botQueryInFlight.set(false)
                        callback.onFailure(ErrorCode.BOT_RESOLVE_FAILED, null)
                        return@runOnUIThread
                    }
                    sendBotInfoQuery(account, userId, botUser, cleanBot, deleteTempMessages, callback)
                }
            }
        }
    }

    @JvmStatic
    fun restoreContactName(
        account: Int,
        user: TLGen_User,
        result: Result,
        callback: RestoreCallback
    ) {
        val messagesController = MessagesController.getInstance(account)
        val inputUser = messagesController.getInputUser(user)
        if (inputUser == null) {
            AndroidUtilities.runOnUIThread { callback.onFailure(null) }
            return
        }

        val req = TLMethod_contacts_addContact()
        req.id = inputUser
        req.first_name = result.firstName
        req.last_name = result.lastName
        req.add_phone_privacy_exception = false
        val phone = user.phone.orEmpty()
        req.phone = if (phone.isNotEmpty() && !phone.startsWith("+")) "+$phone" else phone

        ConnectionsManager.getInstance(account).sendRequest(req) { response, error ->
            if (error != null || response !is TLGen_Updates) {
                AndroidUtilities.runOnUIThread { callback.onFailure(error?.text) }
                return@sendRequest
            }
            messagesController.processUpdates(response, false)
            val contactList = ArrayList<TLGen_Contact>(1)
            val newContact = TLGen_Contact()
            newContact.user_id = user.id
            contactList.add(newContact)
            MessagesStorage.getInstance(account).putContacts(contactList, false)

            AndroidUtilities.runOnUIThread {
                user.first_name = result.firstName
                user.last_name = result.lastName
                NotificationCenter.getInstance(account)
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_NAME)
                callback.onSuccess()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun sendBotInfoQuery(
        account: Int,
        targetUserId: Long,
        botUser: TLGen_User,
        cleanBotUsername: String,
        deleteTempMessages: Boolean,
        callback: Callback
    ) {
        val botDialogId = botUser.id
        val nc = NotificationCenter.getInstance(account)
        val finished = AtomicBoolean(false)
        val sentMessageIds = ArrayList<Int>()
        val commandText = "/info $targetUserId"

        lateinit var delegate: NotificationCenter.NotificationCenterDelegate
        val timeoutRunnable = Runnable {
            if (finished.compareAndSet(false, true)) {
                nc.removeObserver(delegate, NotificationCenter.didReceiveNewMessages)
                nc.removeObserver(delegate, NotificationCenter.messageReceivedByServer)
                botQueryInFlight.set(false)
                deleteMessagesIfNeeded(account, botDialogId, sentMessageIds, deleteTempMessages)
                callback.onFailure(ErrorCode.BOT_TIMEOUT, null)
            }
        }

        delegate = NotificationCenter.NotificationCenterDelegate { id, _, args ->
            if (finished.get()) return@NotificationCenterDelegate
            if (id == NotificationCenter.messageReceivedByServer) {
                if (args != null && args.size >= 3) {
                    val newMsgId = args[1] as? Int ?: return@NotificationCenterDelegate
                    val msg = args[2] as? TLRPC.Message ?: return@NotificationCenterDelegate
                    if (msg.peer_id != null && msg.peer_id.user_id == botUser.id && msg.message == commandText) {
                        sentMessageIds.add(newMsgId)
                    }
                }
                return@NotificationCenterDelegate
            }
            if (id == NotificationCenter.didReceiveNewMessages) {
                if (args == null || args.size < 2) return@NotificationCenterDelegate
                val did = args[0] as? Long ?: return@NotificationCenterDelegate
                if (did != botDialogId) return@NotificationCenterDelegate
                @Suppress("UNCHECKED_CAST")
                val messages = args[1] as? ArrayList<MessageObject> ?: return@NotificationCenterDelegate
                for (msgObj in messages) {
                    if (msgObj.isOutOwner) continue
                    val text = msgObj.messageText?.toString()?.trim().orEmpty()
                    if (text.isEmpty()) continue

                    val parsed = parseBotInfoReply(text, targetUserId) ?: continue
                    if (!finished.compareAndSet(false, true)) return@NotificationCenterDelegate

                    AndroidUtilities.cancelRunOnUIThread(timeoutRunnable)
                    nc.removeObserver(delegate, NotificationCenter.didReceiveNewMessages)
                    nc.removeObserver(delegate, NotificationCenter.messageReceivedByServer)
                    botQueryInFlight.set(false)

                    val toDelete = ArrayList(sentMessageIds)
                    if (msgObj.id > 0) {
                        toDelete.add(msgObj.id)
                    }
                    deleteMessagesIfNeeded(account, botDialogId, toDelete, deleteTempMessages)
                    if (deleteTempMessages && sentMessageIds.isEmpty()) {
                        scheduleLateSentMessageCleanup(account, botUser.id, botDialogId, commandText)
                    }

                    if (parsed.notFound) {
                        callback.onFailure(ErrorCode.BOT_NOT_FOUND, null)
                    } else {
                        val fullName = buildFullName(parsed.firstName, parsed.lastName)
                        val result = Result(
                            firstName = parsed.firstName,
                            lastName = parsed.lastName,
                            fullName = fullName,
                            source = Source.BOT,
                            sourceLabel = "@$cleanBotUsername",
                            fetchedAt = System.currentTimeMillis()
                        )
                        putCache(targetUserId, result)
                        callback.onSuccess(result)
                    }
                    return@NotificationCenterDelegate
                }
            }
        }

        nc.addObserver(delegate, NotificationCenter.didReceiveNewMessages)
        nc.addObserver(delegate, NotificationCenter.messageReceivedByServer)
        AndroidUtilities.runOnUIThread(timeoutRunnable, BOT_TIMEOUT_MS)

        SendMessagesHelper.getInstance(account).sendMessage(
            SendMessagesHelper.SendMessageParams.of(
                commandText,
                botDialogId,
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                true,
                0,
                0,
                null,
                false
            )
        )
    }

    @Suppress("DEPRECATION")
    private fun scheduleLateSentMessageCleanup(
        account: Int,
        botUserId: Long,
        botDialogId: Long,
        commandText: String
    ) {
        val nc = NotificationCenter.getInstance(account)
        val cleaned = AtomicBoolean(false)
        lateinit var lateDelegate: NotificationCenter.NotificationCenterDelegate
        val expireRunnable = Runnable {
            if (cleaned.compareAndSet(false, true)) {
                nc.removeObserver(lateDelegate, NotificationCenter.messageReceivedByServer)
            }
        }
        lateDelegate = NotificationCenter.NotificationCenterDelegate { id, _, args ->
            if (id != NotificationCenter.messageReceivedByServer || cleaned.get()) return@NotificationCenterDelegate
            if (args == null || args.size < 3) return@NotificationCenterDelegate
            val newMsgId = args[1] as? Int ?: return@NotificationCenterDelegate
            val msg = args[2] as? TLRPC.Message ?: return@NotificationCenterDelegate
            if (msg.peer_id != null && msg.peer_id.user_id == botUserId && msg.message == commandText) {
                if (cleaned.compareAndSet(false, true)) {
                    AndroidUtilities.cancelRunOnUIThread(expireRunnable)
                    nc.removeObserver(lateDelegate, NotificationCenter.messageReceivedByServer)
                    val ids = ArrayList<Int>(1)
                    ids.add(newMsgId)
                    deleteMessagesIfNeeded(account, botDialogId, ids, true)
                }
            }
        }
        nc.addObserver(lateDelegate, NotificationCenter.messageReceivedByServer)
        AndroidUtilities.runOnUIThread(expireRunnable, LATE_DELETE_WINDOW_MS)
    }

    private fun deleteMessagesIfNeeded(
        account: Int,
        botDialogId: Long,
        messageIds: ArrayList<Int>,
        deleteTempMessages: Boolean
    ) {
        if (!deleteTempMessages || messageIds.isEmpty()) return
        val idsCopy = ArrayList(messageIds)
        AndroidUtilities.runOnUIThread({
            try {
                MessagesController.getInstance(account).deleteMessages(idsCopy, null, null, botDialogId, 0, true, 0)
            } catch (e: Exception) {
                FileLog.e(e)
            }
        }, 300)
    }

    private fun putCache(userId: Long, result: Result) {
        if (cache.size >= CACHE_MAX_ENTRIES) {
            val now = System.currentTimeMillis()
            for ((k, v) in cache) {
                if (now - v.fetchedAt > CACHE_TTL_MS) {
                    cache.remove(k)
                }
            }
            if (cache.size >= CACHE_MAX_ENTRIES) {
                val oldestKey = cache.entries.minByOrNull { it.value.fetchedAt }?.key
                if (oldestKey != null) {
                    cache.remove(oldestKey)
                }
            }
        }
        cache[userId] = result
    }

    private data class ParsedBotReply(
        val firstName: String,
        val lastName: String,
        val notFound: Boolean
    )

    private fun parseBotInfoReply(text: String, targetUserId: Long): ParsedBotReply? {
        val idMatch = idLineRegex.find(text)
        if (idMatch != null) {
            val foundId = idMatch.groupValues[1].toLongOrNull()
            if (foundId != null && foundId != targetUserId) {
                return null
            }
        }

        val firstName = firstNameRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        val lastName = lastNameRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        if (firstName.isNotEmpty() || lastName.isNotEmpty()) {
            return ParsedBotReply(firstName = firstName, lastName = lastName, notFound = false)
        }

        val lower = text.lowercase()
        val looksLikeNotFound =
            lower.contains("don't know") ||
                lower.contains("not found") ||
                lower.contains("couldn't find") ||
                lower.contains("could not find") ||
                lower.contains("no user") ||
                lower.contains("invalid") ||
                lower.contains("找不到") ||
                lower.contains("未找到") ||
                lower.contains("不存在")
        if (looksLikeNotFound) {
            return ParsedBotReply(firstName = "", lastName = "", notFound = true)
        }
        return null
    }

    private fun parseTMeTitle(html: String, username: String): String? {
        val match = tMeTitleRegex.find(html) ?: return null
        val inner = match.groupValues[1]
        val plain = HtmlCompat.fromHtml(inner, HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace('\u00A0', ' ')
            .trim()
        if (plain.isEmpty()) return null
        if (plain.equals("Telegram: Contact @$username", ignoreCase = true)) return null
        if (plain.equals("@$username", ignoreCase = true)) return null
        return plain
    }

    private fun resolveHttpProxy(): ProxyResolution {
        val enabled = MessagesController.getGlobalMainSettings().getBoolean("proxy_enabled", false)
        if (!enabled) return ProxyResolution.Direct
        val info = SharedConfig.currentProxy ?: return ProxyResolution.Direct
        val settings = info.settings
        if (settings.type != ProxySettings.Type.SOCKS5) {
            return ProxyResolution.Unsupported
        }
        if (TextUtils.isEmpty(settings.address) || settings.port <= 0) {
            return ProxyResolution.Unsupported
        }
        if (!TextUtils.isEmpty(settings.user) || !TextUtils.isEmpty(settings.password)) {
            return ProxyResolution.Unsupported
        }
        return ProxyResolution.UseProxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress(settings.address, settings.port)))
    }

    private fun buildFullName(firstName: String?, lastName: String?): String {
        val f = firstName?.trim().orEmpty()
        val l = lastName?.trim().orEmpty()
        return when {
            f.isNotEmpty() && l.isNotEmpty() -> "$f $l"
            f.isNotEmpty() -> f
            else -> l
        }
    }
}
