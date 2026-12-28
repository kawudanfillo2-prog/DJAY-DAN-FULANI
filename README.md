# DJAY DAN FULANI
**MIX • PLAY • ENJOY** — Professional Android DJ Mixing Studio

An original Android-first, four-deck DJ workstation. The supplied reference image guides the visual identity; all branding and implementation are original.

## Project status
**Android landscape workstation and an initial real playback build are in the repository. This is a working development build, not yet a complete professional DJ release.** The UI follows the supplied reference's landscape arrangement: masthead, navigation, four colour-coded decks in a 2×2 layout, central four-channel mixer, lower library/monitor/playlist/action panels and footer.

## Technology direction
- Kotlin, Jetpack Compose, AndroidX
- Android Storage Access Framework for user-selected media
- Media3 ExoPlayer: four independent playback instances are now wired to deck load, play/pause, stop, and seek controls
- Media3 / platform decoders as appropriate
- Oboe or AAudio via Android NDK for a future low-latency audio engine
- Room for the future offline library
- GitHub Actions for Android builds

## Implemented in the current source
- Four independent Media3 ExoPlayer deck instances.
- Per-deck audio and video document pickers using Android Storage Access Framework.
- Per-deck play/pause, stop, seek, pitch-rate adjustment, cue, cue return, four hot cues and a four-second loop.
- Background decoded-audio BPM estimate and waveform extraction, with stale-result protection when a deck is reloaded.
- Selectable master deck and tempo-ratio SYNC with approximate beat-position alignment.
- Per-deck channel gain, master gain, A/C versus B/D crossfader, platform LOW/MID/HIGH EQ and filter curve, and platform reverb where supported.
- Shared Media3 video monitor for the selected deck.
- Embedded title, artist and album-art metadata extraction where the file provides tags.
- GitHub Actions debug APK and CI workflows.

## Remaining before a full professional release
- A true shared low-latency PCM/Oboe audio mixer; current players are independent Android Media3 outputs, so crossfader/EQ behaviour depends on platform audio effects and is not equivalent to a dedicated DSP mix bus.
- Accurate beat-grid/phase detection, key-lock time-stretch, and true scratch/vinyl jog behaviour.
- Full video/audio routing into a single mix bus.
- Eight-slot sampler UI and persistent sample bank.
- Actual master-mix recording and WAV/encoded export; the current Record/Share/Export buttons are not implemented and must not be treated as functional.
- Room-backed persistent library, playlist management, favorites and history.
- Complete Effects page and parameterized effect chain; current reverb is only a basic platform effect.
- Real-device testing for four simultaneous tracks, latency, audio focus, Bluetooth/headphones, thermal behaviour, lifecycle and varied media formats.

## Build
Open in Android Studio with JDK 17 and Android SDK 35. GitHub Actions builds a debug APK and uploads it as a workflow artifact.

## Truthful feature status
The first real playback layer uses four independent Media3 ExoPlayer instances. The landscape UI exposes separate AUDIO and VIDEO import controls on each of the four decks; each deck can load, play/pause, stop, seek, and show its video in the shared monitor when selected. A decoded-audio BPM estimator analyzes imported media in the background and displays the measured BPM when analysis succeeds. Users can designate any deck as master; SYNC matches a loaded deck's playback rate to the master BPM and aligns its playhead to a beat interval. The central mixer provides channel gain, master gain, crossfader, LOW/MID/HIGH EQ and a per-channel high-pass/low-pass filter control. This is not yet a low-latency PCM mixer; pitch adjustment currently changes playback speed and pitch together (key-lock/time-stretch is not implemented). BPM detection and tempo-based master sync are now implemented as an initial software version and require testing with varied real music. Beat-grid phase estimation is still basic, and true time-stretch/key-lock, low-latency PCM/Oboe mixing, vinyl scratching, advanced effects, recording/export, Room-backed playlists/library and device-level audio QA are not yet complete. Per-deck Android Equalizer LOW/MID/HIGH controls and a large-hall reverb toggle are wired when the platform exposes a usable audio session. Cue set/return, four hot-cue slots per deck, and a four-second repeatable loop section per deck are implemented. Jog-wheel drag currently nudges/seeks the playhead; true vinyl scratching is not yet implemented. Media imports now read embedded track title, artist, and album artwork where the source file contains those tags. These additions have been committed but still require device-level audio testing. Features will be implemented in staged commits and tested before being marked complete.
