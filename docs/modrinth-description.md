# Sleep Culprits

**"You may not rest now; there are monsters nearby."** But which monsters? And where?

Sleep Culprits answers that. Look at a bed and you see right away whether it is ready. The moment your bed refuses you, every monster that keeps you awake gets an **outline you can see through walls**, and chat tells you what they are, how far away they are and in which direction to look.

***

## What it does

- **Bed status at a glance**: look at any bed and a short line under your crosshair tells you:
  - `⚠ 3 monsters nearby`, before you even try
  - `☽ Night falls in ~4:12`, a countdown to bedtime
  - `☾ Your bed is ready`, go to sleep
  - `⚠ Beds explode in this dimension!`, in the Nether and the End
- **Outlines the culprits**: exactly the monsters the game counts (the same 8 × 5 × 8 block area around your bed), visible through walls, floors and caves.
- **Lists them in chat**: name, distance, an arrow pointing where to look, and ▲/▼ with how many blocks above or below you they are.
  Example: `2 monsters keep you awake: Zombie ↗ 6m ▼3, Creeper ← 4m`
- **Tells you when it's safe**: once every monster near your bed is dead or gone, you get "No more monsters near your bed. Sweet dreams!"
- **Knows the rules**: zombified piglins only count while they are angry, just like in vanilla.

## Works everywhere

- **Client-side only.** Install it on your own game and it works on every server: vanilla, Paper, Spigot or modded. Servers don't need it.
- **Fabric and NeoForge**, Minecraft **1.21.1 to 26.4.1**.
- **No dependencies.** Fabric API is not required (with it installed, the chat lines are translated; without it they are in English).
- Translations: English, German.

## Settings

The file `config/sleepculprits.properties` is created on first use. Changes apply within a few seconds, no restart needed.

| Setting | Default | What it does |
|---|---|---|
| `highlightSeconds` | `30` | How long the outline lasts at most |
| `outlineColor` | `#FF4040` | Outline colour (hex RGB) |
| `listInChat` | `true` | List the monsters in chat |
| `allClearMessage` | `true` | Say so when your bed is safe again |
| `bedStatus` | `true` | The status line under the crosshair when you look at a bed |

## FAQ

**Does it show monsters I couldn't find otherwise?**
It shows the monsters your game already knows about, the same ones the server counts. It never reveals anything outside the small area around your bed, so it is fair on multiplayer servers.

**It says monsters are near but outlines none?**
Rarely, a monster is just outside what your client knows about, for example deep inside a wall. The chat line tells you when that happens.

**Can I use it in my modpack?**
Yes, go ahead. The code is under the MIT License. The icon and the pictures are not, so a fork needs its own name and icon.

***

Source code and bug reports: [GitHub](https://github.com/ErikEdits/sleep-culprits). The code is MIT licensed.
