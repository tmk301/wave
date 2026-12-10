/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveSettingsTest {
    @Test fun waveAiAndPrivacyDefaultsAreEnabled() {
        val defaults = AppSettings()
        assertTrue(defaults.aiRecommendationsEnabled)
        assertTrue(defaults.aiNewsSummaryEnabled)
        assertEquals("", defaults.waveApiCustomUrl)
    }

    @Test fun waveFieldsRoundTripThroughJson() {
        val customized = AppSettings(
            aiRecommendationsEnabled = false,
            aiNewsSummaryEnabled = false,
            waveApiCustomUrl = "https://wave-api.example.workers.dev",
        )
        val restored = AppSettings.fromJson(customized.toJson())
        assertFalse(restored.aiRecommendationsEnabled)
        assertFalse(restored.aiNewsSummaryEnabled)
        assertEquals("https://wave-api.example.workers.dev", restored.waveApiCustomUrl)
    }
}
