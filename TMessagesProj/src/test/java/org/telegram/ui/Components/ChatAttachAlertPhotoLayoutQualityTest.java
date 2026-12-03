package org.telegram.ui.Components;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.SharedConfig;

@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class ChatAttachAlertPhotoLayoutQualityTest {

    private Context context;
    private boolean prevDefault;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        ApplicationLoader.applicationContext = context;
        prevDefault = SharedConfig.photoHighQualityDefault;
        SharedConfig.photoHighQualityDefault = false;
        getMainConfig().edit().remove("photoHighQualityDefault").commit();
    }

    @After
    public void tearDown() {
        SharedConfig.photoHighQualityDefault = prevDefault;
        getMainConfig().edit().remove("photoHighQualityDefault").commit();
    }

    @Test
    public void savePhotoHighQualityDefaultPersistsAndAppliesToNewPhotoEntry() {
        ChatAttachAlertPhotoLayout.savePhotoHighQualityDefault(true);

        assertTrue(SharedConfig.photoHighQualityDefault);
        assertTrue(getMainConfig().getBoolean("photoHighQualityDefault", false));
        MediaController.PhotoEntry nextEntry = new MediaController.PhotoEntry(0, 1, 0L, null, 0, false, 100, 100, 0L);
        assertTrue(nextEntry.isHighQuality());

        ChatAttachAlertPhotoLayout.savePhotoHighQualityDefault(false);

        assertFalse(SharedConfig.photoHighQualityDefault);
        assertFalse(getMainConfig().getBoolean("photoHighQualityDefault", true));
        MediaController.PhotoEntry standardEntry = new MediaController.PhotoEntry(0, 2, 0L, null, 0, false, 100, 100, 0L);
        assertFalse(standardEntry.isHighQuality());
    }

    private SharedPreferences getMainConfig() {
        return context.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
    }
}
