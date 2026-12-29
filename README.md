# Secret Mode: a keyboard for Android

In Secret Mode the letters move after every tap. Someone who sees only your fingers, finds smudges on the glass or hears the taps can't tell what you typed.

[Русский](README.ru.md)

**Status: early test version.** It has not had an independent security review.

## Download
**[Get the APK from Releases](https://github.com/Vagerro/secret-keyboard/releases)** (Android 8.0 or later).

Open the file on your phone, then open Secret Mode and tap buttons 1 and 2. Please don't use it for real seed phrases or important passwords yet.

## Controls
| Action | Result |
|---|---|
| Lock key | turn Secret Mode on or off |
| Hold space (ordinary mode) | turn Secret Mode on |
| Hold the lock key | always on in this app; hold again to undo |
| EN / RU | switch language |
| Hold EN / RU | choose another keyboard |

Secret Mode turns on by itself in password fields. Turned on by hand, it stays on until you turn it off.

## Seed phrases
In Secret Mode the language key goes through EN, SEED and RU. In SEED, type the first four letters of a BIP39 word: the rest and a space are added. Confirm a three-letter word with `␣`. A letter that fits no word is refused and the keyboard flashes red. Between words, delete removes the whole last word.

## Letter order
- **Alphabet from a random letter** (default): the starting letter changes after every tap. A tap position alone says as little as with a full shuffle, but letters are easier to find. If someone does read one letter off the screen, they know the whole layout for that tap.
- **Full shuffle**: slower, but one glimpsed letter doesn't reveal the others.
- **Full shuffle once per field**: weaker, because repeated letters can be worked out in a long text.

## What it does not protect from
- A camera that sees both your fingers and the screen.
- Malware on the phone.
- Screenshots of the app you type into. Only the keyboard's own window is hidden from them.
- Counting corrections: the delete key does not move.

TalkBack is not supported yet.

## Privacy
No internet permission, no third-party libraries, and nothing you type is saved. See [PRIVACY.md](PRIVACY.md).

## Build
Android 8.0 or later. Open the folder in Android Studio and press Run, or:

```
./gradlew test assembleDebug
```

You need JDK 17 and Android SDK 36. The `build` workflow also makes a test APK on every push.

The `release` build is signed with the local debug key for testing. Use your own key before you distribute it.

## Code
- `core/`: shuffling, key positions and the rules for turning on. Plain Java with tests, no Android.
- `KeyboardView` draws and handles touches, `SecretImeService` talks to the system, `MainActivity` holds the settings.

## License
[GPL-3.0](LICENSE). To use the keyboard in a closed-source app, open an issue to ask about a commercial license. Please also open an issue before you send a larger change.

The word list is `bip-0039/english.txt` from [bitcoin/bips](https://github.com/bitcoin/bips).
