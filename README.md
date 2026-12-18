# Bo Bo Talk — BOBO Talking Pet

An original interactive talking-pet Android app. **BOBO** is a cute mint-green
fantasy creature with leaf-shaped ears and an orange scarf, drawn entirely
with Jetpack Compose Canvas vector graphics — no copyrighted characters,
artwork, sounds or assets are used.

Package: `com.mgta.bobotalk` · App name: **Bo Bo Talk** · minSdk 26 · targetSdk 36

## Features

- **Mimic Me** — tap the microphone, talk, and BOBO repeats your voice with
  pitch presets (Normal 1.0x, Cute 1.4x, Baby 1.7x, Deep 0.8x, Funny 1.9x,
  Slow, Fast) plus a pitch slider. Recording uses `AudioRecord` (44.1 kHz
  mono PCM → WAV in app-private storage, 30 s safety limit); playback uses
  `AudioTrack` + `PlaybackParams` pitch/speed with a safe fallback.
- **Real lip-sync** — the mouth follows the actual RMS amplitude of the PCM
  audio being played (recorded voice and synthesised TTS), smoothed with
  fast attack / slower release. Not a fixed animation.
- **Talk to BOBO** — speech recognition (`SpeechRecognizer`, on-device
  preferred when available) → conversation → text-to-speech reply with
  talking animation. The built-in brain is a **local demo** (works offline,
  no API key) and is labelled as such in the UI. An optional remote AI can
  be connected through **your own backend** (see below).
- **Type & Speak** — type text and BOBO says it out loud.
- **Character animation** — idle breathing/blinking, listening, thinking,
  talking, happy, sad, surprised, angry, sleeping and error states; leaf-ear
  wiggle, arm waves, head tilt, jump, thinking particles, listening rings.
- **Touch play** — tap head/eyes/body/belly, long-press to surprise, swipe
  to play; optional sound effects and vibration.
- **Settings** — character size, animation intensity, background animation,
  dark mode, pitch/speed/speech-rate/volume, language (English US/UK,
  Burmese), AI backend, privacy controls (delete recordings, clear
  conversation, reset settings). Persisted with DataStore.

## Honest platform limitations

- **Burmese speech** depends on the device: recognition needs a recognition
  service that supports `my-MM`, and TTS needs an installed Burmese voice.
  The app checks at runtime, tells you if it is unavailable, shows the text,
  and offers typing / English as fallback. It never pretends Burmese works
  when it does not.
- **Speech recognition** may use a remote service depending on the device;
  it is not guaranteed offline. On-device recognition is preferred when the
  device offers it, and recording only starts from an explicit tap.
- **Pitch shifting** quality/effect varies by device (`PlaybackParams`).

## Optional AI backend

Never put an AI API key in the app. Run a small backend that holds the key:

```
POST /chat
{ "messages": [ { "role": "user", "content": "Hello" },
                { "role": "assistant", "content": "Hi!" } ] }

200 OK
{ "reply": "Hello! I'm BOBO." }
```

Then in the app: Settings → AI conversation → enable *Use my AI backend* →
enter the HTTPS URL → Save.

## Build

Requirements: Android Studio (recent) or JDK 17+ with Android SDK 36.

```bash
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # unit tests
./gradlew assembleRelease      # release APK (unsigned; configure signing to publish)
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
Install on a device: `adb install -r app/build/outputs/apk/debug/app-debug.apk`

The project also contains `app/module.toml` so it can be opened by the
mobile IDE that created the original `bobo_talk` scaffold.

## Architecture

```
app/src/main/kotlin/com/mgta/bobotalk/
  MainActivity.kt
  domain/model/Models.kt            CharacterState, TalkMode, settings, presets
  domain/engine/LipSyncEngine.kt    amplitude -> smoothed mouth opening
  data/audio/AudioRecorder.kt       AudioRecord PCM -> WAV
  data/audio/AudioPlayer.kt         AudioTrack + PlaybackParams + amplitude
  data/speech/SpeechManagers.kt     SpeechRecognizer + TextToSpeech
  data/ai/Conversation.kt           local demo + remote backend providers
  data/preferences/SettingsStore.kt DataStore settings
  presentation/HomeViewModel.kt     MVVM state machine (one audio session)
  presentation/HomeScreen.kt        main pet screen
  presentation/SettingsScreen.kt    settings & privacy
  presentation/components/BoboCharacter.kt  Canvas character engine
  ui/theme/Theme.kt                 Material 3 mint/orange theme
```

MVVM with StateFlow; UI, domain and data layers are separated. Audio
resources (`AudioRecord`, `AudioTrack`, `SpeechRecognizer`, `TextToSpeech`)
are released after every session and in `onCleared()`.
