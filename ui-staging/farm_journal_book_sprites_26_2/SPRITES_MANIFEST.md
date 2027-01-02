# Manifesto de Sprites — Diário em Formato de Livro (Enxuto)

Substitua `<modid>` (pasta `farmjournal` neste pacote) pelo mod ID real.

## Base do Livro e Overlays
- `journal/book_bg.png` (`316x196`, 1:1): livro aberto de capa caramelo, folhas em camadas e vinco central suave.
- `journal/row_selected.png` (+ `.mcmeta` `nine_slice`): destaque creme-dourado para linha selecionada.
- `journal/row_hover.png` (+ `.mcmeta` `nine_slice`): destaque sutil ao passar o mouse.
- `journal/item_slot.png` / `item_slot_locked.png` (+ `.mcmeta` `nine_slice`): slots `18x18` para grade de Remessas.
- `journal/search_box.png` (+ `.mcmeta` `nine_slice`): campo de busca em pergaminho.
- `journal/portrait_frame_minimal.png` (+ `.mcmeta` `nine_slice`): borda fina de `1 px` para retrato 2D.
- `journal/divider_line.png` (`16x1`): linha divisória bege de `1 px` (esticável na largura da página).
- `journal/scrollbar_track.png` / `scrollbar_thumb.png` (+ `.mcmeta` `nine_slice`): barra de rolagem discreta.
- `journal/btn_close.png` / `btn_close_highlighted.png` (`16x16`): botão fechar.
- `journal/page_prev*.png` / `page_next*.png` (`14x14`): setas de paginação.

## Abas Laterais (somente ícone 16x16)
- `journal/tabs/tab_left.png` / `tab_left_hover.png` (`24x24`) e `tab_left_selected.png` (`26x24`).
- `journal/tabs/tab_right.png` / `tab_right_hover.png` (`24x24`) e `tab_right_selected.png` (`26x24`).

## Ícones 16x16, Status, Corações e Retratos 2D
- `journal/icons/tab_{trophy,heart,notes,quill}.png`
- `journal/icons/sub_{farming,activities,town,other,quests_active,quests_done,crops}.png`
- `journal/status/{talk_done,talk_pending,gift_done,gift_pending,search_icon,coin_small}.png`
- `journal/status/heart_{empty,red,orange,yellow,green,blue,purple}.png` (`9x9`)
- `journal/portraits/portrait_unknown.png` (`24x24` fallback; retratos reais em `journal/portraits/<npc_id>.png`).
