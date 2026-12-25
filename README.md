# Proteus

Makes files fit where you're sending them. No ads, no accounts, no internet access.

| Start | Pick a size | Look |
| --- | --- | --- |
| ![First screen](docs/start.png) | ![Choosing a size, with what will change](docs/size.png) | ![Look page](docs/look.png) |

There will be two versions, from the same code:

- **Proteus Lite** shrinks things to a size you pick. It uses your phone's own video chip, so the app stays small.
- **Proteus** will convert nearly any format to any other. It isn't started yet.

Proteus is named after the Greek sea god who could turn into anything. That's why the icon is three shapes at once. Lite has them as outlines.

> Get the APK from [Releases](https://github.com/ItzAeksia/Proteus/releases).
>
> **Early test version of Lite.** It only does videos, one at a time. Photos, audio, sharing into the app, presets and batches come next.

## What Lite does now

- **Pick a video and a size,** from 5 MB to 1 GB, or type your own
- **Shows what you'll get first:** the expected size, resolution and frame rate
- **Warns before lowering the quality.** If your size means fewer pixels or frames, it says so, gives the smallest size that wouldn't, and waits for your answer
- **Lands just under your size.** If a try comes out too big, it goes again at a lower rate
- Turns HDR videos into normal colour, because the copy would look washed out otherwise. Other videos keep their colours
- Removes the location and other hidden details from the copy
- Saves the copy in `Movies/Proteus`, ready to watch or share. The original is never changed
- Sixteen themes shared with [Ogma](https://github.com/ItzAeksia/Ogma) and [Plutus](https://github.com/ItzAeksia/Plutus), four fonts and adjustable text size

## Good to know

- Copies are MP4 files with H.264 video and AAC sound, because those play almost everywhere.
- Keep the app open while it works. The screen stays on by itself. If the app is closed halfway, you just start again.
- Sizes count a megabyte as a million bytes, the smaller of the two ways, so a 10 MB copy fits a 10 MB limit either way.
- Slow motion clips come out at up to 60 frames a second, playing at whatever speed is in the file.
- It needs free space for about twice the size you pick, plus 50 MB, while it works.
- Phones differ. If a video won't shrink on yours, please [open an issue](https://github.com/ItzAeksia/Proteus/issues) with the words in brackets from the message, your phone and what filmed it.
- Turning HDR into normal colour needs Android 10 or newer. Everything else needs Android 8.

## Privacy

Proteus doesn't have Android's internet permission, so it can't send your files anywhere. You can check this in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml). It only sees the video you pick, not your whole gallery, and remembers nothing but your theme, font and text size.

## Coming next

1. Photos, audio, sharing into the app, presets and batches
2. A before-and-after sample, trimming and polish, then **Lite 1.0**
3. The full version of Proteus

## Build it yourself

You need JDK 17 and the Android SDK (platform 36).

```
./gradlew assembleLiteDebug        # the app
./gradlew testLiteDebugUnitTest    # tests, with screenshots in app/build/screens
```

`connectedLiteDebugAndroidTest` shrinks a real clip on a phone or emulator.

On GitHub, the **Build** workflow only runs when it's started by hand. Publishing a release needs four secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. The release stops if the APK isn't signed with the right key, whose SHA-256 fingerprint is:

```
59:CF:A3:CA:0C:34:F8:9A:9C:24:22:16:CF:45:20:05:28:56:BB:E4:8B:DA:C3:67:AC:6F:21:E1:3B:59:9D:1D
```

## Credits and licence

Made by [ItzAeksia](https://github.com/ItzAeksia). Free software under the [GNU GPL, version 3 or later](LICENSE).

Videos are shrunk with [AndroidX Media3](https://github.com/androidx/media) (Apache 2.0).

Fonts: Bricolage Grotesque, Literata, Atkinson Hyperlegible and JetBrains Mono, under their own open licences in [`licences`](licences).
