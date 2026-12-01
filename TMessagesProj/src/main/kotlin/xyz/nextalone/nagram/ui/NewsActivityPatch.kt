package xyz.nextalone.nagram.ui

import org.telegram.messenger.MessageObject
import org.telegram.messenger.MessagesController
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC

/**
 * News 数据源替换补丁。
 *
 * 为 true 时，For you、Added 和搜索都改用 messages.searchGlobal，
 * 不再请求 feed.getForYou、feed.getFeed 和 feed.readFeed。
 * 频道范围由 broadcasts_only 限制为广播频道，folder_id 固定为 0。
 */
object NewsActivityPatch {
    /** messages.searchGlobal 的下一页游标。 */
    class NewsCursor(
        @JvmField val rate: Int,
        @JvmField val id: Int,
        @JvmField val peer: Long
    )

    /** 一次 messages.searchGlobal 响应解析后的结果。 */
    class NewsResult(
        @JvmField val messages: ArrayList<TLRPC.Message>,
        @JvmField val users: ArrayList<TLRPC.User>,
        @JvmField val chats: ArrayList<TLRPC.Chat>,
        @JvmField val cursor: NewsCursor?
    )

    @JvmStatic
    fun createNewsRequest(
        account: Int,
        query: String,
        limit: Int,
        refresh: Boolean,
        cursor: NewsCursor?
    ): TLRPC.TL_messages_searchGlobal {
        val request = TLRPC.TL_messages_searchGlobal()
        request.broadcasts_only = true
        request.q = query
        request.filter = TLRPC.TL_inputMessagesFilterEmpty()
        // folder_id 由 flags 的 bit 0 控制。
        request.flags = request.flags or 1
        request.folder_id = 0
        request.limit = limit
        val active = if (refresh) null else cursor
        if (active != null) {
            request.offset_rate = active.rate
            request.offset_id = active.id
            request.offset_peer = MessagesController.getInstance(account).getInputPeer(active.peer)
                ?: TLRPC.TL_inputPeerEmpty()
        } else {
            request.offset_peer = TLRPC.TL_inputPeerEmpty()
        }
        return request
    }

    @JvmStatic
    fun isMessagesResponse(response: TLObject?): Boolean {
        return response is TLRPC.messages_Messages
    }

    @JvmStatic
    fun parseNewsResult(response: TLObject?): NewsResult? {
        val result = response as? TLRPC.messages_Messages ?: return null
        val last = result.messages.lastOrNull()
        return NewsResult(
            result.messages,
            result.users,
            result.chats,
            if (last == null) {
                null
            } else {
                NewsCursor(result.next_rate, last.id, MessageObject.getPeerId(last.peer_id))
            }
        )
    }
}
