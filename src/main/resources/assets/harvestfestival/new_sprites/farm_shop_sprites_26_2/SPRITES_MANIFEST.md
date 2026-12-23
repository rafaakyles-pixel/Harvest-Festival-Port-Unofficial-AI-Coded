# Manifesto de Sprites — Lojas (ShopScreen)

Todos os PNGs estão em `assets/farmshop/textures/gui/sprites/shop/` (troque `farmshop` pelo `MOD_ID` do projeto) com transparência RGBA e `.png.mcmeta` (`nine_slice`).

## Estrutura (`shop/`)
- `panel_frame_wood.png` / `panel_frame_iron.png` (32x32, `nine_slice` 8) -> `(leftPos, topPos, 316, 204)`
- `title_plaque_wood.png` / `title_plaque_iron.png` (32x22, `nine_slice` 8/8/6/6) -> `(leftPos + 114, topPos - 8, 128, 22)`
- `portrait_frame_wood.png` / `portrait_frame_iron.png` (32x32, `nine_slice` 5) -> `(leftPos + 12, topPos + 12, 58, 66)`
- `dialogue_box.png` (24x24, `nine_slice` 5) -> `(leftPos + 80, topPos + 34, 222, 44)`
- `dialogue_tail.png` (8x9) -> `(leftPos + 74, topPos + 50, 8, 9)` (aponta para o portrait 3D)
- `coin_squircle.png` (24x18, `nine_slice` 5) -> `(leftPos + 228, topPos + 12, 60, 18)`
- `coin_icon.png` (12x12) -> dentro da squircle e nas linhas de preço
- `shop_list_container.png` (24x24, `nine_slice` 5) -> `(leftPos + 12, topPos + 84, 292, 108)`
- `item_row.png` / `item_row_hover.png` / `item_row_disabled.png` (24x22, `nine_slice` 4) -> linhas de item (`274 x 22`, espaçamento `2px`)
- `scrollbar_track.png` / `scrollbar_thumb.png` -> barra de rolagem à direita da lista
- `btn_close.png` / `btn_close_highlighted.png` (16x16) -> `(leftPos + 294, topPos + 4)`

## Decorações Temáticas (`shop/themes/`)
- **Loja de Cultivos (`CROPS_SEASONAL`):** reutiliza `calendar/seasons/<spring|summer|autumn|winter>/corner_tl`, `corner_tr`, `corner_bl`, `corner_br`!
- **Ferraria (`BLACKSMITH`):** `shop/themes/blacksmith/corner_*` + `panel_frame_iron` + `title_plaque_iron` + `portrait_frame_iron`
- **Carpintaria (`CARPENTER`):** `shop/themes/carpenter/corner_*` + peças `*_wood`
- **Rancho / Animais (`ANIMALS`):** `shop/themes/animals/corner_*` + peças `*_wood`
