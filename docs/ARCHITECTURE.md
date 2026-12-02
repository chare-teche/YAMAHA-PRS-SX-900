# Architecture and Phase 0 findings

## Stack and entry points

- Android application built with Kotlin, Jetpack Compose, Android Gradle Plugin, and Gradle; compile/target SDK 34 and Java/Kotlin 17.
- `app/src/main/java/com/example/MainActivity.kt` configures the immersive landscape activity, document pickers, theme, and `ImageConsoleApp`.
- `app/src/main/java/com/example/ui/ImageConsole.kt` renders the panel artwork, LCD overlay, touchscreen hit areas, and playable keyboard. `Console.kt`, `Components.kt`, and `Screens.kt` contain the earlier/composable UI pieces and reusable controls.
- `app/src/main/java/com/example/viewmodel/ArrangerViewModel.kt` owns the shared `UiState`, maps UI actions to engine commands, loads preferences, and coordinates document-provider imports.
- `app/src/main/java/com/example/audio/` contains the real-time engine, voices, styles, drum map/kits/samples, and tone processing.
- `app/src/main/java/com/example/formats/` contains Yamaha/Music Studio readers, style conversion, library access, and inspection of formats that are not playable.
- `app/src/test/java/` and `app/src/test/resources/` hold JVM tests and real `.STY`, `.Style`, and drum-kit fixtures. `.github/workflows/build.yml` runs unit tests and builds the debug APK.

The existing Android source/resource layout already separates UI, state, audio, and format I/O. It is retained rather than moving packages or Android resources into a web-style `src/`/`assets/` layout; doing so would create broad package/build churn without improving the requested panel work. `viewmodel` is the state boundary and `formats` is the I/O/data boundary.

## Audio path

Compose input calls `ArrangerViewModel`; the view model sends small `Cmd` messages through `SynthEngine`'s concurrent queue. A dedicated audio thread consumes commands, runs the accompaniment sequencer at audio-block timing, renders fixed voice pools, mixes and limits the result, and writes stereo PCM to a streaming low-latency `AudioTrack` at 44.1 kHz. Melodic voices are synthesized from wavetable timbres; drum samples come from `ethio_drums.bin` and optional imported drum-kit samples. The screen does not mutate audio buffers directly. `renderOffline` supports JVM render tests.

## State and persistence

`UiState` in `ArrangerViewModel.kt` is the observable screen/engine state (current screen, styles, transport, mix, parts, panel indicators, keyboard, imports, and diagnostics). `StateFlow` publishes updates to Compose. Settings and registrations use `SharedPreferences`; imported styles and drum kits are copied under the app's private `files/library` directory. Added folder trees use Android's Storage Access Framework persisted URI permissions. Unsupported files inspected by the app are copied unchanged to the private inbox.

## File loading and format support

- Yamaha SFF1/SFF2 `.STY` is parsed by `StyParser` (MIDI events, sections, CASM, and OTS) and converted by `StyleConverter`. The tests use the real `.STY` files in `app/src/test/resources/sty/`.
- Music Studio Rhythm `.Style` versions 1.4.6 and 1.4.9 are parsed by `MusicStudioStyle`; 1.4.9 uses 148-byte section records and can start with a section rather than a title. The parser imports note-based style sections but skips embedded samples. The supplied Abeni Jps Rock 1.4.6 file contains audio/sample blocks and no recognized sequenced note tracks, so it is not playable through the current style model.
- Music Studio drum `.Instrument` kits are parsed by `MusicStudioKit`; two real drum-kit fixtures are under `app/src/test/resources/kits/`. The five supplied drum `.Instrument` files each decoded into 60–77 note samples in a local fixture check, but those user files are not bundled. Pitched `.Instrument` voices are not supported.
- `FileInspector` streams an inventory/preview for unknown binaries, ZIP packages, and MIDI-like files; it does not claim unsupported content is playable. `.SET`, `.RGT`, `.PAD`, and general MIDI playback are not implemented. The supplied MINTESON `.Set` is 1.53 GB and contains a Music Studio Music container with embedded section-like records, but the record-to-style/sample relationships have not been verified; the app must not claim to play it.
- `Library` streams file reads and skips oversized MIDI chunks, but files that must be materialized as byte arrays are capped at 30% of the app heap (and below the JVM array limit); Music Studio rhythm slimming also has a memory ceiling. This is a known mismatch with the requested unlimited-import/streaming-storage goal, not an unlimited importer.

`FormatLoader<T>` defines `canLoad`/`parse`/`preview`, and `StyleLoaderRegistry` routes recognized style imports to wrappers around the tested readers. Unknown files continue through `FileInspector` as streamed, non-playable inspection reports; they are not guessed or presented as playable.

## Panel and references

`app/src/main/res/drawable-nodpi/panel_ui.png` is the original 1780 x 421 panel artwork and remains byte-identical. Mixer/Slider mode uses the separately supplied `panel_slider_mode.jpg` as its alternate panel background; the source image is kept unchanged and top-cropped at display time to exclude the blank area below the panel. Both images are SHA-256 protected in CI. `app/src/main/assets/ui/panel-map.json` describes 78 unique control areas across the 55 numbered reference groups, with center/size percentages and action names; `ImageConsole.kt` loads those bounds and retains the existing action handlers through stable legacy anchors. Long-pressing the Yamaha logo opens calibration mode; drag a box to move it, drag its lower-right handle to resize, and tap the toolbar to copy the JSON. Lit buttons pulse, the mixer fader caps glide to their values and the active level LEDs pulse, and button presses use an 8 ms haptic tick when supported.

References A (LCD pages), B (numbered 55-button map/control strip/keyboard), and the LED lighting preview are copied unchanged under `docs/reference/`; D (the old-app screenshot) was not supplied. Existing hit areas are in `ImageConsole.kt`; Phase 1 moves their geometry into a map derived from B and fitted to the existing C artwork dimensions. B includes the replacement keyboard layout, so D is not needed to infer it. The exact panel SHA-256 is pinned by `tools/verify_panel_hash.py` and checked by CI.

## Known gaps and exact inputs needed

1. The supplied MINTESON `.Set` is available for analysis, but there is no verified parser or set-backed voice/sample playback yet. A compact Music Studio export containing one identified rhythm and one identified instrument, plus confirmation of those names/programs in the source app, would help validate record relationships before enabling playback.
2. The supplied Abeni Jps Rock `.Style` appears to be audio/sample-oriented and has no note tracks recognized by the current parser. Its section-audio playback format still needs to be identified and implemented.
3. Pitched sampled voices in Music Studio `.Instrument`/`.Set` files are not supported by the current synthesized-voice model. The supplied instrument files are retained as analysis inputs and are not bundled in the app.

The supplied note-based 1.4.9 `.Style` and four Yamaha `.STY` samples were parsed locally with the existing readers. These user attachments are not included in the repository; CI uses portable repository fixtures and a compact 1.4.9 format regression test.

## Repository checks

- Run unit tests with `gradle testDebugUnitTest --no-daemon`.
- Build the debug APK with `gradle assembleDebug --no-daemon`.
- CI runs `python3 tools/verify_panel_hash.py` before the unit tests so any byte-level change to the protected artwork fails the build.
