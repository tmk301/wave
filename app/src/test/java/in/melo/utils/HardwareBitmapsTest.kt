/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareBitmapsTest {
    @Test
    fun disablesHardwareBitmapsOnAndroid8And9RegardlessOfAbi() {
        val armAbis = arrayOf("arm64-v8a", "armeabi-v7a")
        val samsungPieFingerprint = "samsung/b0qxxx/b0q:9/TP1A.220624.014/S908EXXS2BWA2:user/release-keys"
        assertFalse(HardwareBitmaps.isSafe(26, armAbis, samsungPieFingerprint, "qcom", "SM-S908E"))
        assertFalse(HardwareBitmaps.isSafe(27, armAbis, samsungPieFingerprint, "qcom", "SM-S908E"))
        assertFalse(HardwareBitmaps.isSafe(28, armAbis, samsungPieFingerprint, "qcom", "SM-S908E"))
    }

    @Test
    fun disablesHardwareBitmapsOnX86AndEmulatorsEvenOnNewerAndroid() {
        assertFalse(HardwareBitmaps.isSafe(34, arrayOf("x86_64", "arm64-v8a"), "google/panther/panther:14/release", "qcom", "Pixel 7"))
        assertFalse(HardwareBitmaps.isSafe(34, arrayOf("x86"), "google/panther/panther:14/release", "qcom", "Pixel 7"))
        assertFalse(HardwareBitmaps.isSafe(34, arrayOf("arm64-v8a"), "google/panther/panther:14/release", "ranchu", "Pixel 7"))
        assertFalse(HardwareBitmaps.isSafe(34, arrayOf("arm64-v8a"), "generic/sdk_gphone64/emu:14/release", "qcom", "sdk"))
    }

    @Test
    fun enablesHardwareBitmapsOnRealArmAndroid10PlusDevices() {
        val armAbis = arrayOf("arm64-v8a", "armeabi-v7a")
        assertTrue(HardwareBitmaps.isSafe(29, armAbis, "google/flame/flame:10/QQ3A/release-keys", "qcom", "Pixel 4"))
        assertTrue(HardwareBitmaps.isSafe(35, armAbis, "samsung/e3qxxx/e3q:15/AP3A/release-keys", "qcom", "SM-S928B"))
    }
}
