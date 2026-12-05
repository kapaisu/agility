# UI toolkit

Agility draws its own UI on top of Minecraft's GUI renderer. Shapes are anti-aliased, text uses real TrueType fonts, and everything is snapped to the screen's actual pixels, so it stays sharp at every GUI scale. The same code runs on Minecraft 1.21 to 1.21.11 and 26.1 to 26.3.

```java
Font title = client.font(Font.Weight.SEMIBOLD, 14);
Font body = client.font(9);
Animation hover = new Animation(0).duration(140);

public void render(Canvas canvas, int mouseX, int mouseY, float delta) {
    float t = hover.to(Ui.contains(mouseX, mouseY, 40, 60, 200, 32) ? 1 : 0).value();
    canvas.shadow(20, 20, 240, 120, 14, 18, 0x80000000);
    canvas.rect(20, 20, 240, 120, 14, 0xfa17181b);
    canvas.text(title, "Settings", 36, 32, Ui.TEXT);
    canvas.rect(40, 60, 200, 32, 8, Colors.mix(Ui.SURFACE, Ui.HOVER, t));
    canvas.text(body, "Hover me", 52, 60 + (32 - body.lineHeight()) / 2, Ui.TEXT);
}
```

## Shapes

All coordinates are GUI units and accept fractions.

| Method | Draws |
| :--- | :--- |
| `rect(x, y, w, h, radius, argb)` | Filled rectangle with smooth corners |
| `rect(x, y, w, h, tl, tr, br, bl, argb)` | A radius per corner, clockwise from the top left |
| `outline(x, y, w, h, radius, thickness, argb)` | Rounded outline inside the rectangle |
| `circle(cx, cy, radius, argb)` | Filled circle |
| `shadow(x, y, w, h, radius, blur, argb)` | Soft shadow spreading `blur` units past the edges |
| `picture(picture, x, y, w, h)` | An uploaded `Picture` |

`fill` and `roundedRect` from earlier versions now go through the same path, so existing mods get smooth corners without changes.

## Text and fonts

`client.font(size)` returns Agility's built-in Inter. `client.font(weight, size)` picks regular, medium, semibold or bold. Digits are tabular, so counters do not shift as values change.

Load your own TrueType font from the mod JAR:

```java
byte[] data = getClass().getResourceAsStream("/assets/mymod/display.ttf").readAllBytes();
Font display = client.font(data, 24);
Font smaller = display.sized(12);
```

`width(text)` measures with kerning, `ascent()` is the distance from the top of the line to the baseline and `lineHeight()` is the distance between lines. `fit(text, maxWidth)` returns how many characters fit, for truncating and wrapping. Fonts are cheap handles; every size of a face shares one glyph cache. Glyphs render with three subpixel positions, so text spacing stays even at small sizes.

The built-in Inter covers Latin, Greek and Cyrillic. Characters outside the font draw as the font's missing glyph. The vanilla `text(String, int, int, int)` still draws Minecraft's font.

## Canvas state

```java
canvas.push();
canvas.translate(0, (1 - t) * 10);
canvas.opacity(t);
canvas.clip(x, y, w, h);
drawPanel(canvas);
canvas.pop();
```

`push` saves the translation, opacity and clip, and `pop` restores them. Translation moves everything, the integer methods and item icons included. Opacity multiplies the alpha of shapes, pictures and text. Clips intersect and work in whole GUI units. Pushes left open at the end of a frame are closed for you.

## Animation

`Animation` eases toward a target over a fixed duration. It reads the clock, so it needs no update call: set the target every frame and it restarts only when the target changes, from wherever it currently is.

```java
Animation open = new Animation(0).duration(220).easing(Easing.OUT_QUINT);
float t = open.to(visible ? 1 : 0).value();
```

`Spring` follows a moving target with physical motion, for dragging and smooth scrolling. Read `value()` once per frame.

```java
Spring scroll = new Spring(0);
scroll.to(Math.max(0, Math.min(maxScroll, scroll.target() - amount * 24)));
canvas.translate(0, -scroll.value());
```

`Easing` has the usual curves and `Easing.cubicBezier(x1, y1, x2, y2)` for CSS curves. `Colors.mix`, `fade` and `withAlpha` blend colours for hover and fade effects.

Players who prefer less motion can start the game with `-Dagility.reducedMotion=true`. Animations and springs then jump straight to their targets.

## Screens

`ClientScreen` adds lifecycle and input hooks next to the existing ones:

| Hook | When |
| :--- | :--- |
| `layout(width, height)` | The screen opens and whenever the window is resized |
| `mouseMoved(x, y)` | The cursor moves |
| `keyReleased(key, scancode, modifiers)` | A key is released |
| `pausesGame()` | Return true to pause singleplayer while open |
| `closesOnEscape()` | Return false to handle Escape yourself |

`client.mouseX()` and `mouseY()` give the cursor in GUI units outside screens too, for hover effects on the HUD.

## Settings

`context.config()` returns the mod's `Config`, stored in `configDirectory()/settings.properties`. It loads once and is shared, reads fall back to the default you pass when a key is missing or malformed, and it is saved atomically on shutdown. Call `save()` after a change you do not want to lose to a crash.

```java
Config config = context.config();
boolean enabled = config.flag("enabled", true);
config.set("enabled", !enabled).save();
```

## How it renders

Corner masks, ring masks, shadow tiles and glyphs are rasterized once at the real pixel size and packed into one 1024x1024 alpha atlas. Each shape is a handful of textured quads from that atlas, so a whole screen of panels and text usually ends up in very few draw calls. Masks for each corner are mirrored from a single quadrant.

- Nothing is allocated per frame by Agility once glyphs and masks are cached. On 1.21.6 and later Minecraft itself allocates a small record per quad.
- New glyphs or masks upload the changed part of the atlas once, before the frame draws.
- When the atlas fills up, it is cleared at the start of the next frame and refilled from what is still drawn.
- Radii and shadow tiles are limited to 255 real pixels. Larger values are clamped.
- The atlas is sampled at exactly one texel per pixel, so scaling the GUI pose yourself makes edges blocky. Use font sizes and dimensions instead.
- Item icons draw only while a world is loaded, because item data comes from the world on 26.x.

On 1.21 and 1.21.1, whose GUI draws immediately, Agility batches each shape or string into one draw. Their coloured texture shader drops pixels under 10% alpha, so Agility draws with the plain texture shader there, which keeps faint edge pixels and soft shadows.
