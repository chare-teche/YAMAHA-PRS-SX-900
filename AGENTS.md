# ETHIO YAMAHA — standing rules for GitHub Copilot (read this first, every task)

Project: independent Android arranger keyboard, inspired by a Yamaha PSR-SX900 panel and the ORG / Music Studio workflow (not official Yamaha software).
Stack: native Kotlin, Jetpack Compose, MVVM (`ArrangerViewModel`), Room, AudioTrack/PCM synth. Package `com.example`, app id `com.aistudio.ethioyamaha.kzrtxm`.
The owner is still learning to program and works on a phone (GitHub web, MT Manager). So in every pull request description:
write in plain language, list the exact file paths changed, and say for each file whether it was REPLACED whole or only a section changed. One step per pull request. The build in GitHub Actions must be green before you say you are done.

## Design sources (in `docs/design/`)
- `01_lcd_pages.png`  — the 9 LCD pages (Main, Style browser, Voice browser, Slider, Settings menu, Keyboard, User chord, Registration, Multi pad).
- `02_full_interface_numbered.png` — the whole screen with every button numbered 1–55, plus the user-chord / keys / octave / split / sustain / lock bar above the keyboard.
- `03_keyboard_reference.png` — the look of the keyboard (glossy white keys, glossy black keys, red line on top).
- `04_hotspot_map.png` — measured button boxes (cyan) and LED slots (magenta) drawn on the panel.
- `app/src/main/res/drawable-nodpi/panel_ui.png` — the upper panel picture, 1780 x 421 px.
- `app/src/main/assets/panel_hotspots.json` — every button: centre, size, action name, LED position/colour. All numbers are pixels of `panel_ui.png`.

## Hard rules
1. NEVER edit, re-encode, resize, crop or recolour `panel_ui.png`. It is only drawn, scaled with ContentScale.FillBounds.
2. Do not draw the keyboard from the panel picture. Draw the keys in Compose (styled like `03_keyboard_reference.png`) so key count (7–32), black key width/height, labels, split and chord keys keep working.
3. No button light may be on unless the app state says so. Some lights are painted into `panel_ui.png` (see `bakedLitInPicture` in the JSON): cover them, then draw live LEDs (details in docs/COPILOT_TASK.md, step 1).
4. Crash cymbal sound stays permanently omitted.
5. No limit on the number of imported files, folders or rhythms. Never copy-paste instructions to the owner: deliver files in the repo.
6. Do not rename existing public functions of `ArrangerViewModel` unless needed; update all callers and the unit tests in `app/src/test`.
7. Keep audio stable above all: no allocations in the audio thread, no blocking calls, no crashes when 20+ voices play at once.
