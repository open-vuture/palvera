# Wallpapers in the screenshots

The showcase screenshots for the README and the website (being retaken for the beta) use the
wallpapers below. None of them ship with Palvera; they are only used for the pictures. Every licence
was checked on the Wikimedia Commons file page on 2026-11-28.

The phone frame around the screenshots is our own drawing (`assets/dev/phone-frame/frame.html`).

## Paintings

Public domain or CC0 paintings of flowers and still lifes. A faithful photograph of a
two-dimensional public domain work is itself public domain in the EU (Art. 14, Directive
2019/790), so nothing needs to be credited. We name them anyway. Each wallpaper is a plain crop of
the painting, scaled to the phone; nothing is added or painted over.

### Portrait (1080×2400)

| Painting | Artist | Year | Source | Licence | Changes |
|---|---|---|---|---|---|
| Hummingbird Perched on the Orchid Plant | Martin Johnson Heade | c. 1901 | [Commons](https://commons.wikimedia.org/wiki/File:Martin_Johnson_Heade_-_Hummingbird_Perched_on_the_Orchid_Plant.jpg) | Public domain | cropped to 9:20 |
| Banana Flower and Fruit | Maria Sibylla Merian | 1705 | [Commons](https://commons.wikimedia.org/wiki/File:Maria_Sibylla_Merian_Banana_Flower_and_Fruit,_from_Metamorphosis_insectorum_Surinamensium_1705.jpg) | Public domain | cropped to 9:20 |
| Flowers in a Crystal Vase | Édouard Manet | c. 1882 | [Commons](https://commons.wikimedia.org/wiki/File:Flowers_in_a_Crystal_Vase,_Edouard_Manet,_c1882.jpg) | Public domain | cropped to 9:20 |
| A Bowl of Strawberries | Adriaen Coorte | 1704 | [Commons](https://commons.wikimedia.org/wiki/File:Adriaen_Coorte_-_A_bowl_of_strawberries_and_a_spray_of_gooseberries.jpg) | Public domain | cropped to 9:20 |
| Flowers in a Glass Vase | Rachel Ruysch | c. 1700 | [Commons](https://commons.wikimedia.org/wiki/File:Rachel_Ruysch_-_Flowers_in_a_glass_vase_on_a_marble_slab_formerly_of_Munich_Alte_Pinakothek.jpg) | Public domain | cropped to 9:20 |
| Butterflies and Flower | Odilon Redon | c. 1910–1914 | [Commons](https://commons.wikimedia.org/wiki/File:Redon_-_Papillons_et_fleur,_Entre_1910_et_1914.jpg) | Public domain | cropped to 9:20 |
| Long-Tailed Bird on a Plum Branch | Utagawa Hiroshige | 1830s | [Commons](https://commons.wikimedia.org/wiki/File:%E6%A2%85%E3%81%AB%E4%B8%89%E5%85%89%E9%B3%A5-Long_Tailed_Bird_MET_DP121506.jpg) | CC0 | cropped to 9:20 |
| Crow and Blossom | Ohara Koson | c. 1910 | [Commons](https://commons.wikimedia.org/wiki/File:Crow_and_blossom_by_Ohara_Koson.jpg) | Public domain | cropped to 9:20 |

### Landscape (2400×1080)

| Painting | Artist | Year | Source | Licence | Changes |
|---|---|---|---|---|---|
| Giant Magnolias on a Blue Velvet Cloth | Martin Johnson Heade | c. 1890 | [Commons](https://commons.wikimedia.org/wiki/File:Martin_Johnson_Heade_Giant_Magnolias_on_a_Blue_Velvet_Cloth_NGA.jpg) | Public domain | cropped to 20:9 |
| Garland of Roses | Daniel Seghers | 17th century | [Commons](https://commons.wikimedia.org/wiki/File:Daniel_Seghers_-_Garland_of_Roses.jpg) | Public domain | cropped to 20:9 |
| Bowl of Roses on a Marble Table | Henri Fantin-Latour | 1885 | [Commons](https://commons.wikimedia.org/wiki/File:Henri_Fantin-Latour_-_Bowl_of_Roses_on_a_Marble_Table_-_1955.920_-_Clark_Art_Institute.tiff) | Public domain | cropped to 20:9 |
| Still Life with a Basket of Flowers | Balthasar van der Ast | c. 1625 | [Commons](https://commons.wikimedia.org/wiki/File:Still_Life_with_a_Basket_of_Flowers_%28Balthasar_van_der_Ast%29_-_Nationalmuseum_-_19230.tif) | Public domain | cropped to 20:9 |
| Roses | Paul de Longpré | 1898 | [Commons](https://commons.wikimedia.org/wiki/File:Flowers-_Roses_MET_DP214691.jpg) | CC0 | cropped to 20:9 |
| Still Life with Bowl of Citrons | Giovanna Garzoni | 1640s | [Commons](https://commons.wikimedia.org/wiki/File:Giovanna_Garzoni_%28Italian%29_-_Still_Life_with_Bowl_of_Citrons_-_Google_Art_Project.jpg) | Public domain | cropped to 20:9 |
| Glass Compote with Peaches, Jasmine Flowers and Quinces | Fede Galizia | c. 1607 | [Commons](https://commons.wikimedia.org/wiki/File:Fede_Galizia_-_Glass_Compote_Stand_with_Peaches,_Jasmine_Flowers,_Quinces_and_a_Grasshopper.jpg) | Public domain | cropped to 20:9 |
| Dish of Flowers | Giovanna Garzoni | 17th century | [Commons](https://commons.wikimedia.org/wiki/File:Giovanna_garzoni_01.jpg) | Public domain | cropped to 20:9 |

## Bundled defaults

Palvera ships two wallpapers in `app/src/main/assets/wallpapers/` and puts each into the library
once per install (`launcher/DefaultWallpapers.kt`, which keeps a ledger of the stored ones in
`files/default-wallpapers`). On a fresh install each becomes its orientation's choice and the one for
the phone's current orientation goes up on the home screen. An update only adds a new one to the
library: no choice there means the user keeps the system's own wallpaper. With Palvera's engine on,
a new one also becomes the choice of an orientation that has none, so the engine does not crop the
other orientation's picture into it.

When Palvera's wallpaper engine is on and no picture is chosen for either orientation, the blossom
wallpapers still in the library become the choices. A picture the user chose is never replaced.

| File | Picture | Author | Licence | Treatment |
|---|---|---|---|---|
| `blossom-portrait.jpg` | The app icon's blossom among out-of-focus forget-me-nots | Palvera | as the app | drawn by `tools/icon/blossom_wallpaper.py`, 1080×2400 |
| `blossom-landscape.jpg` | The same, laid out for landscape | Palvera | as the app | drawn by `tools/icon/blossom_wallpaper.py`, 2400×1080 |

Before, Heade's orchid paintings were the defaults (portrait up to 0.5.10, landscape up to 0.5.11); an
update keeps them in the library.

The blossom wallpaper was chosen on 2026-12-04 (portrait, then its landscape layout) from four grounds drawn after two references the
user gave (soft out-of-focus forms with film grain; fine flowing strands). To change it, edit
`tools/icon/blossom_wallpaper.js` (one layout per orientation) and run `python3 tools/icon/blossom_wallpaper.py` (needs
chromium and ImageMagick); it takes the blossom path from the launcher icon, so a new icon shape
carries over.

## Live: soap films

Macro recordings of soap-bubble films, each under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changes to every recording: 3 seconds
taken, rotated 90°, cropped to 9:20, slowed to a third with motion interpolation, toned to a
single colour, scaled to 1080×2400 and looped as 8 seconds with a one-second crossfade at the loop
point.

| Loop | Look | Source | Author | Licence |
|---|---|---|---|---|
| Grey | grey cells drifting over black | [Commons](https://commons.wikimedia.org/wiki/File:%D0%9C%D1%8B%D0%BB%D1%8C%D0%BD%D0%B0%D1%8F_%D0%BF%D0%BB%D0%B5%D0%BD%D0%BA%D0%B0_%D0%BF%D0%BE%D0%B4_%D0%BC%D0%B8%D0%BA%D1%80%D0%BE%D1%81%D0%BA%D0%BE%D0%BF%D0%BE%D0%BC.webm) | Andrei Savitsky | CC BY 4.0 |
| Blue | slow blue veins | [Commons](https://commons.wikimedia.org/wiki/File:%D0%A2%D0%BE%D0%BD%D0%BA%D0%B0%D1%8F_%D0%BF%D0%BB%D0%B5%D0%BD%D0%BA%D0%B0_%D0%BC%D1%8B%D0%BB%D1%8C%D0%BD%D0%BE%D0%B3%D0%BE_%D0%BF%D1%83%D0%B7%D1%8B%D1%80%D1%8F_4.webm) | Alexander Klepnev | CC BY 4.0 |
| Amber | soft amber rings | [Commons](https://commons.wikimedia.org/wiki/File:%D0%A2%D0%BE%D0%BD%D0%BA%D0%B0%D1%8F_%D0%BF%D0%BB%D0%B5%D0%BD%D0%BA%D0%B0_%D0%BC%D1%8B%D0%BB%D1%8C%D0%BD%D0%BE%D0%B3%D0%BE_%D0%BF%D1%83%D0%B7%D1%8B%D1%80%D1%8F_9.webm) | Alexander Klepnev | CC BY 4.0 |
| Rose | rose streaks with dark drops | [Commons](https://commons.wikimedia.org/wiki/File:%D0%A2%D0%BE%D0%BD%D0%BA%D0%B0%D1%8F_%D0%BF%D0%BB%D0%B5%D0%BD%D0%BA%D0%B0_%D0%BC%D1%8B%D0%BB%D1%8C%D0%BD%D0%BE%D0%B3%D0%BE_%D0%BF%D1%83%D0%B7%D1%8B%D1%80%D1%8F_2.webm) | Alexander Klepnev | CC BY 4.0 |

## Reproducing them

The files are not in git; the scripts that fetch and cut them are. The chosen set, with every crop
box and colour, is listed once in `assets/dev/showcase-wallpapers/tools/showcase_set.py`.

| Set | Script |
|---|---|
| Paintings | `assets/dev/showcase-wallpapers/tools/make_still_set.py` |
| Live loops | `assets/dev/showcase-wallpapers/tools/make_calm_loops.py` |

`docs/img/SHOTLIST.md` has the exact calls and how the files get onto the showcase emulator.
