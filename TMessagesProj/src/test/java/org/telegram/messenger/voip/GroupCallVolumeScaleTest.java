package org.telegram.messenger.voip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.voip.GroupCallVolumeScale.DECIBELS;
import static org.telegram.messenger.voip.GroupCallVolumeScale.LOCAL_DECIBELS;
import static org.telegram.messenger.voip.GroupCallVolumeScale.PERCENT;
import static org.telegram.messenger.voip.GroupCallVolumeScale.toServerVolume;

import org.junit.Test;

// Cover the slider independently of Android view sizes and native audio devices.
public class GroupCallVolumeScaleTest {
    @Test
    public void onlyLocalDecibelsExtendTheRange() {
        assertEquals(PERCENT, new GroupCallVolume(true, false).scale);
        assertEquals(PERCENT, new GroupCallVolume(false, false).scale);
        assertEquals(DECIBELS, new GroupCallVolume(false, true).scale);
        assertEquals(LOCAL_DECIBELS, new GroupCallVolume(true, true).scale);
        assertEquals(2, PERCENT.gainAt(1), 0);
        assertEquals(2, DECIBELS.gainAt(1), 0);
        assertEquals(3.9810717055, LOCAL_DECIBELS.gainAt(1), 1e-9);
    }

    @Test
    public void percentKeepsTheLinearAmplitudeMapping() {
        assertEquals("0%", PERCENT.format(0));
        assertEquals("1%", PERCENT.format(0.0001));
        assertEquals("50%", PERCENT.format(PERCENT.gainAt(0.25)));
        assertEquals(1, PERCENT.gainAt(0.5), 0);
        assertEquals("200%", PERCENT.format(PERCENT.gainAt(1)));
        for (int volume = 0; volume <= 20000; volume++) {
            double gain = GroupCallVolumeScale.fromServerVolume(volume);
            assertEquals(volume, toServerVolume(gain));
        }
    }

    @Test
    public void formatsSignedDecibelsAndSeparatesMuteFromQuietGains() {
        assertEquals("−∞ dB", LOCAL_DECIBELS.format(0));
        // Telegram volume 501 falls just below -26 dB, while 502 is selectable.
        assertEquals("< -26.00 dB", DECIBELS.format(0.0501));
        assertEquals(502, toServerVolume(DECIBELS.gainAt(0.000001)));
        assertEquals("-25.99 dB", LOCAL_DECIBELS.format(LOCAL_DECIBELS.gainAt(0.000001)));
        assertEquals("-25.99 dB", DECIBELS.format(DECIBELS.gainAt(0.000001)));
        assertEquals("-12.25 dB", LOCAL_DECIBELS.format(LOCAL_DECIBELS.gainAt(13.75 / 38)));
        assertEquals("0.00 dB", DECIBELS.format(0.9999));
        assertEquals("0.00 dB", DECIBELS.format(1.0001));
        assertEquals("+3.99 dB", LOCAL_DECIBELS.format(LOCAL_DECIBELS.gainAt(29.99 / 38)));
        assertEquals("+6.02 dB", DECIBELS.format(DECIBELS.gainAt(1)));
        assertEquals("+12.00 dB", LOCAL_DECIBELS.format(LOCAL_DECIBELS.gainAt(1)));
    }

    @Test
    public void equalDistancesInDbMultiplyAmplitudeAndUnitySnaps() {
        // Unity is 26 dB above the start of the 38 dB local range.
        assertEquals(26.0 / 38, LOCAL_DECIBELS.positionOf(1), 1e-12);
        assertEquals(26.0 / (26 + 20 * Math.log10(2)), DECIBELS.positionOf(1), 1e-12);
        assertEquals(1, LOCAL_DECIBELS.gainAt(25.92 / 38), 0);
        assertEquals(1, LOCAL_DECIBELS.gainAt(26.08 / 38), 0);
        assertEquals(0.1, LOCAL_DECIBELS.gainAt(6.0 / 38), 1e-12);
        double minusTen = LOCAL_DECIBELS.gainAt(16.0 / 38);
        assertEquals(minusTen / 0.1, 1.0 / minusTen, 1e-12);
        for (GroupCallVolumeScale scale : GroupCallVolumeScale.values()) {
            assertEquals(1, scale.gainAt(scale.positionOf(1)), 0);
            assertEquals(0, scale.gainAt(0), 0);
            assertEquals(0, scale.positionOf(0), 0);
        }
    }

    @Test
    public void syncedPreviewIsMonotonicAndExactlyRepresentable() {
        double previous = 0;
        for (int x = 1; x <= 10000; x++) {
            double gain = DECIBELS.gainAt(x / 10000.0);
            int volume = toServerVolume(gain);
            assertTrue(gain >= previous);
            assertTrue(volume >= 502 && volume <= 20000);
            assertEquals(gain, GroupCallVolumeScale.fromServerVolume(volume), 0);
            previous = gain;
        }
        assertEquals(20000, toServerVolume(previous));
    }
}
