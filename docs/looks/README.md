# Looks to come

Designs the user has seen and wants kept ("The visual is for later, keep the designs", 2026-12-26). **None of them is in the game.** They are sketches: one pose, standing still, drawn with the
game's own tools on 51 x 51 squares. When they are built (PLAN-RPG.md, steps 2 and 4), the movements are still to be drawn: walk, run, strike, hit, fall.

## The player in the gear of each zone (step 2)

![The shaman in the ten armors and ten staffs](player-gear.png)

The body is `Shaman` (module `art`), its shape unchanged. What changes with the armor: the robe's colour and grain, the tunic, the collar's fur, the hood. With the staff: its wood, its head, its light. The antlers,
the red feathers, the painted face, the belt and the pouch stay.

| Zone | Armor | Robe | Grain | Tunic | Collar | Hood | Staff | Wood | Light |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Woven Grass Vest | 7FA24A | LOCKS | C9C27A | D8CBB0 | 8A6A3A | Willow Stick | 8A6A40 | 9CD860 |
| 2 | Bark Jerkin | 7A5232 | BARK | A8804E | 8FA860 | 5A3E28 | Thorn Staff | 5E4028 | E86A5A |
| 3 | Reed Scale Coat | 3E6E58 | SCALES | 86A888 | A8B080 | 34503E | Bogwood Staff | 4A4A30 | 9CF070 |
| 4 | Sandhide Robe | D8B070 | CLOTH | F0DCA8 | F4E8CC | B07C40 | Sunbleached Staff | D8C8A0 | FFD850 |
| 5 | Redstone Mail | A8482E | STONE | D88850 | E0B080 | 70382A | Canyon Totem | 8A5030 | FF9A50 |
| 6 | Wolfpelt Cloak | 7C828C | FUR | B4B8C0 | ECECEC | 5A606C | Stormpeak Staff | 6A5A50 | FFF080 |
| 7 | Frostweave Mantle | A8D0E8 | WOOL | E4F4FC | FFFFFF | 6A9AC0 | Rime Staff | 88A8C0 | A0E8FF |
| 8 | Crystal Plate | 9A78D0 | GRIT | D8C0F8 | C8F0F0 | 6A50A0 | Glimmer Rod | 7070A0 | E090FF |
| 9 | Cinder Hauberk | 3E3638 | SCALES | D8602A | 6A5A58 | 2C2628 | Ember Staff | 3A3032 | FF7A28 |
| 10 | Dragonscale Armor | A02828 | SCALES | E0A848 | E8DCC0 | 601818 | Dragonbone Staff | E8DCC0 | FF4038 |

The ten staff heads, as they were sketched: a method of `Shaman`, called in `staff()` in place of the two arms of wood and the stone. `Z` is the zone from 0, `x, y` the staff's top, `lx, ly` the middle of its
head, `r` its half width; `WOOD` and `LIGHT` are the table's.

```java
/** A sketch of each zone's staff head. */
private void top(double x, double y, double lx, double ly, double r) {
    Skin gem = Skin.of(LIGHT).round(0.05).lift(1), leaf = Skin.of(0x6FB04A).round(0.03), ice = Skin.of(LIGHT).round(0.02);
    switch (Z) {
        case 0 -> { p.part(tube(x, y, r, x + 0.010, y - 0.11, r * 0.7), wood); p.part(blob(x, y - 0.05, x + 0.05, y - 0.10, x + 0.07, y - 0.04), leaf); p.part(blob(x, y - 0.02, x - 0.05, y - 0.07, x - 0.065, y - 0.01), leaf); }
        case 1 -> { p.part(tube(x, y, r, x + 0.005, y - 0.12, r * 0.8), wood); for (int i = 0; i < 5; i++) { int w = i % 2 == 0 ? 1 : -1; double t = y + 0.10 - i * 0.05; p.part(tube(x, t, r * 0.9, x + w * 0.060, t - 0.035, r * 0.35), wood.soft()); } p.part(oval(lx, ly - 0.02, 0.030, 0.034), gem); }
        case 2 -> { p.part(tube(x, y, r, x + 0.045, y - 0.07, r, x + 0.010, y - 0.125, r, x - 0.040, y - 0.080, r * 0.7), wood); p.part(oval(x + 0.002, y - 0.055, 0.026, 0.030), gem); p.glow(x, y - 0.055, 0.10, LIGHT); }
        case 3 -> { for (int i = 0; i < 8; i++) { double q = Math.PI / 4 * i; p.part(tube(lx, ly, r * 0.8, lx + 0.080 * Math.cos(q), ly + 0.080 * Math.sin(q), r * 0.35), Skin.of(Tones.GOLD).round(0.02)); } p.part(oval(lx, ly, 0.044, 0.044), gem); p.glow(lx, ly, 0.13, LIGHT); }
        case 4 -> { for (int i = 0; i < 3; i++) { double t = y + 0.06 - i * 0.065; p.part(poly(x - 0.045, t, x + 0.045, t, x + 0.050, t - 0.060, x - 0.050, t - 0.060), Skin.of(i == 1 ? 0xE0A050 : 0xB4502E).grain(Grain.GRIT)); p.square(x - 0.020, t - 0.035, 0x2A1810); p.square(x + 0.020, t - 0.035, 0x2A1810); } }
        case 5 -> { p.part(poly(x + 0.02, y - 0.16, x - 0.045, y - 0.06, x + 0.000, y - 0.065, x - 0.025, y + 0.02, x + 0.055, y - 0.085, x + 0.012, y - 0.085), gem); p.glow(x, y - 0.07, 0.14, LIGHT); }
        case 6 -> { p.part(poly(x - 0.015, y + 0.01, x - 0.075, y - 0.070, x - 0.010, y - 0.030), ice.soft()); p.part(poly(x + 0.015, y + 0.01, x + 0.075, y - 0.080, x + 0.015, y - 0.030), ice.soft()); p.part(poly(x - 0.028, y, x, y - 0.165, x + 0.028, y), ice); p.glow(x, y - 0.07, 0.13, LIGHT); }
        case 7 -> { p.part(poly(lx, ly - 0.090, lx + 0.046, ly - 0.025, lx + 0.030, ly + 0.055, lx - 0.030, ly + 0.055, lx - 0.046, ly - 0.025), gem); p.square(lx - 0.015, ly - 0.030, Tones.WHITE); p.glow(lx, ly, 0.15, LIGHT); }
        case 8 -> { p.part(poly(x - 0.055, y - 0.040, x + 0.055, y - 0.040, x + 0.030, y + 0.02, x - 0.030, y + 0.02), Skin.of(0x4A4048).round(0.02)); p.part(blob(x - 0.045, y - 0.040, x - 0.050, y - 0.090, x, y - 0.180, x + 0.035, y - 0.100, x + 0.045, y - 0.040), gem); p.part(blob(x - 0.020, y - 0.040, x, y - 0.110, x + 0.022, y - 0.040), Skin.of(0xFFE070).lift(1)); p.glow(x, y - 0.08, 0.17, LIGHT); }
        default -> { p.part(tube(x, y, r * 1.5, x - 0.065, y - 0.045, r * 1.2, x - 0.040, y - 0.145, r * 0.5), wood); p.part(tube(x, y, r * 1.5, x + 0.065, y - 0.045, r * 1.2, x + 0.040, y - 0.145, r * 0.5), wood); p.part(oval(lx, ly, 0.040, 0.040), gem); p.square(lx, ly, 0x2A0808); p.glow(lx, ly, 0.17, LIGHT); }
    }
}
```

## The five members of the Cult of the Shadow (step 4)

![The cult's five members](cult-lamps.png)

The stranger's cloak, hood and lamp (`Villager.stranger()`, module `art`). The lamp, its glow and the clasp of the cloak take the colour of the personality (`Personality.color`) instead of the stranger's violet: `B07CE8` for the glow and the
clasp, and for the glass of the lamp the same mixed with 35% white. The ring at their feet has that colour too.

| Kind | Traitor | Honorable | Vengeful | Mercenary |
|---|---|---|---|---|
| 78DC8C | C85AE6 | 5AA0FF | F05046 | FABE3C |
