# DJAY DAN FULANI
**MIX • PLAY • ENJOY** — Professional Android DJ Mixing Studio

An original Android-first, four-deck DJ workstation. The supplied reference image guides the visual identity; all branding and implementation are original.

## Project status
**Foundation stage — not a finished DJ application.** This repository establishes the Android project, branded Compose workstation shell, media-file selection entry point, and CI build workflow. Actual audio playback, BPM analysis, synchronization, effects, video routing, recording, and APK device testing remain future milestones.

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
6. Jog controls, loops, hot cues, and effects.
7. Video monitor and media audio routing.
8. Recording, export, library, playlists, and sampler.
9. Device testing, latency tuning, lifecycle and offline QA.

## Build
Open in Android Studio with JDK 17 and Android SDK 35. GitHub Actions builds a debug APK and uploads it as a workflow artifact.

## Truthful feature status
The first real playback layer now uses four independent Media3 ExoPlayer instances. It supports selecting a local audio file for each deck, play/pause, stop, and seek. This is not yet a low-latency PCM mixer; BPM is not yet analyzed, and mixer controls are not yet connected to DSP. Features will be implemented in staged commits and tested before being marked complete.
