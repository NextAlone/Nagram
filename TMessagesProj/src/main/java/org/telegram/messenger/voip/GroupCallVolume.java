package org.telegram.messenger.voip;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

// One instance per call and mode. Never write personal gain back to the shared TL participant.
public final class GroupCallVolume {
    public final boolean localOnly;
    // Keep local amplitudes independent of Telegram's integer volume range.
    public final GroupCallVolumeScale scale;
    private final HashMap<Long, Double> gains = new HashMap<>();
    private final HashSet<Long> muted = new HashSet<>();

    GroupCallVolume(boolean localOnly, boolean decibels) {
        this.localOnly = localOnly;
        scale = !decibels ? GroupCallVolumeScale.PERCENT :
                localOnly ? GroupCallVolumeScale.LOCAL_DECIBELS : GroupCallVolumeScale.DECIBELS;
    }

    GroupCallVolume withDecibels(boolean decibels) {
        // Invalidate open gestures and cap even the gains saved behind a mute.
        GroupCallVolume next = new GroupCallVolume(localOnly, decibels);
        for (Map.Entry<Long, Double> entry : gains.entrySet()) {
            next.setGain(entry.getKey(), entry.getValue());
        }
        next.muted.addAll(muted);
        return next;
    }

    boolean hasOverride(long peerId) {
        return gains.containsKey(peerId) || muted.contains(peerId);
    }

    public boolean isMuted(long peerId) {
        return muted.contains(peerId);
    }

    double getGain(long peerId, int serverVolume) {
        if (isMuted(peerId)) {
            return 0;
        }
        Double local = gains.get(peerId);
        return local != null ? local : GroupCallVolumeScale.fromServerVolume(serverVolume);
    }

    void setGain(long peerId, double gain) {
        // Zero preserves the previous gain, including the absence of an override.
        if (gain == 0) {
            muted.add(peerId);
        } else {
            muted.remove(peerId);
            gains.put(peerId, Math.min(gain, scale.maxGain));
        }
    }

    void unmute(long peerId) {
        muted.remove(peerId);
    }

    void reset(long peerId) {
        muted.remove(peerId);
        gains.remove(peerId);
    }

    boolean blocksEdit(boolean self, Boolean mute, Integer volume) {
        // Explicit unmute and combined mute/volume requests also change server state.
        if (localOnly && !self && (mute != null || volume != null)) {
            return true;
        }
        // Mute has its own field. Extended gains must never reach an RPC.
        return volume != null && (volume < 1 || volume > GroupCallVolumeScale.MAX_SERVER_VOLUME);
    }
}
