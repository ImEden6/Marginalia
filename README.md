# Marginalia

A quest book for modpacks that's an actual book. You get a leather journal with two pages open in front of you, and you turn them by hand. There's no map of nodes to pan around, because quests are written on the pages next to the text and drawings that go with them. For Minecraft 26.1.2 on NeoForge and Fabric.

![Turning a page of the journal](.github/images/turning.gif)

The mod has no quests of its own. A pack brings the book, or you write one with the editor in the game.

## The journal

- Drag a page to turn it, or use the arrow keys, the scroll wheel or the tabs on the side. Each chapter has a tab, and the index is on the first page.
- A finished objective gets a red tick. Rewards sit in an envelope next to the quest, and clicking it breaks the seal.
- Pencil drawings get their colours while you work on the quest they belong to.
- Peel a sticky note off the pad in the corner and stick it anywhere, even over the edge. Pull one of the eight ribbons to mark a page.
- The notes and ribbons are on the item itself, so a friend who picks up your journal can read them. If yours burns, the next one you make has them again.
- The book in your hand gets thicker and more worn as you finish quests, and other players see it open while you're reading.

A book and a feather craft a journal. A pack can also hand it out on the first join, let you keep it when you die, or let you open it with K from anywhere in your inventory.

![Sticky notes, a ribbon and a finished quest](.github/images/notes.png)

## Making a book

You need to be in creative mode with cheats on. In a world, type `/marginalia create mypack:guide`, open the journal it gives you and click the pencil at the top.

![The editor](.github/images/editor.png)

You edit on the real pages. Pull text, pictures, items, mobs, quests and notes off the tray, and drop PNG, WebP or JPG files straight from your desktop. Saving writes a normal datapack in the world's `datapacks` folder, plus a resource pack if there are pictures. Copy both into your modpack when you're done.

Quests can ask for items, fluids, energy, experience, statistics, advancements, places, things to look at, tags or a box to tick. Rewards are items, experience, commands, loot tables or a choice between several.

The files are plain JSON, and [FORMAT.md](FORMAT.md) explains all of it. In singleplayer the open book follows along when you save one in a text editor. There's an example book in [`sample`](sample).

### Coming from FTB Quests

Put the quests in `config/ftbquests/quests` and run `/marginalia import mypack:quests`. You get a new book with the chapters, quests, rewards and dependencies in it, and a list of everything that couldn't come over. It reads quest files from 1.20.1, 1.21.1 and 26.1.2, and leaves the originals and everyone's progress alone. Expect to tidy up the pages afterwards. It suits packs with up to a few hundred quests, because thousands of them make a book nobody wants to page through.

### Commands

All of them need operator permission.

| Command | What it does |
|---|---|
| `/marginalia create <book>` | Starts a new book and gives it to you |
| `/marginalia give <players> <book>` | Gives a journal |
| `/marginalia import <book>` | Makes a book from FTB Quests files |
| `/marginalia complete <players> <quest>` | Finishes a quest |
| `/marginalia reset <players> <quest>` | Takes a quest's progress away |
| `/marginalia check` | Lists every mistake in the loaded books |

## Teams

With [FTB Teams](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge) or [Open Parties and Claims](https://modrinth.com/mod/open-parties-and-claims) installed, a team works on quests together. Unless the book or the server says otherwise, everyone gets their own reward. Progress is saved per player, so nobody loses a finished quest by leaving, and rejoining doesn't pay out twice.

## Settings

Both files are in `config` and are written the first time you start the game. Changes need a restart.

`marginalia-client.properties`

| Setting | Default | What it does |
|---|---|---|
| `turn_millis` | 190 | How long a page takes to turn, 0 to 2000 |
| `reduced_motion` | `false` | Turns off every animation in the book |

`marginalia-server.properties`

| Setting | Default | What it does |
|---|---|---|
| `teams` | `auto` | Which team mod to use: `auto`, `ftbteams`, `openpartiesandclaims` or `none` |
| `progress` | `book` | Who shares progress: `team`, `player`, or `book` to let each book decide |
| `rewards` | `book` | Who shares rewards, same choices |
| `editor` | `singleplayer` | Where operators can edit books: `singleplayer`, `always` or `never` |

## Requirements

Minecraft 26.1.2 with one of these, on the server and on every client:

- [NeoForge](https://neoforged.net/) 26.1.2.130 or newer
- [Fabric Loader](https://fabricmc.net/) 0.20.1 or newer with [Fabric API](https://modrinth.com/mod/fabric-api)

If JEI or REI is installed, clicking an item in the book shows its recipe.

## Building

`./gradlew build` puts the jars in `neoforge/build/libs` and `fabric/build/libs`. You need Java 25.

## License

Code is MIT. Textures, models, sounds and other assets are All Rights Reserved. See `LICENSE`.
