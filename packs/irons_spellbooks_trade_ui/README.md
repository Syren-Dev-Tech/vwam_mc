# Iron's Spellbooks VWAM datapack example

This datapack provides VWAM integration definitions for modded merchants from Iron's Spellbooks.

## What it defines

- `data/vwam/merchant_integrations/default.json`
  - Maps modded entity IDs to VWAM professions (`profession_id`) and disables live-offer passthrough so trades come from datapack definitions.
- `data/vwam/professions.json`
  - Registers Iron's Spellbooks merchant professions.
- `data/vwam/professions/*.json`
  - Defines per-merchant trade tables and reputation gates.
- `data/vwam/workstations/*.json`
  - Defines workstation blocks for workshop validation requirements.
- `data/vwam/items_extensions.json`
  - Extends VWAM's item registry without copying the base items list.
- `data/vwam/items/modded/irons_spellbooks.json`
  - Example item value definitions for modded items.

## Notes

- Keep this as an external datapack so integrations stay fully data-driven.
- You can add/remove merchant entries and item definitions without Java changes.

## Advanced trade outputs (generic)

Trades can define specialized outputs beyond plain item IDs:

- `id`: unique trade key (required for multiple trades using the same base item)
- `output_type`: output handler strategy
  - `reflect_static`: invoke a static method to transform the output `ItemStack`
  - `nbt_merge`: apply `minecraft:custom_data` from SNBT
- `output_class`: class name for `reflect_static`
- `output_method`: static method name for `reflect_static`
- `output_args`: JSON object passed to the handler

Example:

```json
{
  "id": "sell_scroll_magic_missile",
  "item": "irons_spellbooks:scroll",
  "output_type": "reflect_static",
  "output_class": "tech.syren_dev.mod.vwam.integration.TradeOutputHandlers",
  "output_method": "applyIronsSpellbooksScroll",
  "output_args": {
    "spell_id": "irons_spellbooks:magic_missile",
    "level": 1
  },
  "reputation_sell": 0.0,
  "level": 1
}
```
