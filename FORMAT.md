# Writing books by hand

You don't have to. The editor in the game writes all of this for you, and anything you change by hand shows up in the editor too. This page is for people who'd rather type, or who want to know what a file means.

Books and chapters are JSON files in a datapack. In singleplayer with cheats on, saving one updates the open book by itself, as long as the datapack is a folder and not a zip. Otherwise use `/reload`. A new datapack always needs one. If a file has a mistake, the last version that worked stays up and the log says what's wrong. `/marginalia check` lists every problem in one go.

## A book

`data/mypack/marginalia/book/guide.json`

```json
{
  "schema_version": 1,
  "title": "Field notes",
  "cover_colour": "green",
  "patch": "minecraft:iron_pickaxe",
  "give_on_first_join": true,
  "chapters": ["mypack:guide/first_steps"]
}
```

The index at the front is made from the chapters, in this order.

| Field | What it does |
|---|---|
| `cover_colour` | One of the 16 dye names. Brown leather without it. |
| `patch` | An item sewn onto the cover. |
| `patch_at`, `patch_size` | Where the patch sits and how big it is. The cover is 20 by 30, the default is `[0, 13]` and 10, and the size can be 6 to 16. |
| `give_on_first_join` | Every player gets the book once, when they first join. |
| `keep_on_death` | The book comes back after a death. |
| `quick_open` | The key, K unless changed, opens the book from anywhere in the inventory. |
| `progress`, `rewards` | `"team"` or `"player"`. Teams share progress and everyone gets their own reward unless you change it. |

With one book in the pack, the journal players craft opens that one. With several, add your own recipes and put `marginalia:book_id` in the result's `components`.

## A chapter

`data/mypack/marginalia/chapter/guide/first_steps.json`

```json
{
  "schema_version": 1,
  "title": "First steps",
  "icon": "minecraft:oak_sapling",
  "tab_colour": "green",
  "quests": {
    "gather_logs": {
      "title": "Something to build with",
      "objectives": {
        "logs": { "type": "marginalia:item", "item": "#minecraft:logs", "count": 8, "label": "Logs, any kind" }
      },
      "rewards": {
        "axe": { "type": "marginalia:item", "item": "minecraft:stone_axe" }
      }
    }
  },
  "spreads": [
    {
      "id": "the_forest",
      "left": [
        { "type": "heading", "text": "The forest" },
        { "type": "text", "text": "Start with **wood**. Lost already? Go back to [the index](index)." },
        { "type": "entity", "entity": "minecraft:fox", "width": 72, "height": 56, "caption": "Steals things" }
      ],
      "right": [
        { "type": "quest", "quest": "gather_logs" },
        { "type": "note", "id": "dark_oak", "colour": "yellow", "text": "Dark oak counts!", "at": [90, 134] }
      ]
    }
  ]
}
```

A spread is two pages side by side. Quests live in `quests`, and a page shows one with a `quest` widget. The names of quests, objectives and rewards are what progress is saved under, so renaming one starts players over on it.

A page has room for 151 pixels of stacked content, 116 wide, and it doesn't grow. If something runs off the bottom, the client log names the page when somebody opens it.

## What goes on a page

| Type | Fields |
|---|---|
| `heading` | `text` |
| `text` | `text` |
| `quest` | `quest` |
| `image` | `texture`, `width`, `height`, and optionally `coloured`, `caption`, `quest`, `taped`, `at` |
| `item` | `item`, `width`, `height`, and optionally `caption`, `quest`, `taped`, `at` |
| `entity` | `entity`, and the same as `item`, plus `turn` in degrees |
| `note` | `id`, `at`, `text` or a `picture` or both, and optionally `colour` and `width` |

- Everything stacks from the top of the page. Pictures, items and mobs can take `at`, which places them in pixels from the page's top left instead. Nothing moves out of their way, so leave room.
- `item` and `entity` draw a pencil sketch that gets its colours as a quest moves along. It follows the first quest on the spread, or the one named in `quest`. Modded items and mobs work.
- An `image` does the same if you give it a second picture in `coloured`.
- `"taped": false` takes away the scrap of paper and the tape.
- `turn` is 35 unless set, and 0 faces the reader. The Ender Dragon needs 215.
- A `note` is pinned to its page. Players can slide it around but not take it off. The `width` can be 24 to 130. A picture on it looks like `"picture": { "texture": "mypack:textures/journal/map.png", "width": 80, "height": 50 }`.

### Text

`**bold**`, `*italic*` and `[a link](target)`. A target is `index`, `#spread` for one in the same chapter, or `mypack:guide/first_steps#the_forest`.

Any `text`, `title`, `label` or `caption` can be `{ "translate": "some.key" }` instead.

### Pictures

They go in a resource pack, or drop them onto the editor and it does that for you. PNG and WebP work, and the file extension goes in `texture`. A picture can be 116 wide at most, which fills the page. A file 464 pixels wide is already sharp at GUI scale 4.

For photos, add `myphoto.webp.mcmeta` with `{ "texture": { "blur": true } }`, or they look jagged when they're shrunk.

## Objectives

| Type | Fields | Counts |
|---|---|---|
| `marginalia:item` | `item` or a `#tag`, `count`, `consume` | Items the player has, or hands in with `"consume": true` |
| `marginalia:checkmark` | `label` | The player ticks it |
| `marginalia:stat` | `stat`, `of`, `count`, `count_earlier` | Any vanilla statistic, such as `minecraft:mined` of `minecraft:stone` |
| `marginalia:advancement` | `advancement`, `label` | Done when the player has it |
| `marginalia:location` | `location`, `label` | A vanilla location predicate: biome, dimension, structure or position |
| `marginalia:look_at` | `block` or `entity`, `distance` | Looking at it. The distance is the player's reach unless set |
| `marginalia:experience` | `levels` or `points`, `consume` | Having that much, or paying it |
| `marginalia:tag` | `tag`, `label` | Having a tag from `/tag`, which works as a game stage |
| `marginalia:fluid` | `fluid`, `amount` in mB | Handed in from buckets and tanks, carried or placed |
| `marginalia:energy` | `amount` | Handed in from charged items or placed batteries |

- All of them take a `label`. Anything that names a `#tag` for a block, mob or fluid needs one. An `item` tag without one cycles through the names of its items.
- All except `item` and `checkmark` take an `icon`, which is an item.
- `stat` counts from when the quest unlocks. `"count_earlier": true` counts what the player did before that too.
- A full box stays ticked, even if the player uses the item up or loses the levels again. Stat, look and location boxes work the same way.
- Handing in items takes plain ones before enchanted, renamed or damaged ones. It never takes armour the player is wearing, or a shulker box or bundle with things in it.
- For fluid or energy, the player clicks the line in the book. To use a placed tank or battery, they click the line first, then sneak and right-click the block with the book. That works on any block that gives its fluid or energy to pipes and cables.
- A bucket is all or nothing. If less than a bucket is still missing, the book takes a whole one and the rest is wasted.
- On Fabric, energy needs a mod that comes with Team Reborn Energy. `/marginalia check` tells you if nothing in the pack does.

## Rewards

| Type | Fields |
|---|---|
| `marginalia:item` | `item`, `count` |
| `marginalia:experience` | `points`, `levels` or both |
| `marginalia:command` | `command`, `label`, `icon` |
| `marginalia:loot_table` | `loot_table`, `label`, `icon` |
| `marginalia:choice` | `options`, which is a map of other rewards, and `label` |

A command runs as the player, with the `function-permission-level` from `server.properties`. If it fails, only the server log says so.

## Quest options

| Field | What it does |
|---|---|
| `requires` | Quests that have to be done first. A name from the same chapter, or `mypack:guide/first_steps#gather_logs`. |
| `requires_count` | How many of those are enough. 1 means any of them. |
| `early_progress` | Statistics, places and looking at things count while the quest is still locked. |
| `optional` | Doesn't count towards finishing the chapter. |
| `hidden` | `"until_unlocked"` or `"until_complete"`. A spread where every quest is hidden isn't in the book either. |
| `repeatable`, `cooldown` | Players can do it again after taking the rewards. The wait is in seconds, and stands still while the server is off. |

To hide a spread with no quest on it, put `"quest": "name"` on the spread. It shows up together with that quest.

## Colours

Ink, pencil, ribbon and tab colours are in `assets/marginalia/book_colours.json`. A resource pack can replace it, and its copy needs every field.
