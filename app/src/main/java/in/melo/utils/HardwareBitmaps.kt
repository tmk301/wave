/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import android.os.Build

/**
 * Hardware bitmaps (`Bitmap.Config.HARDWARE`) are unsafe on Android 8–9 (`API < 29`), where
 * `SkiaOpenGLPipeline::allocateHardwareBitmap` wraps `glGenTextures` in
 * `GlesErrorCheckWrapper::assertNoErrors` (`LOG_ALWAYS_FATAL` -> `SIGABRT`) whenever any prior
 * OpenGL ES call on `RenderThread` (such as Skia dual-source blending on GLES translators or
 * budget drivers) left `GL_INVALID_ENUM (0x500)` in `glGetError()`, and on x86/emulator OpenGL
 * ES translators (`emuglGLESv2_enc`).
 */
object HardwareBitmaps {
    val allow: Boolean by lazy {
        isSafe(
            sdkInt = Build.VERSION.SDK_INT,
            abis = Build.SUPPORTED_ABIS ?: emptyArray(),
            fingerprint = Build.FINGERPRINT.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            model = Build.MODEL.orEmpty(),
        )
    }

    internal fun isSafe(
        sdkInt: Int,
        abis: Array<String>,
        fingerprint: String,
        hardware: String,
        model: String,
    ): Boolean {
        if (sdkInt < Build.VERSION_CODES.Q) return false
        if (abis.any { it.startsWith("x86", ignoreCase = true) }) return false
        val hw = hardware.lowercase()
        if ("ranchu" in hw || "goldfish" in hw || "vbox" in hw || "ttvm" in hw || "nox" in hw) return false
        val fp = fingerprint.lowercase()
        if ("generic" in fp || "emulator" in fp || "sdk_gphone" in fp || "vbox" in fp) return false
        val mdl = model.lowercase()
        if ("emulator" in mdl || "android sdk" in mdl) return false
        return true
    }
}
