# Notices and credits

This app is a modified version (fork by aguswar123, 2026) of SPICaMusic.
As a whole it is distributed under the GNU General Public License v3.0 only
(`GPL-3.0-only`). See [LICENSE](LICENSE).

## SPICaMusic

- Source: https://github.com/yangSpica27/SPICaMusic_Android
- Copyright (c) 2024 杨为智
- Original license: MIT. The notice is kept in [LICENSE-MIT](LICENSE-MIT).

## STEMFY

- Source: https://github.com/joaopmd16/STEMFY
- License: GPL-3.0
- The player layout and progress bar look, rewritten in Compose
  (`addons/player/Stemfy*.kt`).

## AutoMix (Coda, MeloX, BeatNet)

- AutoMix is ported from Coda, whose engine is adapted from MeloX. License: GPL-3.0-only.
- Beat model: BeatNet by Mojtaba Heydari, Core ML conversion by MeloX.
  License: CC BY 4.0, https://creativecommons.org/licenses/by/4.0/
  The weights (`app/src/main/assets/automix/beatnet_weights.bin`) are unchanged; the
  network around them was rewritten in C++.

## Beat This! (optional download)

- Beat tracking model by CPJKU (Foscarin, Schlüter, Widmer), https://github.com/CPJKU/beat_this
- Code and weights: MIT. The app downloads the int8 ONNX file published by BitChord
  (GPL-3.0, https://github.com/TeamBitChord/BitChord).
- Runs with ONNX Runtime (MIT).

## LastWave



- Source: https://github.com/Clash-Projects/LastWave-Native
- Copyright (C) 2026 LastWave Authors
- License: GPL-3.0-only
- Equalizer and AutoEQ screens (from 5.3.0) are in `app/src/main/java/com/lastwave/`.
- AutoEQ profiles and targets: https://github.com/jaakkopasanen/AutoEq (MIT)
- DSP, equalizer and PCM conversion code is in
  `feature-player-native-engine/src/main/cpp/lastwave/` with its original headers.
  More of its audio engine follows in later changes.

## Mochy Music

- Source: Mochy Music (`com.mochyy.mochymusic`)
- License: GPL-3.0
- Transport glyphs and their animations, and the player open / close motion and
  layout, in `app/src/main/java/me/spica27/spicamusic/addons/player/`, modified in 2026.

## Shapes (continuous rounded corners)

- Source: https://github.com/Kyant0/Shapes
- Copyright Kyant
- License: Apache-2.0. The text is in `app/src/main/assets/license/apache-2.0-kyant-shapes.txt`.
- The common Kotlin source was copied unchanged into
  `app/src/main/java/com/kyant/shapes/`. Used for the mini player and the bottom bar.

## Backdrop (liquid glass effects)

- Source: https://github.com/Kyant0/AndroidLiquidGlass (module `backdrop`, version 2.0.2)
- Copyright Kyant
- License: Apache-2.0. The text is in `app/src/main/assets/license/apache-2.0-kyant-shapes.txt`
  (same license text as Shapes).
- The common and Android Kotlin sources were copied into
  `app/src/main/java/com/kyant/backdrop/`. The Kotlin Multiplatform `expect`/`actual`
  files were merged into plain Android files and the `@Language` hints were removed.
  Nothing else was changed. Not used by any screen yet.

## applemusic-like-lyrics (AMLL lyrics add-on)

- Source: https://github.com/amll-dev/applemusic-like-lyrics
- License: AGPL-3.0-only. The text is in `third_party/amll/LICENSE`.
- Its lyric timing, highlight rules and scroll motion, ported to Kotlin and modified in 2026, are in
  `app/src/main/java/me/spica27/spicamusic/addons/amll/`. These files stay AGPL-3.0-only.
  GPL version 3, section 13, allows combining them with the rest of this app.

## Coda (Artwork flow add-on)

- License: AGPL-3.0-or-later. The text is in `third_party/coda/LICENSE`.
- Its artwork color picking (and, in later changes, its flowing artwork background), ported to
  Kotlin and modified in 2026, is in
  `app/src/main/java/me/spica27/spicamusic/addons/artworkflow/`. These files stay AGPL-3.0-or-later.
  GPL version 3, section 13, allows combining them with the rest of this app.
- Coda credits MeloX (https://github.com/youshen2/MeloX, GPL-3.0-only) for the layered cover
  composition of that background.

## accompanist-lyrics-ui (word slide in AMLL lyrics)

- Source: https://github.com/6xingyv/accompanist-lyrics-ui
- License: Apache-2.0. The idea and spring value are used in `addons/amll/AmllMorph.kt`, rewritten.

## Other components

- Oboe (Apache-2.0): https://github.com/google/oboe
- libsoxr (LGPL-2.1-or-later): https://github.com/chirlu/soxr

Third-party libraries keep their own licenses.

## Fonts (Fonts add-on)

Bundled in `app/src/main/res/font/`. The font files were copied from the AETHER project
(https://github.com/GHOSTxASR/AETHER), which bundles them under their own licenses.
All four are licensed under the SIL Open Font License 1.1. Full texts: `third_party/fonts/`.

- EB Garamond - Copyright 2017 The EB Garamond Project Authors
- Montserrat - Copyright 2024 The Montserrat.Git Project Authors
- JetBrains Mono - Copyright 2020 The JetBrains Mono Project Authors
- Pinyon Script - Copyright 2024 The Pinyon Project Authors

The bundled font files are modified versions (the OFL allows this): each is cut down to Latin, Greek and Cyrillic characters
and saved as one file per weight. Montserrat, JetBrains Mono and EB Garamond (400 to 800) use their own designed weights.
The other weights, and all Pinyon Script weights, are made from the regular weight by moving the outlines (see
WeightAxisMaker.java). The same method is used for "Make all weights" on fonts you add.
Fonts with CFF outlines (.otf) are converted to TrueType outlines on the device before the weights are made (CffToTrueType.java).

## AETHER

- Source: https://github.com/GHOSTxASR/AETHER
- License: GPL-3.0
- The "Sleeve" album card (board, lit edge, press motion, cover light), in
  `app/src/main/java/me/spica27/spicamusic/addons/library/AlbumsSleeve*.kt`, modified in 2026.

## Morphlet

- Source: https://github.com/rit3zh/morphlet
- Ported to Kotlin and Compose in
  `app/src/main/java/me/spica27/spicamusic/addons/morphlet/`, modified in 2026.
- License: MIT

Copyright (c) 2026 rit3zh

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
