# Nahfeld

**Offline, privacy-first NFC reader, writer, cloner and tag automator for Android.**

*Nahfeld* is German for "near field". The app has no internet permission, no ads and no tracking. Your data only leaves it through the backup folder you choose and the tags you write.

## Features

- **Read:** chip type, UID, memory use and records of a tag, plus a hex view of the raw memory of NTAG, MIFARE Ultralight and MIFARE Classic tags.
- **Write:** links, text, Wi-Fi networks, contacts, app launchers, phone calls, SMS, email and locations, one tag or many in a row. Share text from another app to write it. Erase, format or permanently lock a tag.
- **Protect:** require a password for writing to NTAG and MIFARE Ultralight EV1 tags.
- **Vault:** save tags, search them, and clone or edit their records.
- **Inspect:** save raw memory dumps as text or binary files, and compare them.
- **Automate:** tap a tag to open apps, show an image such as a QR code at full brightness, start a timer, set an alarm, open a link or a settings page, toggle the torch or set the media volume.
- **Back up:** to a folder you choose, automatically if you like, and encrypted if you set a passphrase.

## Good to know

- Cloning copies the records of a tag, not its UID, which is set in the factory.
- Automation tags only work while the screen is on and unlocked and Nahfeld is not open. They hold a key, not the actions, so they need the phone they were made on, or one that has restored its backup.
- MIFARE Classic tags can only be read on phones whose NFC chip supports them.
- A tag password keeps others from overwriting a tag by accident. It is sent unencrypted, and without it the tag can never be written again.
- Without a passphrase, backups can contain readable Wi-Fi passwords.

## Install

Download the APK from the [latest release](https://github.com/midnightkoderr/nahfeld/releases/latest). You need Android 11 or newer and a phone with NFC.

This is an early version that has been tested on few phones and tags. Please [report problems](https://github.com/midnightkoderr/nahfeld/issues).

## Building

GitHub Actions builds every APK. Each push to a pull request that changes the app runs the tests and uploads a test APK to the workflow run.

## License

[GPLv3](LICENSE)

*Disclaimer: AI-assisted tools were used during the development and documentation of this project.*
