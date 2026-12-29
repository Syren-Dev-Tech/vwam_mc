# Datapack Profession Definitions

VWAM supports a **one-file-per-profession** datapack pattern where each profession JSON contains all per-profession content.

## Location

- `data/vwam/professions/<profession_id>.json`

Profession files are auto-discovered from datapacks.
`data/vwam/professions.json` is optional (legacy registry list).

## Schema

- JSON Schema: `schemas/profession.schema.json`

## Required fields

- `workstation_block` (resource ID)

## Common fields

- `display_name` (string)
- `description` (string)
- `enabled` (boolean, default true)
- `level` (integer, default 1)
- `trades` (array)

## Per-profession integration fields

### `merchant` (optional)

Binds any entity type directly to this profession. The entity does **not** need to be a vanilla merchant.
VWAM intercepts right-click and opens its custom trade UI.

```json
"merchant": {
  "entity": "irons_spellbooks:priest",
  "profile_prefix": "vwam:modded/irons_priest",
  "use_live_offers": false
}
```

Fields:
- `entity` (required): merchant entity ID
- `profile_prefix` (optional): profile key prefix
- `profession_id` (optional): override profession ID (defaults to this file profession)
- `use_live_offers` (optional, default false in profession files): when true, uses merchant live offers

### `workstation` (optional)

Overrides workstation metadata without requiring `data/vwam/workstations/*.json`.

```json
"workstation": {
  "display_name": "Scroll Forge",
  "is_poi": true
}
```

Fields:
- `display_name` (optional)
- `is_poi` (optional, default true)

## Nomads and per-entity stockpiles

Entities not inside a discovered village are assigned to `vwam:nomad`.

- Nomads still use VWAM profession/reputation/schedule logic.
- Nomads do **not** use a shared village stockpile.
- Each nomadic merchant has a **per-entity stockpile** stored on that entity.
- Nomad merchants do not auto-produce goods.

## Notes on legacy files

- `data/vwam/merchant_integrations/default.json` is still supported and can override or supplement merchant mappings.
- VWAM also supports generic merchant compatibility by reflecting `getOffers()` when available (for broad mod compatibility).
- `data/vwam/workstations/*.json` is still supported; explicit workstation files override derived workstation entries from profession files.

## Minimal example

```json
{
  "display_name": "Arcane Priest",
  "workstation_block": "irons_spellbooks:scroll_forge",
  "merchant": {
    "entity": "irons_spellbooks:priest",
    "use_live_offers": false
  },
  "trades": [
    {
      "item": "irons_spellbooks:common_ink",
      "reputation_sell": 0.0,
      "level": 1
    }
  ]
}
```
