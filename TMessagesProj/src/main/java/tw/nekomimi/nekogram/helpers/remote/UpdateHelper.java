package tw.nekomimi.nekogram.helpers.remote;

import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.BuildConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import tw.nekomimi.nekogram.NekoXConfig;

public class UpdateHelper extends BaseRemoteHelper {
    private static final class InstanceHolder {
        private static final UpdateHelper instance = new UpdateHelper();
    }

    public static UpdateHelper getInstance() {
        return InstanceHolder.instance;
    }

    private boolean updateAlways = false;

    @Override
    protected void onError(String text, Delegate delegate) {
        delegate.onTLResponse(null, text);
    }

    @Override
    protected String getTag() {
        return NekoXConfig.autoUpdateReleaseChannel >= 2 ? "updatetest" : "updatev2";
    }

    private static void addAppUpdateFlag(TLGen_help_AppUpdate_appUpdate update, int flag) {
        try {
            Field flagsField = TLGen_help_AppUpdate_appUpdate.class.getDeclaredField("flags");
            flagsField.setAccessible(true);
            flagsField.setInt(update, flagsField.getInt(update) | flag);
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("ConstantConditions")
    private int getPreferredAbiFile(Map<String, Integer> files) {
        for (String abi : Build.SUPPORTED_ABIS) {
            if (files.containsKey(abi)) {
                return files.get(abi);
            }
        }
        return files.get("arm64-v8a");
    }

    private Map<String, Integer> jsonToMap(JSONObject obj) {
        Map<String, Integer> map = new HashMap<>();
        List<String> abis = new ArrayList<>();
        abis.add("armeabi-v7a");
        abis.add("arm64-v8a");

        try {
            for(var abi: abis) {
                map.put(abi, obj.getInt(abi));
            }
        } catch (JSONException ignored) {}
        return map;
    }

    private Update getShouldUpdateVersion(List<JSONObject> responses) {
        long currentVersion = BuildConfig.VERSION_CODE;
        long currentTimestamp = BuildConfig.BUILD_TIMESTAMP;
        Update ref = null;
        for (var string : responses) {
            try {
                int versionCode = string.getInt("version_code");
                long timestamp = string.getLong("timestamp");
                if (versionCode > currentVersion
                        || (versionCode == currentVersion && timestamp > currentTimestamp)
                        || updateAlways) {
                    if (updateAlways) {
                        updateAlways = false;
                    }
                    ref = new Update(
                            string.getBoolean("can_not_skip"),
                            string.getString("version"),
                            versionCode,
                            timestamp,
                            string.getInt("sticker"),
                            string.getInt("message"),
                            jsonToMap(string.getJSONObject("gcm")),
                            string.getString("url")
                    );
                    break;
                }
            } catch (JSONException ignored) {}
        }
        return ref;
    }

    private void getNewVersionMessagesCallback(Delegate delegate, Update json,
                                               HashMap<String, Integer> ids, TLObject response) {
        var update = new TLGen_help_AppUpdate_appUpdate();
        update.version = json.version;
        update.can_not_skip = json.canNotSkip;
        if (json.url != null) {
            update.url = json.url;
            addAppUpdateFlag(update, 4);
        }
        if (NekoXConfig.autoUpdateReleaseChannel == 0 && !update.can_not_skip) {
            delegate.onTLResponse(null, null);
            return;
        }
        if (response != null) {
            var res = (TLGen_messages_Messages) response;
            getMessagesController().removeDeletedMessagesFromArray(CHANNEL_METADATA_ID, res.messages);
            var messages = new HashMap<Integer, TLRPC.Message>();
            for (var message : res.messages) {
                messages.put(message.id, message);
            }

            if (ids.containsKey("file")) {
                var file = messages.get(ids.get("file"));
                if (file != null && file.media != null) {
                    update.document = file.media.document;
                    addAppUpdateFlag(update, 2);
                }
            }
            if (ids.containsKey("message")) {
                var message = messages.get(ids.get("message"));
                if (message != null) {
                    update.text = message.message;
                    update.entities = message.entities;
                }
            }
            if (ids.containsKey("sticker")) {
                var sticker = messages.get(ids.get("sticker"));
                if (sticker != null && sticker.media != null) {
                    update.sticker = sticker.media.document;
                    addAppUpdateFlag(update, 8);
                }
            }
        }
        delegate.onTLResponse(update, null);
    }

    @Override
    protected void onLoadSuccess(ArrayList<JSONObject> responses, Delegate delegate) {
        var update = getShouldUpdateVersion(responses);
        if (update == null) {
            delegate.onTLResponse(null, null);
            return;
        }

        var ids = new HashMap<String, Integer>();
        if (update.message != null) {
            ids.put("message", update.message);
        }
        if (update.sticker != null) {
            ids.put("sticker", update.sticker);
        }
        if (update.gcm != null) {
            ids.put("file", getPreferredAbiFile(update.gcm));
        }

        if (ids.isEmpty()) {
            getNewVersionMessagesCallback(delegate, update, null, null);
        } else {
            var req = new TLMethod_channels_getMessages();
            req.channel = getMessagesController().getInputChannel(CHANNEL_METADATA_ID);
            for (int id : ids.values()) {
                TLGen_InputMessage_inputMessageID input = new TLGen_InputMessage_inputMessageID();
                input.id = id;
                req.id.add(input);
            }
            getConnectionsManager().sendRequest(req, (response1, error1) -> {
                if (error1 == null) {
                    getNewVersionMessagesCallback(delegate, update, ids, response1);
                } else {
                    delegate.onTLResponse(null, error1.text);
                }
            });
        }
    }

    public void checkNewVersionAvailable(Delegate delegate) {
        checkNewVersionAvailable(delegate, false);
    }

    public void checkNewVersionAvailable(Delegate delegate, boolean updateAlways_) {
        updateAlways = updateAlways_;
        load(delegate);
    }

    public static class Update {
        public Boolean canNotSkip;
        public String version;
        public Integer versionCode;
        public Long timeStamp;
        public Integer sticker;
        public Integer message;
        public Map<String, Integer> gcm;
        public String url;

        public Update(Boolean canNotSkip, String version, int versionCode, long timeStamp, int sticker, int message, Map<String, Integer> gcm, String url) {
            this.canNotSkip = canNotSkip;
            this.version = version;
            this.versionCode = versionCode;
            this.timeStamp = timeStamp;
            this.sticker = sticker;
            this.message = message;
            this.gcm = gcm;
            this.url = url;
        }
    }
}
