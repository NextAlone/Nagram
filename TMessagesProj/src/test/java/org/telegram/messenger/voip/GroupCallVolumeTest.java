package org.telegram.messenger.voip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

// Exercise the call-scoped mix without an Android service or a live Telegram call.
public class GroupCallVolumeTest {
    private final GroupCallVolume session = new GroupCallVolume(true);

    @Test
    public void followsServerUntilEditedAndAgainAfterReset() {
        assertEquals(6000, session.get(5, 6000));
        session.set(5, 7500);
        assertEquals(7500, session.get(5, 14000));
        assertEquals(14000, session.get(-5, 14000));
        session.reset(5);
        assertEquals(14000, session.get(5, 14000));
    }

    @Test
    public void unmuteRestoresPersonalGainOrLatestDefault() {
        session.set(5, 7500);
        session.set(5, 0);
        assertEquals(0, session.get(5, 14000));
        session.unmute(5);
        assertEquals(7500, session.get(5, 14000));
        session.set(-5, 0);
        session.unmute(-5);
        assertEquals(14000, session.get(-5, 14000));
    }

    @Test
    public void positiveGainUnmutesAndRejoinDropsOverrides() {
        session.set(5, 0);
        session.set(5, 20000);
        assertFalse(session.isMuted(5));
        assertEquals(20000, session.get(5, 10000));
        assertEquals(10000, new GroupCallVolume(true).get(5, 10000));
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
        assertFalse(new GroupCallVolume(false).blocksEdit(false, false, 10000));
    }
}
