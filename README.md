<img src="screenshots/icon-512.png" width="96" alt="">

# Chess+

Chess against the computer, or against the person across the table. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 11 or later.

| | | | |
|---|---|---|---|
| ![A game](screenshots/1-game.png) | ![Options](screenshots/2-options.png) | ![The list of moves](screenshots/3-moves.png) | ![Two players](screenshots/4-two-players.png) |

## Features

- **Play the computer:** twelve strengths, from about 500 to about 2150 Elo.
- **Two players:** pass one phone back and forth.
- **No slips:** a move is played only when you confirm it.
- **Take moves back:** even after the game has ended.
- **Move suggestions:** see where a piece can go, or turn them off.
- **Chess clock:** for two players, with time added per move if you like.
- **Saved game:** it is there when you come back.
- **Statistics:** your results against the computer.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- A very old copy, signed with a different key, will not update. Uninstall it first, which clears its statistics; [the guide](docs/GUIDE.md#getting-it-and-keeping-it) says which copies.

## Install

Download [chessplus.apk](https://github.com/wanderwildwood/MuditaOS-K-Chess-opensource/releases/latest/download/chessplus.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

It asks for no permissions, has no network access and collects nothing. The full list is in the [privacy policy](PRIVACY.md).

## Building

Needs the Android SDK, and the NDK to rebuild the engine.

```
./gradlew :app-android:assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

An unofficial fork of Mudita's [Chess](https://github.com/mudita/MuditaOS-K-Chess-opensource), not affiliated with Mudita; the board, pieces, engine levels, statistics and most of the code are theirs. The engine is [Fairy-Stockfish](https://github.com/fairy-stockfish/Fairy-Stockfish) by Fabian Fichter and the Stockfish developers (GPL version 3 or later). [chesslib](https://github.com/bhlangonijr/chesslib) (Apache 2.0) checks the moves, and [MMD](https://github.com/mudita/MMD) (Apache 2.0) draws the interface.

[GPL-3.0-only](LICENSE.md). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
