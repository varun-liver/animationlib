# Custom HUDs

animationlib can put **bars**, **images** and **text** on a player's screen, either from a command or from your mod's code.

Added in 1.7.0 for Minecraft 26.4.

## Contents

- [Quick start](#quick-start)
- [How HUD elements work](#how-hud-elements-work)
- [Commands](#commands)
- [Options](#options)
- [Positioning](#positioning)
- [Bars](#bars)
- [Images](#images)
- [Text](#text)
- [Java API](#java-api)
- [Troubleshooting](#troubleshooting)

## Quick start

Run this in a world with cheats enabled:

```
/animationhud add @s mana bar 1 1 color=3366ff filled=0.5 sections=10
```

A half-full blue bar with 10 segments appears above your health and hunger bars. Fill it up, then remove it:

```
/animationhud edit @s mana filled=1
/animationhud remove @s mana
```

## How HUD elements work

- Every element has an **id**. You use it to edit or remove the element later.
- Ids are **per player**. Two players can each have a `mana` bar with different values.
- Adding an id that already exists **replaces** that element.
- Elements are drawn in the order they were first added, so later ones appear on top. Chat is drawn above all of them.
- Elements are **not saved**. They disappear when the player leaves the world or server.
- The player needs animationlib installed to see them.

## Commands

The command requires operator permissions (gamemaster level).

| Command | What it does |
|---|---|
| `/animationhud add <players> <id> <type> <scale_w> <scale_h> [options]` | Adds or replaces an element |
| `/animationhud edit <players> <id> <options>` | Changes an existing element |
| `/animationhud remove <players> <id>` | Removes one element |
| `/animationhud clear <players>` | Removes all elements |

| Argument | Meaning |
|---|---|
| `<players>` | A player name or selector, such as `@s` or `@a` |
| `<id>` | A single word |
| `<type>` | `bar`, `image` or `text` |
| `<scale_w>` | Width multiplier, 0.01 to 64 |
| `<scale_h>` | Height multiplier, 0.01 to 64 |

## Options

Options are written as `key=value`, separated by spaces.

| Option | Applies to | Description | Default |
|---|---|---|---|
| `width=` | bar, image | Width in GUI pixels before scaling, up to 4096 | Bar: 182. Image: its PNG width |
| `height=` | all | Height in GUI pixels before scaling, up to 4096 | Bar: 5. Image: its PNG height. Text: 9 |
| `scale_w=` | all | Width multiplier (`edit`, or to override the one in `add`) | |
| `scale_h=` | all | Height multiplier (`edit`, or to override the one in `add`) | |
| `color=` | all | Six hex digits, such as `ff8800` | Bar: `b4f57e`. Others: `ffffff` |
| `anchor=` | all | Point of the screen to place the element against | `bottom_center` |
| `x=` | all | Pixels to the right of the anchor. Negative moves left | See [Positioning](#positioning) |
| `y=` | all | Pixels down from the anchor. Negative moves up | See [Positioning](#positioning) |
| `texture=` | image | Image id. **Required for images** | None |
| `filled=` | bar | How full the bar is, 0 to 1 | 1 |
| `sections=` | bar | Number of segments, 1 to 100 | 1 |
| `text=` | text | What it says. **Must be the last option** | Empty |
| `type=` | `edit` | Changes the element's type | |

A width or height of `0` means "use the default".

## Positioning

### Default position

If you don't give an anchor, the element is centered horizontally, just above the health, armor and hunger bars (`anchor=bottom_center x=0 y=-60`).

### Anchors

```
top_left ─────── top_center ─────── top_right
   │                                    │
middle_left        center        middle_right
   │                                    │
bottom_left ─── bottom_center ─── bottom_right
```

The anchor also decides which part of the element is placed there. With `top_left`, the element's top left corner sits in the screen's top left corner. With `bottom_right`, its bottom right corner sits in the screen's bottom right corner.

`x` and `y` then move it from that spot. When you give `anchor=` in `add`, both start at 0:

```
/animationhud add @s mana bar 1 1 anchor=top_left x=4 y=4
```

> **Note:** `edit` keeps the old `x` and `y`. When you change the anchor, set them too, or the element may end up off screen:
> ```
> /animationhud edit @s mana anchor=top_left x=4 y=4
> ```

## Bars

Bars look like the vanilla experience bar, in any size and color.

```
/animationhud add @s boss bar 1 2 color=ff0000 filled=0.75 sections=10 anchor=top_center y=10
```

This draws a red bar at the top of the screen, twice the normal height, three quarters full, in 10 segments.

Segment dividers are left out if the bar is too narrow to fit them.

## Images

Put the PNG in your mod or resource pack at:

```
assets/<namespace>/animationlib/hud/<path>.png
```

Refer to it as `<namespace>:<path>`, without the folder or `.png`. For example, `assets/mymod/animationlib/hud/heart.png` is `mymod:heart`:

```
/animationhud add @s icon image 2 2 texture=mymod:heart
```

A 16×16 image at scale `2 2` is drawn at 32×32.

`color=` tints the image by multiplying its colors. The default, white, leaves it unchanged.

After adding or changing an image, press **F3+T** to reload resources.

## Text

```
/animationhud add @s title text 1.5 1.5 anchor=top_center y=20 text=The boss has arrived!
```

- `text=` takes everything after it, including spaces, so put it last.
- `height=` sets the text height, and the scales are applied on top of it.
- Different values for `scale_w` and `scale_h` stretch the text.
- `width=` has no effect on text.

## Java API

Use `com.animationlib.api.Hud` on the **server side**.

### Adding

```java
ServerPlayer player = ...;

Hud.add(player, "mana", Hud.bar(1, 1)
        .color(0x3366FF)
        .filled(0.5f)
        .sections(10));

Hud.add(player, "icon", Hud.image(Identifier.parse("mymod:heart"), 2, 2));

Hud.add(player, "title", Hud.text("The boss has arrived!", 1.5f, 1.5f)
        .at(Hud.Anchor.TOP_CENTER, 0, 20));
```

### Editing and removing

`edit` passes you the current element and expects the changed one back:

```java
Hud.edit(player, "mana", element -> element.filled(0.8f));
Hud.remove(player, "mana");
Hud.clear(player);
```

Without a player, `edit` and `remove` apply to everyone who has that id:

```java
Hud.edit("boss", element -> element.filled(0.25f));
Hud.remove("boss");
```

### Methods

| Method | Returns |
|---|---|
| `Hud.add(player, id, element)` | Nothing |
| `Hud.edit(player, id, change)` | `false` if the player has no element with that id |
| `Hud.edit(id, change)` | `false` if no player has that id |
| `Hud.remove(player, id)` | `false` if the player had no element with that id |
| `Hud.remove(id)` | `false` if no player had that id |
| `Hud.clear(player)` | Nothing |

`Hud.add` throws `IllegalArgumentException` if the id is empty, or an image has no texture.

### Building elements

Start with `Hud.bar(scaleW, scaleH)`, `Hud.image(texture, scaleW, scaleH)` or `Hud.text(text, scaleW, scaleH)`. Elements are immutable, so each method below returns a changed copy.

| Method | Sets |
|---|---|
| `.at(anchor, x, y)` | Position |
| `.size(width, height)` | Size before scaling (`0` for the default) |
| `.scale(scaleW, scaleH)` | Scale |
| `.color(0xRRGGBB)` | Color or tint |
| `.texture(identifier)` | Image |
| `.text(string)` | Text |
| `.filled(0..1)` | Bar fill |
| `.sections(count)` | Bar segments |
| `.type(type)` | `Hud.Type.BAR`, `IMAGE` or `TEXT` |

Values outside the allowed range are clamped.

## Troubleshooting

| Problem | What to check |
|---|---|
| Nothing appears | The element may be off screen. Remove it and add it again without `anchor`, `x` or `y` |
| An image doesn't appear | Check the file path and the `texture=` id, then press F3+T. The game log names the path it looked for |
| `An image needs texture=<namespace:path>` | Add `texture=` to your image command |
| `No HUD with id ...` | That player has no element with that id. Elements are cleared when they leave |
| `Expected key=value` | An option is missing `=`, or has a space around it |
