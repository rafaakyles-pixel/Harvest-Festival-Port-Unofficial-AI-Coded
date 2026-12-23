# Manifesto de Sprites — Diário / Estatísticas (JournalScreen)

Todos os PNGs estão em `assets/farmjournal/textures/gui/sprites/journal/` (troque `farmjournal` pelo `MOD_ID` do projeto) com transparência RGBA e `.png.mcmeta` (`nine_slice`).

## Estrutura (`journal/`)
- `panel_frame.png` (32x32, `nine_slice` 8) -> `(leftPos, topPos, 324, 206)`
- `title_plaque.png` (32x22, `nine_slice` 8/8/6/6) -> `(leftPos + 98, topPos - 8, 128, 22)`
- `counter_pill.png` (20x16, `nine_slice` 4) -> contador no topo esquerdo (`12 / 40`, `11 / 20`)
- `search_box.png` (24x18, `nine_slice` 4) + `status/search_icon.png` (10x10) -> campo `"Buscar..."`
- `inner_container.png` (24x24, `nine_slice` 5) -> área principal interna
- `npc_card.png` / `npc_card_unknown.png` (24x24, `nine_slice` 5) -> cartões de relacionamento (2 colunas)
- `portrait_frame.png` (28x28, `nine_slice` 3) -> moldura do retrato 2D (`26x26`)
- `portraits/<npc_id>.png` (`24x24` fixo) -> fallback `portraits/portrait_unknown.png`
- `list_row.png` / `list_row_selected.png` (24x22, `nine_slice` 4) -> lista esquerda em Missões e Notas
- `detail_card.png` (24x24, `nine_slice` 5) -> painel direito de leitura em Missões e Notas
- `item_slot.png` / `item_slot_locked.png` (22x22, `nine_slice` 3) -> grade de Remessas
- `btn_close*.png`, `page_prev*.png`, `page_next*.png`, `scrollbar_track.png`, `scrollbar_thumb.png`

## Abas (`journal/tabs/` e `journal/icons/`)
- Esquerda (4 abas principais): `tab_left` / `tab_left_selected` (26x26) + `tab_trophy`, `tab_heart`, `tab_notes`, `tab_quill`
- Direita (sub-abas dinâmicas): `tab_right` / `tab_right_selected` (26x26) +
  - Remessas: `sub_crops` (e extras por categoria)
  - Notas: `sub_farming` (Agricultura), `sub_activities` (Atividades), `sub_town` (Cidade e NPCs), `sub_other` (Outros)
  - Missões: `sub_quests_active` (Ativas), `sub_quests_done` (Concluídas)

## Status de Relacionamento (`journal/status/`)
- `talk_done.png` / `talk_pending.png` (12x12) — substitui `[T]`
- `gift_done.png` / `gift_pending.png` (12x12) — substitui `[G]`
- `heart_empty.png` + `heart_red`, `orange`, `yellow`, `green`, `blue`, `purple` (9x9)

## Decorações Sazonais
- Reutiliza `calendar/seasons/<spring|summer|autumn|winter>/corner_tl`, `corner_tr`, `corner_bl`, `corner_br`.
