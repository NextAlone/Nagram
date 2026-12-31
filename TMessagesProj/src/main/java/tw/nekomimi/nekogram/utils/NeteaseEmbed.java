package tw.nekomimi.nekogram.utils;

import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;

public class NeteaseEmbed {

    public static boolean isNeteaseWebPage(String url) {
        return url != null && url.startsWith("music.163.com/");
    }

    public static String getNeteaseAlbumId(String url) {
        if (url.contains("album")) {
            return url.replace("music.163.com/album?id=", "");
        }
        return null;
    }

    public static String getNeteaseAlbumEmbed(String id) {
        return "https://music.163.com/outchain/player?type=1&auto=1&id=" + id;
    }

    public static String getNeteaseSongId(String url) {
        if (url.contains("song")) {
            return url.replace("music.163.com/song?id=", "");
        }
        return null;
    }

    public static String getNeteaseSongEmbed(String id) {
        return "https://music.163.com/outchain/player?type=2&auto=1&id=" + id;
    }

    public static void fixWebPage(TLGen_WebPage webpage) {
        if (!(webpage instanceof TLGen_WebPage_webPage)) {
            return;
        }
        TLGen_WebPage_webPage page = (TLGen_WebPage_webPage) webpage;
        if (!isNeteaseWebPage(page.display_url)) {
            return;
        }
        String albumId = getNeteaseAlbumId(page.display_url);
        String songId = getNeteaseSongId(page.display_url);
        if (albumId != null) {
            page.embed_url = getNeteaseAlbumEmbed(albumId);
            page.embed_type = "iframe";
            page.embed_width = 300;
            page.embed_height = 380;
        }
        if (songId != null) {
            page.embed_url = getNeteaseSongEmbed(songId);
            page.embed_type = "iframe";
            page.embed_width = 300;
            page.embed_height = 380;
        }
    }
}
