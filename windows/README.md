# TokiMusic for Windows

Compose Multiplatform (Desktop/JVM) + Material 3 — the same Compose + MD3 stack as
the Android app, so the Windows UI follows TokiUI (spec: `../TokiUI for Music/`) with
the Android implementation's values copied item by item. Built in round 0138
(2026-12-07); the previous WinUI 3 skeleton was retired the same day (the user
directed: no WinUI 3, MD3 everywhere).

## Layout

The app mirrors the Android **Pad** layouts, driven by `ui/layout/LayoutMath.kt`:

| Window width | Tier | Form |
| --- | --- | --- |
| < 1000dp | Compact | single column, panes stack |
| 1000–1399dp | Pad | Pad layouts at base ratios (default 1100dp window opens here) |
| ≥ 1400dp | Wide | every clamp at its max, all info columns in full |

Playlist detail 1:4:5 from Home (covers rail) / 2:3:5 from Library, artist 5:5 with
the floating pill row, Library 4:6 master-detail, Mine sliding master-detail,
player 5:5 with controls exactly the cover's width, achievements 4:6.

## Data & playback

- Direct connection to NetEase (weapi/eapi), ported from the Android client
  (`data/api/NeteaseClient.kt` + `NeteaseCrypto.kt`); no self-hosted server.
  Cookie + device id persist in `~/.tokimusic-desktop/settings.properties`.
- Playback (0139 split): MP3 via JLayer (pure JVM) into `javax.sound.sampled`;
  FLAC and everything else via VLCJ/libVLC (no maintained pure-JVM FLAC decoder
  exists). Routing is by the resolved URL's extension (`player/PlaybackRoute.kt`);
  the Windows installers bundle the official libVLC binaries (LGPL) — see
  `src/main/resources/licenses/THIRD_PARTY_NOTICES.md`. Dev runs use a
  system-installed VLC via VLCJ's own discovery.
- App icon: the Android launcher icon (adaptive form flattened: white
  background + black music glyph), as `src/main/resources/icon.ico` /
  `icon.png`.
- Without a login (or when the API is unreachable) pages fall back to clearly
  labelled demo data.

## Platform effects

Blur-type effects use the OS where possible: the window backdrop is Windows 11
Mica/Acrylic via DWM (`platform/WindowBackdrop.kt`, JNA). In-app glass surfaces use
the TokiUI veil recipe (Compose Desktop cannot sample the backdrop portably) — the
same fallback Android uses when haze sampling is unavailable.

## Build

```text
gradle test                                   # unit tests (LayoutMath, YRC parser)
gradle run                                    # dev run
gradle packageReleaseExe packageReleaseMsi    # installers (Windows; Msi needs WiX)
```

CI: `.github/workflows/windows.yml` (windows-latest).
