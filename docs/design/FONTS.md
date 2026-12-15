# Cinema fonts

The Cinema Now Playing page bundles three OFL fonts as app resources, so it works offline and
without an INTERNET permission. 1 px in the Stitch design = 1 sp in Compose.

| Design use | Family | File | Weights used |
|---|---|---|---|
| Track title | Playfair Display | `app/src/main/res/font/playfair_display_wght.ttf` | 700 (600 face also declared) |
| UI text, labels, sheet rows | Outfit | `app/src/main/res/font/outfit_wght.ttf` | 400, 500, 600 |
| Times, badge album line, queue duration | Space Mono | `app/src/main/res/font/space_mono_regular.ttf` | 400 (regular only) |

Playfair Display and Outfit are variable fonts. `ui/theme/Type.kt` pins each declared weight with
`FontVariation.Settings(FontVariation.weight(...))`, so the correct instance is used instead of a
synthesized bold. Space Mono Regular is a static file.

## Sources

Downloaded from the `google/fonts` repository on 2026-12-15:

- Playfair Display: <https://github.com/google/fonts/tree/main/ofl/playfairdisplay>
  (`PlayfairDisplay[wght].ttf`)
- Outfit: <https://github.com/google/fonts/tree/main/ofl/outfit> (`Outfit[wght].ttf`)
- Space Mono: <https://github.com/google/fonts/tree/main/ofl/spacemono> (`SpaceMono-Regular.ttf`)

The link paths URL-encode the square brackets (`%5B`/`%5D`) in the repository.

## Licences

All three families are licensed under the SIL Open Font License 1.1. The full licence texts are
kept next to this file:

- `docs/design/fonts/playfair-display-OFL.txt`
- `docs/design/fonts/outfit-OFL.txt`
- `docs/design/fonts/space-mono-OFL.txt`

The OFL permits bundling the fonts with an application; the fonts themselves are not sold, and
the reserved font names are not used for modified versions. The app does not modify the font
files.
