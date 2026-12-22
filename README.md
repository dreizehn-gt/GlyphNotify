<p align="center"><img src="docs/img/logo.svg" width="96"/></p>

# GlyphNotify

[![GitHub](https://img.shields.io/badge/GitHub-dreizehn--gt/GlyphNotify-181717?logo=github)](https://github.com/dreizehn-gt/GlyphNotify)

Advanced Glyph notifications for Nothing Phone (1) running ParanoidGlyph (AOSPA / LineageOS-based ROMs).

Maps notifications to Glyph zones per app and per contact. Nothing OS only offers a single
hardwired "essential" dot per app: GlyphNotify extends the concept to all five zones of the
Phone (1) with app or keyword matching, while everything else stays stock.

## Features

- Notification listener that lights a Glyph zone of your choice when a notification arrives
- Rules: exact package, keyword in title/text (e.g. a contact name), or both; longest
  matching keyword wins
- Zone turns off when the notification is read or dismissed
- Visual zone picker measured pixel-by-pixel from Nothing's official developer-kit zone map
  (Frame5), including the rounded-octagon center ring and the straight apostrophe diagonal
- Keepalive: re-asserts the frame every second while notifications are active, because the
  ROM's own animations (charging, notification animation, flip) clear the LEDs when they end

## Why no Glyph SDK

The official Nothing Glyph SDK (`glyph-matrix-sdk-2.0.aar` from the Glyph Developer Kit)
does not work on the ParanoidGlyph port: `registerSDK` fails with
`BadParcelableException: Parcel data not fully consumed` because the SDK 2.0 AIDL speaks a
different `IGlyphService` than the one exposed by the port's GlyphAdapter
(`com.nothing.thirdparty`).

GlyphNotify ships a minimal handwritten AIDL client instead:

- AIDL mirror of the adapter's interface in `com.nothing.thirdparty`
- Binds `com.nothing.thirdparty/.GlyphService` with action `com.nothing.thirdparty.IGlyphService`
- `register()` + `openSession()` + `setFrameColors(int[5])`, values `0..4095`
- No SDK, no Nothing key, no special permissions

Zone order in `setFrameColors` (Phone 1): `[C camera, apostrophe, big ring, I, dot]`.

## Requirements

- Nothing Phone (1) with a ParanoidGlyph-based ROM (GlyphAdapter installed)
- Notification access granted to the app (asked at first launch)

Grant it from adb if the toggle gets reset by reinstalls:

```
adb shell cmd notification allow_listener it.epstein.glyphnotify/.GlyphListenerService
```

## Build

Standard Android Studio project. Open, press Run. Or:

```
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Test notifications

```
adb shell cmd notification post -t "Mario Rossi" test1 "messaggio di prova"
```

Remove by swiping the notification away (the `remove` subcommand does not exist on all builds).

## Screenshots

Camera zone lit:

<img src="docs/img/glyph-camera.png" width="360" alt="Camera zone lit"/>

Ring zone test:

<img src="docs/img/glyph-ring.png" width="360" alt="Ring zone test"/>

Zone picker:

<img src="docs/img/picker.png" width="360" alt="Zone picker"/>

## Known limitations

- Matching is a plain substring match on notification title/text; the built-in contact
  picker just fills in the contact's display name, so notifications that don't include
  the exact name won't match
- One zone per notification; when multiple rules match, the longest keyword wins (e.g. a
  `WAL_Irene` rule beats a generic `WAL_` rule), so more specific rules override generic ones
  without ordering or exclusions
- The ROM's charging animation temporarily overrides the frame while plugged in; the
  keepalive restores it within a second
- The status pill in the header reflects AIDL service reachability and notification-listener
  access; the ROM's Glyph interface on/off setting is not exposed to third-party apps, so the
  pill can stay green while the system-level Glyph toggle is off

## Known port limitations (not caused by this app)

- The red recording indicator LED is not driven by the ParanoidGlyph port: it is separate
  hardware outside the Glyph interface, and the stock Nothing OS path is not implemented

## Disclaimer

Unofficial project, not affiliated with, endorsed by or connected to Nothing Technology
Limited. "Nothing", "Phone (1)" and "Glyph" are trademarks of their respective owners;
this app is an independent utility for devices the user already owns.

This app was built with AI assistance (Vibe / Mistral): the Kotlin code, the AIDL client and
the graphics (zone picker, launcher icon) were largely AI-generated, then tested and iterated
on a real Phone (1). The zone picker geometry is derived by pixel analysis of Nothing's
official developer-kit zone map, with small hand-tuned adjustments.

Contributions and patches are welcome, especially to the launcher icon.

## License

MIT
