# Abas criativas

Reorganização aprovada pelo responsável na **Fatia 48-A (26/12/2026)**, ampliada com a **5ª aba `mining`** na **Fatia 49-A (28/12/2026)**, eliminando a ocultação de produtos em `SEARCH_TAB_ONLY`:

- **Sementes (`harvestfestival:seeds` — 25 itens):** 19 hortaliças/grama + `tutorial_turnip_seeds` + 5 sementes de árvore frutífera. Ícone: `turnip_seeds`.
- **Ferramentas e blocos (`harvestfestival:tools_and_blocks` — 50 itens):** 40 ferramentas (`hoe`, `watering_can`, `sickle`, `axe`, `hammer` × 8 tiers `basic..mythic`, com `cursed`/`blessed`/`mythic` logo após cada `mystril`) + `shipping_box`, `basket`, `old_sprinkler`, `iron_sprinkler`, `blue_feather`, `calendar`, `stats_book`, `mailbox`, `quest_board`, `blueprint`. Ícone: `hoe`.
- **Agricultura e Coleta (`harvestfestival:farming` — 47 itens):** 14 produtos de cultivo (`turnip`..`tutorial_turnip`, incl. `grass`) + 9 frutas/folhas de árvores frutíferas (`peach`, `orange`, `banana`, `grape` e 5 `*_leaves`) + 6 flores (`goddess_flower`..`red_magic_flower`) + 5 `BlockNature` (`matsutake`, `bamboo`, `mint`, `chamomile`, `lavender`) + 13 `FieldResources` (`branch_*`, `stump_*`, `stone_*`, `boulder_*`, `weed`). Ícone: `strawberry`.
- **Animais (`harvestfestival:animals` — 26 entradas):** `cow_spawner`, `sheep_spawner`, `chicken_spawner`, `ranch_tag`, `egg` (`SMALL`/`MEDIUM`/`LARGE`), `milk` (`SMALL`/`MEDIUM`/`LARGE`), `wool` (`SMALL`/`MEDIUM`/`LARGE`) + **48-B:** `milker`, `brush`, `medicine`, `miracle_potion`, `chicken_feed`, `treat_generic`, `treat_cow`, `treat_sheep`, `treat_chicken`, `trough`, `feeding_tray`, `nest`, `incubator`. Ícone: `egg` (`SMALL`).
- **Mineração (`harvestfestival:mining` — 51 entradas, Fatias 49-A/49-B1/49-B2/49-C):** 19 materiais exclusivos HF (`junk_ore`..`coin_gold`) + 12 nós (`ore_rock`..`ore_jade`) + 8 blocos de parede (`mine_stone`, 6 `mine_stone_decorative_*`, `mine_ladder_hole`) + 2 pisos (`mine_dirt`, `mine_dirt_decorative`) + `mine_ladder_decorative` + `escape_rope` + `mine_elevator` + `elevator_cable` + `black_feather` + `black_leather` + 4 invocadores sombrios (`dark_cow_spawner`, `dark_sheep_spawner`, `dark_chicken_spawner`, `dark_chick_spawner`) (`mine_portal` e `mine_ladder` ocultos). Ícone: `adamantite` (fiel a `HFTab.java:36-41`).

## Garantias e invariantes

- Todas as pilhas criadas nas abas possuem contagem `1`; regadores saem vazios (`water = 0`), foices/machados/martelos saem com dano `0` e estado `NEW`.
- Nenhum item usa mais `SEARCH_TAB_ONLY` (todos os itens visíveis possuem destino explícito em uma das 5 abas).
- Títulos traduzidos em `en_us.json` e `pt_br.json` (`itemGroup.harvestfestival.{seeds,tools_and_blocks,farming,animals,mining}`).
- Cobertura automatizada em `CreativeTabsTest` (2 testes validando ordem exata, contagem distinta, componentes iniciais, tamanhos `SMALL`/`MEDIUM`/`LARGE` em `animals`, ícones e títulos).

## Histórico resumido

- Fatias 13–47-B operavam com 2 abas (`seeds` e `tools_and_blocks`, chegando a 57 itens visíveis e 23 em `SEARCH_TAB_ONLY`). Detalhes de aceites anteriores preservados em [docs/archive/](../archive/README.md).
