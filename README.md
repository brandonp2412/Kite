<div align="center">
  <img src="docs/readme-icon.png" alt="Kite app icon" width="112" />

# Kite

**A fast, native Matrix messenger.**

For Android, built with Kotlin/Compose and the Matrix Rust SDK.

<p>
  <a href="https://f-droid.org/packages/app.kite/"><img src="docs/get-it-on-fdroid.png" alt="Get it on F-Droid" height="80" /></a>
  <a href="https://play.google.com/store/apps/details?id=com.presley.kite"><img src="docs/get-it-on-google-play.png" alt="Get it on Google Play" height="80" /></a>
  <a href="https://github.com/brandonp2412/Kite/releases/latest"><img src="docs/get-it-on-github.svg" alt="Get it on GitHub" height="80" /></a>
</p>
</div>

## Features

- Encrypted messages, reactions, media and formatted text
- Multiple accounts in one inbox
- Search and message previews
- Keyboard navigation and custom shortcuts on desktop

Kite is under active development, so some Matrix features are still missing.

## Screenshots

<p align="center">
  <img src="metadata/en-US/images/phoneScreenshots/1_en-US.png" alt="Kite inbox with direct chats and groups" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/2_en-US.png" alt="Direct chat in Kite" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/3_en-US.png" alt="Quick reactions and message menu in dark mode" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/4_en-US.png" alt="Group chat in Kite" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/5_en-US.png" alt="Photo shared in a chat" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/6_en-US.png" alt="Searching chats" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/7_en-US.png" alt="Kite settings" width="200" />
  <img src="metadata/en-US/images/phoneScreenshots/8_en-US.png" alt="Attachment picker in dark mode" width="200" />
</p>

[View all screenshots](https://brandonp2412.github.io/Kite/)

## Build from source

```sh
git clone --recursive https://github.com/brandonp2412/Kite
cd Kite
./gradlew :androidApp:assembleDebug -PandroidAbi=arm64-v8a
```

See [ANDROID.md](ANDROID.md) for the required toolchain.

## Credits

Kite is a fork of [SchildiChat Revenge](https://github.com/SchildiChat/schildi-revenge). See [LICENSE](LICENSE) and the headers in individual source files.
