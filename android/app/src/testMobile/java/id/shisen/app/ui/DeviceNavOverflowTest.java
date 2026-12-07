package id.shisen.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import id.shisen.app.ui.home.MainActivity;
import id.shisen.app.util.AppSettings;

/** Memverifikasi filter menu overflow docked navbar agar tidak menduplikasi tab utama di alt layout. */
public class DeviceNavOverflowTest {

    @Test
    public void bottomDockModeHidesPrimaryDockTabsAndKeepsOverflowOnly() {
        assertFalse(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.MUSIM.name()));
        assertFalse(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.JADWAL.name()));
        assertFalse(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.KATALOG.name()));
        assertFalse(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.FAVORIT.name()));

        assertTrue(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.AIRING.name()));
        assertTrue(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.RIWAYAT.name()));
        assertTrue(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.GENRE.name()));
        assertTrue(AppSettings.isTabShownInFoldedMenu(true, MainActivity.MainTab.PENGATURAN.name()));
    }

    @Test
    public void originalFabModeShowsAllTabs() {
        for (MainActivity.MainTab tab : MainActivity.MainTab.values()) {
            assertTrue(AppSettings.isTabShownInFoldedMenu(false, tab.name()));
        }
    }
}
