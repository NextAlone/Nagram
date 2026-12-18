package org.telegram.messenger.voip;

import java.util.HashMap;
import java.util.HashSet;

// One instance per call and mode. Never write personal gain back to the shared TL participant.
public final class GroupCallVolume {
    public final boolean localOnly;
    private final HashMap<Long, Integer> volumes = new HashMap<>();
    private final HashSet<Long> muted = new HashSet<>();

    GroupCallVolume(boolean localOnly) {
        this.localOnly = localOnly;
    }

    boolean hasOverride(long peerId) {
        return volumes.containsKey(peerId) || muted.contains(peerId);
    }

    public boolean isMuted(long peerId) {
        return muted.contains(peerId);
    }

    int get(long peerId, int serverVolume) {
        if (isMuted(peerId)) {
            return 0;
        }
        Integer local = volumes.get(peerId);
        return local != null ? local : serverVolume;
    }

    void set(long peerId, int volume) {
        // Zero preserves the previous gain, including the absence of an override.
        if (volume == 0) {
            muted.add(peerId);
        } else {
            muted.remove(peerId);
            volumes.put(peerId, volume);
        }
    }

    void unmute(long peerId) {
        muted.remove(peerId);
    }

    void reset(long peerId) {
        muted.remove(peerId);
        volumes.remove(peerId);
    }

    boolean blocksEdit(boolean self, Boolean mute, Integer volume) {
        // Explicit unmute and combined mute/volume requests also change server state.
        return localOnly && !self && (mute != null || volume != null);
    }
}
