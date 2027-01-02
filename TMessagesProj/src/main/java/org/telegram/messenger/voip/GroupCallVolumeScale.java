package org.telegram.messenger.voip;

import java.util.Locale;

// Slider positions are linear in the selected unit. Playback always uses amplitude.
public enum GroupCallVolumeScale {
    PERCENT(2.0),
    DECIBELS(2.0),
    LOCAL_DECIBELS(Math.pow(10, 12.0 / 20));

    // Both dB scales exclude the lower endpoint and reserve the left edge for mute.
    private static final double MIN_DB = -26.0;
    private static final int UNITY_VOLUME = 10000;
    static final int MAX_SERVER_VOLUME = 2 * UNITY_VOLUME;
    // Use the first integer Telegram volume strictly above the lower endpoint.
    private static final int MIN_DB_VOLUME = (int) (Math.pow(10, MIN_DB / 20) * UNITY_VOLUME) + 1;

    final double maxGain;
    private final double maxDb;

    GroupCallVolumeScale(double maxGain) {
        this.maxGain = maxGain;
        maxDb = 20 * Math.log10(maxGain);
    }

    public static double fromServerVolume(int volume) {
        return volume / (double) UNITY_VOLUME;
    }

    public static int toServerVolume(double gain) {
        return (int) Math.round(gain * UNITY_VOLUME);
    }

    public double gainAt(double position) {
        // Reserve the very left edge for mute, independently of the lowest audible gain.
        if (position <= 0) {
            return 0;
        }
        if (position >= 1) {
            return maxGain;
        }
        if (this == PERCENT) {
            return fromServerVolume((int) (position * MAX_SERVER_VOLUME));
        }
        double db = MIN_DB + position * (maxDb - MIN_DB);
        // Both receive paths skip PCM scaling between 0.99 and 1.01.
        if (Math.abs(db) <= 0.10) {
            return 1;
        }
        if (this == LOCAL_DECIBELS) {
            db = Math.max(MIN_DB + 0.01, Math.round(db * 100) / 100.0);
            return Math.pow(10, db / 20);
        }
        // Quantize the preview to the exact value Telegram will receive.
        int volume = toServerVolume(Math.pow(10, db / 20));
        return fromServerVolume(Math.max(MIN_DB_VOLUME, volume));
    }

    public double positionOf(double gain) {
        if (gain <= 0) {
            return 0;
        }
        if (this == PERCENT) {
            return gain / maxGain;
        }
        return Math.max(0, (20 * Math.log10(gain) - MIN_DB) / (maxDb - MIN_DB));
    }

    public static int percent(double gain) {
        return gain > 0 ? Math.max(1, toServerVolume(gain) / 100) : 0;
    }

    public String format(double gain) {
        if (this == PERCENT) {
            return percent(gain) + "%";
        }
        if (gain <= 0) {
            return "−∞ dB";
        }
        // An incoming or previously selected gain can be below the editable range.
        double db = 20 * Math.log10(gain);
        if (db < MIN_DB) {
            return String.format(Locale.US, "< %.2f dB", MIN_DB);
        }
        return Math.round(db * 100) == 0 ? "0.00 dB" : String.format(Locale.US, "%+.2f dB", db);
    }
}
