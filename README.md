# Sheet2Tab – Sheet Music to Harmonica Tabs for Android

Take a photo of printed sheet music, get tabs for the diatonic harmonica and hear them played.

![Sheet2Tab: from sheet music to harmonica tabs](store/out/en-US/feature.png)

The notes are recognized on the phone itself. Your sheet music is not uploaded, and you don't need an account.

[Privacy policy](https://nicedevelopments.github.io/sheet2tab/)

## What it does

- Finds the melody on a photographed page and writes harmonica tabs under the notes
- Suggests a position and a harmonica key, with bends and overblows where they are needed
- Plays the piece with recorded harmonica sounds, with tempo, loop, metronome and transposing
- Includes a songbook with public-domain tunes
- German and English, for Android 8.0 and later

Everything above is free and without ads. A one-time purchase adds more instruments, accompaniment, the speed trainer, several pages and PDF files, and export.

Handwritten music is not recognized.

## Building

Requirements: JDK 17 or later, Android SDK 36, NDK 27.1.12297006, CMake 3.22.1 and Python 3.10 for the Chaquopy build
(set `CHAQUOPY_PYTHON` to its path if `python3.10` is not on the `PATH`).

```bash
./gradlew assembleDebug testDebugUnitTest
```

## Structure

| Path | Content |
|---|---|
| `app/src/main/java/.../harp` | Harmonica: holes, bends, rating of positions, tabs, way of playing |
| `app/src/main/java/.../model` | Score model, MusicXML reader, playback order |
| `app/src/main/java/.../engrave` | Music engraving with the Bravura font |
| `app/src/main/java/.../audio` | Sampler and sequencer |
| `app/src/main/java/.../recognize`, `app/src/main/python` | Recognition: homr via Chaquopy, post-processing, text recognition with ML Kit |
| `app/src/main/cpp` | Compute kernel for the recognition networks |
| `app/src/main/assets/songbook` | The songbook as MusicXML |
| `models/` | Recognition models from homr, converted; the conversion tools are in [NoteScan](https://github.com/NiceDevelopments/notescan) |

Recognition and engraving are shared with the sister app [NoteScan](https://github.com/NiceDevelopments/notescan). Code comments are in German.

## License

Sheet2Tab is free software under the **GNU Affero General Public License v3.0** (see `LICENSE`),
because it includes [homr](https://github.com/liebharc/homr) (AGPL-3.0).

Third-party components:

- homr – Christian Liebhardt and contributors, AGPL-3.0; segmentation based on oemer (MIT)
- Harmonica sounds – Versilian Community Sample Library (Versilian Studios) and Simone Piervergili (NeoSoundFonts), CC0 1.0; bends recorded for this app
- Salamander Grand Piano V3 – Alexander Holm, CC BY 3.0
- MuseScore_General – Frank Wen, Michael Cowgill, S. Christian Collins, MIT
- Guitar and bass sounds – Meta-open-sound by Meta, CC0 1.0
- Electric guitars – Guitar-TECHS by H. Pedroza, W. Abreu, R. M. Corey, I. R. Roman, CC BY 4.0
- Bravura – Steinberg Media Technologies, SIL Open Font License 1.1
- Instrument Sans – Rodrigo Fuenzalida and Jordan Egstad, SIL Open Font License 1.1
- OpenCV, NumPy, Pillow, Python, Chaquopy, Google ML Kit text recognition and Google Play Billing under their own terms

License texts are in `app/src/main/assets/licenses`. The name “Sheet2Tab”, the logo and the images in `store/` are not
covered by the AGPL license.
