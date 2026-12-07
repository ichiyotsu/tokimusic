package com.tokimusic.desktop.platform

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef.HWND
import java.awt.Window

/**
 * PLATFORM EFFECTS LAYER — Windows system backdrop (the only place Windows-specific
 * rendering lives; the TokiUI design code never calls this).
 *
 * TokiUI for Music rule (0138): blur-type effects use the operating system's capability
 * where one exists. On Windows 11 the window backdrop is DWM's Mica/Acrylic
 * (DwmSetWindowAttribute, DWMWA_SYSTEMBACKDROP_TYPE=38: 2=Mica, 3=Acrylic, 4=MicaAlt),
 * plus the immersive dark-mode flag (20) so the title bar follows the theme.
 * On any other OS, or if the call fails, this is a no-op and the app's own solid/veil
 * surfaces carry the design (the same fallback TokiUI uses when backdrop sampling is
 * unavailable on Android). Runtime behaviour on real Windows is verified by CI/manual
 * testing, not on this Linux VM.
 */
object WindowBackdrop {
    private interface DwmApi : Library {
        fun DwmSetWindowAttribute(hwnd: HWND, attribute: Int, value: com.sun.jna.Pointer, size: Int): Int

        companion object {
            val INSTANCE: DwmApi? by lazy {
                runCatching { Native.load("dwmapi", DwmApi::class.java) }.getOrNull()
            }
        }
    }

    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_SYSTEMBACKDROP_TYPE = 38
    private const val BACKDROP_MICA = 2
    private const val BACKDROP_ACRYLIC = 3

    /** Applies the system backdrop to the AWT window (Mica by default, as the app's base layer). */
    fun apply(window: Window, dark: Boolean, acrylic: Boolean = false) {
        if (!System.getProperty("os.name").orEmpty().contains("Windows")) return
        runCatching {
            val api = DwmApi.INSTANCE ?: return
            val hwnd = HWND(Native.getWindowPointer(window))
            val mem = com.sun.jna.Memory(4)
            mem.setInt(0, if (dark) 1 else 0)
            api.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, mem, 4)
            mem.setInt(0, if (acrylic) BACKDROP_ACRYLIC else BACKDROP_MICA)
            api.DwmSetWindowAttribute(hwnd, DWMWA_SYSTEMBACKDROP_TYPE, mem, 4)
        }
    }
}
