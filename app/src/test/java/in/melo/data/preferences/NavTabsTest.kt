/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import `in`.melo.data.preferences.AppSettings.Companion.TAB_HOME
import `in`.melo.data.preferences.AppSettings.Companion.TAB_MOVIES
import `in`.melo.data.preferences.AppSettings.Companion.TAB_MUSIC
import `in`.melo.data.preferences.AppSettings.Companion.TAB_NEWS
import `in`.melo.data.preferences.AppSettings.Companion.TAB_PROFILE
import org.junit.Assert.assertEquals
import org.junit.Test

class NavTabsTest {
    @Test fun allFiveWaveTabsAreShownByDefault() {
        assertEquals(listOf(TAB_HOME, TAB_MUSIC, TAB_MOVIES, TAB_NEWS, TAB_PROFILE), AppSettings().navBarTabs())
    }

    @Test fun startFallsBackToTheFirstTabWhenTheChosenOneIsHidden() {
        val hidden = AppSettings(defaultTab = TAB_NEWS).withNavTabShown(TAB_NEWS, false)
        assertEquals(TAB_HOME, hidden.startTab())
        assertEquals(TAB_NEWS, hidden.withNavTabShown(TAB_NEWS, true).startTab())
    }

    @Test fun movingSwapsNeighboursAndStopsAtTheEnds() {
        val moved = AppSettings().withNavTabMoved(TAB_MOVIES, -1)
        assertEquals(listOf(TAB_HOME, TAB_MOVIES, TAB_MUSIC, TAB_NEWS, TAB_PROFILE), moved.navBarTabs())
        assertEquals(moved, moved.withNavTabMoved(TAB_HOME, -1))
    }

    @Test fun homeMusicAndProfileCannotBeHidden() {
        val s = AppSettings()
            .withNavTabShown(TAB_HOME, false)
            .withNavTabShown(TAB_MUSIC, false)
            .withNavTabShown(TAB_PROFILE, false)
        assertEquals(listOf(TAB_HOME, TAB_MUSIC, TAB_MOVIES, TAB_NEWS, TAB_PROFILE), s.navBarTabs())
    }

    @Test fun savedSettingsKeepTheBar() {
        val s = AppSettings().withNavTabMoved(TAB_NEWS, -1).withNavTabShown(TAB_MOVIES, false)
        assertEquals(s.navBarTabs(), AppSettings.fromJson(s.toJson()).navBarTabs())
    }
}
