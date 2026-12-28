# DJAY DAN FULANI
**MIX • PLAY • ENJOY** — Professional Android DJ Mixing Studio

An original Android-first, four-deck DJ workstation. The supplied reference image guides the visual identity; all branding and implementation are original.

## Project status
**Landscape workstation UI refresh committed — not a finished DJ application.** The app now uses a landscape-first 16:9-inspired workstation layout: branded masthead, seven navigation tabs, four colour-coded decks, centre mixer controls, library, live video monitor, playlist and upload/record/share/export action strip. Four independent Media3 audio players remain the actual audio playback layer. Actual BPM analysis, intelligent synchronization, scratch-capable jog wheels, audio/video routing, recording/export, and APK device testing remain future milestones.

## Technology direction
- Kotlin, Jetpack Compose, AndroidX
- Android Storage Access Framework for user-selected media
- Media3 ExoPlayer: four independent playback instances are now wired to deck load, play/pause, stop, and seek controls
- Media3 / platform decoders as appropriate
- Oboe or AAudio via Android NDK for a future low-latency audio engine
- Room for the future offline library
- GitHub Actions for Android builds

## Roadmap
1. Android project foundation, branding, navigation, four-deck UI shell.
2. Verify CI build and establish baseline APK artifact.
3. Expand the initial four independent Media3 playback channels into a low-latency PCM audio engine and master output.
4. Mixer, gain, EQ, filters, and crossfader.
5. BPM analysis, beat grids, and bidirectional master-deck sync.
6. Scratch-capable jog controls and effects.
7. Video monitor and media audio routing.
8. Recording, export, library, playlists, and sampler.
9. Device testing, latency tuning, lifecycle and offline QA.

## Build
Open in Android Studio with JDK 17 and Android SDK 35. GitHub Actions builds a debug APK and uploads it as a workflow artifact.

## Truthful feature status
The first real playback layer uses four independent Media3 ExoPlayer instances. The landscape UI exposes separate AUDIO and VIDEO import controls on each of the four decks; each deck can load, play/pause, stop, seek, and show its video in the shared monitor when selected. A decoded-audio BPM estimator analyzes imported media in the background and displays the measured BPM when analysis succeeds. Users can designate any deck as master; SYNC matches a loaded deck's playback rate to the master BPM and aligns its playhead to a beat interval. The central mixer provides channel gain, master gain, crossfader, LOW/MID/HIGH EQ and a per-channel high-pass/low-pass filter control. This is not yet a low-latency PCM mixer; pitch adjustment currently changes playback speed and pitch together (key-lock/time-stretch is not implemented). BPM detection and tempo-based master sync are now implemented as an initial software version and require testing with varied real music. Beat-grid phase estimation is still basic, and true time-stretch/key-lock, low-latency PCM/Oboe mixing, vinyl scratching, advanced effects, recording/export, Room-backed playlists/library and device-level audio QA are not yet complete. Per-deck Android Equalizer LOW/MID/HIGH controls and a large-hall reverb toggle are wired when the platform exposes a usable audio session. Cue set/return, four hot-cue slots per deck, and a four-second repeatable loop section per deck are implemented. Jog-wheel drag currently nudges/seeks the playhead; true vinyl scratching is not yet implemented. Media imports now read embedded track title, artist, and album artwork where the source file contains those tags. These additions have been committed but still require device-level audio testing. Features will be implemented in staged commits and tested before being marked complete.
