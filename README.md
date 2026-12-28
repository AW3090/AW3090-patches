<div align="center">

# Nich87 x AW3090 Patches




<br>

<p align="center">
  <a href="https://github.com/AW3090/Nich87-and-AW3090-patches/releases/latest"><img src="https://img.shields.io/github/v/release/Nich87/nich87-patches?style=flat-square&color=blue" alt="GitHub Release"></a>
  <a href="https://github.com/Nich87/nich87-patches/actions"><img src="https://img.shields.io/github/actions/workflow/status/Nich87/nich87-patches/release.yml?branch=main&style=flat-square&label=CI" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/Nich87/nich87-patches?style=flat-square" alt="License"></a>
  <a href="https://morphe.software"><img src="https://img.shields.io/badge/Morphe-compatible-00D26A?style=flat-square" alt="Morphe Compatibility"></a>
  <a href="https://play.google.com/store/apps/details?id=com.apple.android.music"><img src="https://img.shields.io/badge/Apple%20Music-v7.0.0--7.1.0-FA243C?logo=apple-music&logoColor=white&style=flat-square" alt="Apple Music 7.0.0-7.1.0"></a>
 

<p align="center">
  <strong>Custom patches by Nich87 and AW3090 for use with <a href="https://morphe.software">Morphe</a>.</strong><br>
  This is an independent project based on the <a href="https://github.com/MorpheApp/morphe-patches-template">Morphe patches template</a>.<br>
  Customize playback quality, lyrics, Spotify Canvas, Support Mornye redirect for download, Now Playing and your library in Apple Music for Android, or share what you're listening to on Discord.
</p>

</div>

## Using the patches

Add the source to Morphe Manager with the release page in this url `https://github.com/AW3090/nich87-and-AW3090-patches/releases` manually.


**Package name:** `com.apple.android.music`

**🎯 Supported versions:**

| 7.1.0-beta | 7.1.0 | 7.0.3 | 7.0.2 | 7.0.1 | 7.0.0 |
| :---: | :---: | :---: | :---: | :---: | :---: |



The Android bundle is written to `patches/build/libs/patches-*.mpp`.
The local launcher reads credentials from GitHub CLI and uses a separate
temporary Gradle cache. It does not store the token in this repository.




- **Complete, detailed descriptions are required.** Include the target app and version, reproduction steps or use case, and verification results for code changes. Incomplete submissions may be closed without review.
- We immediately close requests and contributions that bypass subscriptions, billing, paywalls or platform restrictions, or involve unauthorized or unofficial access to third-party services or APIs. In malicious, abusive or repeated cases, we lock the conversation and block the user.

# Disclaimer

Nich87 x AW3090 Patches is a completely independent project created **strictly for educational and learning purposes**.
It is **not affiliated with, endorsed by, or associated with Apple Inc.**, Discord Inc., or any other third-party app or service owner.
All trademarks, logos and brand names belong to their respective owners.

This software is provided “as is” without warranty of any kind.
The author and contributors assume no responsibility or liability for any damages, losses, account restrictions or other issues arising from its use.
**Use it entirely at your own risk.**

## Development

Use JDK 21, Android SDK Platform 36, Build Tools 36.0.0 and the Android NDK.
Authenticate GitHub CLI with the `read:packages` scope, then build on `dev`.

```sh
gh auth refresh --hostname github.com --scopes read:packages
./scripts/gradle.sh buildAndroid
```

The Android bundle is written to `patches/build/libs/patches-*.mpp`.
The local launcher reads credentials from GitHub CLI and uses a separate
temporary Gradle cache. It does not store the token in this repository.

For setup, validation and release rules, see [DEVELOPMENT.md](DEVELOPMENT.md). Coding agents should also read [AGENTS.md](AGENTS.md) and the repository's development skill.

## Contributors

[![Contributors to Nich87 Patches](https://contrib.rocks/image?repo=Nich87/nich87-patches)](https://github.com/Nich87/nich87-patches/graphs/contributors)

For bug reports and patch contributions, see [CONTRIBUTING.md](CONTRIBUTING.md).


## License

Licensed under [GPLv3](LICENSE), with the name restrictions in [NOTICE](NOTICE).

See [Third-party licenses and credits](THIRD_PARTY_LICENSES.md) for bundled components and optional downloads.
In Apple Music, open **Settings → Nich87 X AW3090 Patches → Third-party licenses** to see the notices for the patches you applied.
