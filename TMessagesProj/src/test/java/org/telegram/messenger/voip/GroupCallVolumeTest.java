package org.telegram.messenger.voip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

// Exercise the call-scoped mix without an Android service or a live Telegram call.
public class GroupCallVolumeTest {
    // Telegram supplies integer volumes while the local mixer keeps linear amplitudes.
    private final GroupCallVolume session = new GroupCallVolume(true, false);

    @Test
    public void followsServerUntilEditedAndAgainAfterReset() {
        assertEquals(0.6, session.getGain(5, 6000), 0);
        session.setGain(5, 0.75);
        assertEquals(0.75, session.getGain(5, 14000), 0);
        assertEquals(1.4, session.getGain(-5, 14000), 0);
        session.reset(5);
        assertEquals(1.4, session.getGain(5, 14000), 0);
    }

    @Test
    public void unmuteRestoresPersonalGainOrLatestDefault() {
        session.setGain(5, 0.75);
        session.setGain(5, 0);
        assertEquals(0, session.getGain(5, 14000), 0);
        session.unmute(5);
        assertEquals(0.75, session.getGain(5, 14000), 0);
        session.setGain(-5, 0);
        session.unmute(-5);
        assertEquals(1.4, session.getGain(-5, 14000), 0);
    }

    @Test
    public void positiveGainUnmutesAndRejoinDropsOverrides() {
        session.setGain(5, 0);
        session.setGain(5, 2);
        assertFalse(session.isMuted(5));
        assertEquals(2, session.getGain(5, 10000), 0);
        assertEquals(1, new GroupCallVolume(true, false).getGain(5, 10000), 0);
    }

    @Test
    public void muteUnmuteAndVolumeEditsAreBlockedForOthers() {
        assertTrue(session.blocksEdit(false, true, null));
        assertTrue(session.blocksEdit(false, false, null));
        assertTrue(session.blocksEdit(false, false, 10000));
        assertTrue(session.blocksEdit(false, null, 0));
        assertTrue(session.blocksEdit(false, null, 17000));
        assertFalse(session.blocksEdit(true, true, null));
        assertFalse(session.blocksEdit(true, false, null));
        assertFalse(session.blocksEdit(false, null, null));
        assertFalse(new GroupCallVolume(false, false).blocksEdit(false, false, 10000));
    }

    // A scale switch must not resurrect a loud override on unmute or another switch.
    @Test
    public void switchingUnitsCapsOverridesButPreservesMuteAndFollowing() {
        GroupCallVolume db = session.withDecibels(true);
        db.setGain(1, db.scale.gainAt(1));
        db.setGain(2, 3);
        db.setGain(2, 0);
        db.setGain(3, 0);
        db.setGain(4, 1);
        db.setGain(5, 0.001);
        GroupCallVolume percent = db.withDecibels(false);
        assertNotSame(db, percent);
        assertTrue(percent.localOnly);
        assertEquals(2, percent.getGain(1, 10000), 0);
        assertTrue(percent.isMuted(2));
        assertEquals(0, percent.getGain(2, 10000), 0);
        percent.unmute(2);
        percent.unmute(3);
        assertEquals(2, percent.getGain(2, 10000), 0);
        assertFalse(percent.hasOverride(3));
        assertEquals(1, percent.getGain(4, 5500), 0);
        assertEquals(0.001, percent.getGain(5, 5500), 0);
        assertEquals(2, percent.withDecibels(true).getGain(1, 10000), 0);
        assertTrue(db.isMuted(2));
        db.unmute(2);
        assertEquals(3, db.getGain(2, 10000), 0);
    }

    @Test
    public void extendedGainsCannotBeSent() {
        GroupCallVolume synced = new GroupCallVolume(false, true);
        assertTrue(synced.blocksEdit(false, null, 20001));
        assertTrue(synced.blocksEdit(false, false, 39811));
        assertTrue(synced.blocksEdit(false, null, 0));
        assertFalse(synced.blocksEdit(false, null, 1));
        assertFalse(synced.blocksEdit(false, null, 20000));
        assertFalse(synced.blocksEdit(false, true, null));
        assertTrue(session.withDecibels(true).blocksEdit(false, null, 20000));
    }
}
