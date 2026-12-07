# Third-party notices — TokiMusic for Windows

This application bundles or dynamically loads the third-party components
below. Their license texts are in this same folder.

## libVLC — LGPL-2.1 or later

The Windows installers bundle **libVLC** (VideoLAN, https://www.videolan.org/vlc/),
the multimedia library used to play FLAC and other formats the pure-JVM
decoder cannot handle. libVLC is licensed under the **GNU Lesser General
Public License, version 2.1 or later** (see `LGPL-2.1.txt`).

How it is used, in line with the LGPL:

- The bundled binaries (`app/vlc/libvlc.dll`, `libvlccore.dll` and the
  `plugins` folder inside the installed app) are the **official, unmodified**
  VLC 3.0.21 win64 binaries published by VideoLAN.
- The application loads libVLC **dynamically** at runtime (via JNA, through
  the VLCJ binding); it is not statically linked, and no part of libVLC was
  modified. You may replace those DLLs with a compatible libVLC build of
  your own and the application will use it.
- The corresponding source code is available from VideoLAN:
  https://download.videolan.org/pub/videolan/vlc/3.0.21/ (and
  https://code.videolan.org/videolan/vlc).

## VLCJ — GPL-3.0

The Java binding used to talk to libVLC is **VLCJ** 4.8.2
(uk.co.caprica:vlcj, https://github.com/caprica/vlcj), licensed under the
**GNU General Public License, version 3** (see `GPL-3.0.txt`), as stated in
its published POM. VLCJ is used as an unmodified library.

## JLayer — LGPL-2.1

MP3 decoding uses **JLayer** 1.0.1 (JavaZOOM,
http://www.javazoom.net/javalayer/), licensed under the LGPL (see
`LGPL-2.1.txt`). It is used as an unmodified library.

## Apache License 2.0 components

See `Apache-2.0.txt`. Components under this license:

- OkHttp 4.12.0 (Square) — HTTP client
- ZXing core 3.5.3 — QR code rendering for the login flow
- JNA / JNA Platform 5.17.0 — native library access (dual-licensed
  LGPL-2.1+ / Apache-2.0 by its authors; used here under Apache-2.0)
- Kotlin standard library and JetBrains Compose / Material 3 (Apache-2.0)
- org.json (JSON.org license, permissive)

## App icon glyph — CC BY 4.0

The launcher icon's music glyph is from **Font Awesome Free** 7.3.1
(the "music" icon), licensed under **CC BY 4.0**
(https://fontawesome.com/license/free). The icon itself is the Android
app's adaptive launcher icon flattened onto its white background.
