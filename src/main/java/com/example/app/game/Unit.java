package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.core.Rgb;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * A creature of the world: the shaman (type == null) or an animal.
 * Position (x, y) is the point between the feet, in world pixels.
 */
public class Unit {

    public static final int TEAM_PLAYER = 0;
    public static final int TEAM_WILD = 1;
    /** Bot shamans (4.3.0) use teams FIRST_BOT_TEAM, FIRST_BOT_TEAM + 1, ... */
    public static final int FIRST_BOT_TEAM = 2;
    /** Bot shaman owning this unit (its shaman, army and heroes), or null. */
    public com.example.app.game.bots.BotShaman bot;
    /** Colour of a bot side (feet ring, health bar), or null. */
    public Rgb sideColor;

    private static int nextId = 0;

    public final int id = nextId++;
    public final AnimalType type;
    public final boolean isPlayer;
    public int team;

    // POSITION / MOVEMENT
    public double x, y;
    public double homeX, homeY;
    public double moveX, moveY;       // desired direction this frame (length <= 1)
    public double moveSpeedMul = 1;   // extra speed factor this frame (catching up...)
    /** Measured velocity in pixels a second, smoothed over about 0.1 s (shots lead their target, 4.14.0). */
    public double velX, velY;
    public boolean facingLeft;

    // STATS
    public double maxHp, hp, dmg, atkInterval, speed, reach, radius;
    public double baseMaxHp, baseDmg;     // stats before level / hero scaling
    public int px;                    // sprite size in pixels
    public boolean elite, hero, boss;

    // STATE
    public boolean dead;
    public double atkTimer;
    public Unit target;
    public double thinkTimer;
    public double combatTimer = 99;   // seconds since the unit last took or dealt damage
    public double flashTimer;
    public double attackAnimTimer;
    public double animTime;
    public Unit lastAttacker;
    public WildPack pack;
    public int slot;
    public double goalX, goalY, goalSpeedMul = 1;
    public boolean hasGoal;
    public double wanderTimer;
    public Unit killer;

    // BUFFS
    public double buffDmgMul = 1, buffSpeedMul = 1, buffTimer;

    // BEHAVIORS (see Behaviors): kind of creature, cooldowns and status effects
    public final int kind;
    public final boolean flying;
    /** Height over the ground in pixels (a party flying over water with Wind Feathers, see World.flight). */
    public double hover;
    public double specialTimer, healTimer;   // ability cooldowns
    public double dashTime;                  // charging toward the target
    public boolean dashHit;
    public double poisonTime, poisonDps, poisonTick;
    public Unit poisonSource;
    public double fuse = -1;                 // exploder countdown (-1 = none)
    public double lifeTimer;                 // summoned: vanishes when it reaches 0
    public Unit summoner;                    // who called or split it
    public int summons;                      // summons of this unit still alive
    public boolean splitChild, enraged;
    public double breathTime = -1, breathAngle, breathFx;   // dragon fire breath
    /** Phoenix: seconds before its next flame nova; whether it already rose from its ashes in this fight. */
    public double novaTimer = 3;
    public boolean reborn;
    public double rewardMul = 1;             // summoned and split creatures give less

    // GRID (index of the next unit in the same cell) and separation push accumulated this tick
    int gridNext = -1;
    public boolean active = true;   // inside the simulated window around the player
    double sepX, sepY;

    public Unit(AnimalType type, int team, int tileSize) {
        this.type = type;
        this.isPlayer = type == null;
        this.team = team;
        this.kind = Behaviors.kindOf(type);
        this.flying = kind == Behaviors.FLYER || kind == Behaviors.DRAGON || kind == Behaviors.PHOENIX;
        if (type != null) {
            // Tamed creatures (army, heroes) have their own strength correction, see AnimalType.fixTamed
            boolean tamed = team != TEAM_WILD;
            maxHp = tamed ? type.tamedHp : type.hp;
            dmg = tamed ? type.tamedDmg : type.dmg;
            baseMaxHp = maxHp;
            baseDmg = dmg;
            atkInterval = type.atk;
            speed = type.speed;
            reach = type.reach * tileSize;
            boss = type.boss;
            elite = type.isElite();
            // A tamed boss or mini boss shrinks to a creature's size (its army copy and its hero)
            setSize(tamed ? type.tamedSize() : type.size, tileSize);
        }
        hp = maxHp;
        thinkTimer = Math.random() * 0.3;
        animTime = Math.random() * 10;
        atkTimer = Math.random() * 0.5;
    }

    /** Drawing scale: species strong for the zone the shaman is in look bigger (set by the world each frame). */
    public double drawScale = 1;

    /** Sprite size on screen (px times the drawing scale). */
    public int drawPx() {
        return (int) Math.round(px * drawScale);
    }

    public void setSize(double sizeTiles, int tileSize) {
        px = (int) Math.round(sizeTiles * tileSize);
        radius = px * 0.28;
    }

    /** Apply multipliers to the base stats, keeping the current health ratio. */
    public void rescale(double hpMul, double dmgMul) {
        double ratio = maxHp > 0 ? hp / maxHp : 1;
        maxHp = baseMaxHp * hpMul;
        hp = maxHp * ratio;
        dmg = baseDmg * dmgMul;
    }

    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void setHome(double x, double y) {
        homeX = x;
        homeY = y;
    }

    public boolean isAlive() {
        return !dead && hp > 0;
    }

    public double hpRatio() {
        return Math.max(0, hp) / maxHp;
    }

    public double distanceTo(Unit other) {
        double dx = other.x - x;
        double dy = other.y - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    public double distanceTo(double px, double py) {
        double dx = px - x;
        double dy = py - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** True if the other unit is close enough to be hit. */
    public boolean inReach(Unit other) {
        return distanceTo(other) <= reach + radius + other.radius;
    }

    public void moveToward(double tx, double ty) {
        double dx = tx - x;
        double dy = ty - y;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len > 0.001) {
            moveX = dx / len;
            moveY = dy / len;
        } else {
            moveX = 0;
            moveY = 0;
        }
    }

    public void stop() {
        moveX = 0;
        moveY = 0;
    }

    public double effectiveDamage() {
        return dmg * buffDmgMul;
    }

    public double effectiveSpeed() {
        return speed * buffSpeedMul * moveSpeedMul;
    }

    public String displayName() {
        if (type == null) {
            return "Shaman";
        }
        if (hero) {
            return "Hero " + type.displayName;
        }
        return type.displayName;
    }

    // DRAW

    public void draw(Graphics2D g2, int camX, int camY) {
        int dpx = drawPx();
        int sx = (int) x - camX;
        int sy = (int) y - camY;
        boolean moving = moveX != 0 || moveY != 0;

        // Shadow (allies get a green marker so the army is easy to tell apart)
        int shadowW = (int) (dpx * 0.55 * (hover > 0 ? 0.8 : 1));
        int shadowH = Math.max(4, dpx / 7);
        if (sideColor != null) {
            // A bot side: its colour under its shaman and its creatures
            int sw = isPlayer ? shadowW + 10 : shadowW, sh = isPlayer ? shadowH + 4 : shadowH;
            g2.setColor(new Color(sideColor.red(), sideColor.green(), sideColor.blue(), 90));
            g2.fillOval(sx - sw / 2, sy - dpx / 14 - (sh - shadowH) / 2, sw, sh);
            g2.setColor(AwtColor.of(sideColor));
            g2.setStroke(isPlayer ? HERO_STROKE : THIN);
            g2.drawOval(sx - sw / 2, sy - dpx / 14 - (sh - shadowH) / 2, sw, sh);
        } else if (team == TEAM_PLAYER && !isPlayer) {
            g2.setColor(ALLY_SHADOW);
            g2.fillOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
            g2.setColor(ALLY_RING);
            g2.setStroke(THIN);
            g2.drawOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
        } else {
            g2.setColor(SHADOW);
            g2.fillOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
        }

        // War Cry: a pulsing ember ring under the creature while the buff lasts, fading in its last second (4.20.8,
        // the user, #16 "more animation for 2 nd ability")
        if (buffTimer > 0 && buffDmgMul > 1) {
            double pulse = 0.5 + 0.5 * Math.sin(buffTimer * 9);
            int grow = 3 + (int) Math.round(4 * pulse);
            g2.setColor(new Color(255, 110, 40, (int) ((90 + 130 * pulse) * Math.min(1, buffTimer))));
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - grow, sy - dpx / 14 - grow / 2, shadowW + 2 * grow, shadowH + grow);
        }

        // Hero aura
        if (hero) {
            g2.setColor(HERO_RING);
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - 3, sy - dpx / 14 - 2, shadowW + 6, Math.max(4, dpx / 7) + 4);
        }

        boolean flash = flashTimer > 0;
        BufferedImage image;
        if (isPlayer) {
            String frame;
            if (attackAnimTimer > 0) {
                frame = facingLeft ? "attack_left" : "attack_right";
            } else {
                int n = moving && ((int) (animTime * 6) % 2 == 1) ? 2 : 1;
                frame = (facingLeft ? "left" : "right") + n;
            }
            image = Assets.player(frame, dpx, flash);
        } else {
            int frame = moving && ((int) (animTime * 7) % 2 == 1) ? 1 : 0;
            image = Assets.animal(type, facingLeft, flash ? Assets.V_FLASH : Assets.V_NORMAL, dpx, frame);
        }

        // Small hop while walking (the animal sprites have a single frame)
        int bob = 0;
        if (moving && !isPlayer) {
            bob = (int) (Math.abs(Math.sin(animTime * 10)) * dpx * 0.03);
        }
        int lunge = 0;
        if (attackAnimTimer > 0 && !isPlayer) {
            lunge = (int) (Math.sin(attackAnimTimer / 0.2 * Math.PI) * dpx * 0.12) * (facingLeft ? -1 : 1);
        }
        int iw = image.getWidth(), ih = image.getHeight();
        int lift = 0;
        if (hover > 0) {
            // Flying over water: hovering with a slow bob over its shadow
            lift = (int) (hover + Math.sin(flightClock() * 3 + x * 0.01) * hover * 0.18);
            if (isPlayer) {
                drawSpiritWings(g2, sx, sy - lift - (int) (ih * 0.5));
            }
        }
        int top = sy - (int) (ih * 0.95) - bob - lift;
        g2.drawImage(image, sx - iw / 2 + lunge, top, null);

        if (hero || (boss && team != TEAM_WILD)) {
            drawCrown(g2, sx, top);     // heroes gold, tamed bosses silver
        }
    }

    private static double flightClock() {
        return System.nanoTime() / 1e9;
    }

    /** Spectral wings of a flying shaman: two pale cyan wings that beat slowly. */
    private void drawSpiritWings(Graphics2D g2, int cx, int cy) {
        double t = flightClock();
        double beat = Math.sin(t * 5);
        int span = (int) (drawPx() * 0.75), lift = (int) (beat * drawPx() * 0.22);
        java.awt.Composite old = g2.getComposite();
        float alpha = (float) Math.min(1, hover / (World.HOVER_TILES * 48)) * 0.75f;
        g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, Math.max(0, Math.min(1, alpha))));
        for (int side = -1; side <= 1; side += 2) {
            int[] xs = {cx + side * 4, cx + side * span, cx + side * (int) (span * 0.8), cx + side * (int) (span * 0.45), cx + side * 4};
            int[] ys = {cy, cy - span / 2 - lift, cy - lift / 3, cy + span / 5, cy + 6};
            g2.setColor(SPIRIT_WING);
            g2.fillPolygon(xs, ys, xs.length);
            g2.setColor(SPIRIT_EDGE);
            g2.setStroke(THIN);
            g2.drawPolygon(xs, ys, xs.length);
            // Feather lines
            for (int f = 1; f <= 3; f++) {
                double k = f / 4.0;
                g2.drawLine(cx + side * 4, cy + 2, cx + side * (int) (span * (0.35 + 0.6 * k)), cy - (int) ((span / 2.0 + lift) * (1 - k)) + (int) (span * 0.15 * k));
            }
        }
        g2.setComposite(old);
    }

    private void drawCrown(Graphics2D g2, int cx, int top) {
        int dpx = drawPx();
        int w = Math.max(10, dpx / 4);
        int h = w / 2 + 2;
        int x0 = cx - w / 2;
        int y0 = top + dpx / 8;
        int[] xs = {x0, x0, x0 + w / 4, x0 + w / 2, x0 + 3 * w / 4, x0 + w, x0 + w};
        int[] ys = {y0 + h, y0, y0 + h / 2, y0, y0 + h / 2, y0, y0 + h};
        g2.setColor(hero ? HERO_RING : SILVER);
        g2.fillPolygon(xs, ys, xs.length);
        g2.setColor(hero ? new Color(120, 80, 0) : new Color(70, 70, 80));
        g2.setStroke(THIN);
        g2.drawPolygon(xs, ys, xs.length);
    }

    public void drawHealthBar(Graphics2D g2, int camX, int camY, boolean always) {
        int dpx = drawPx();
        if (!always && hp >= maxHp) {
            return;
        }
        int w = Math.max(24, (int) (dpx * 0.6));
        int h = boss ? 6 : 4;
        int sx = (int) x - camX - w / 2;
        int sy = (int) y - camY - (int) (dpx * 0.95) - 8;
        g2.setColor(BAR_BACK);
        g2.fillRect(sx - 1, sy - 1, w + 2, h + 2);
        g2.setColor(sideColor != null ? AwtColor.of(sideColor) : team == TEAM_PLAYER ? (hero ? HERO_RING : BAR_ALLY) : (elite ? Assets.ELITE_TINT : BAR_ENEMY));
        g2.fillRect(sx, sy, (int) (w * hpRatio()), h);
    }

    private static final Color SHADOW = new Color(0, 0, 0, 60);
    private static final Color ALLY_SHADOW = new Color(40, 200, 70, 70);
    private static final Color ALLY_RING = new Color(90, 255, 120, 150);
    private static final Color HERO_RING = new Color(255, 215, 60);
    private static final Color SILVER = new Color(215, 220, 230);
    private static final Color SPIRIT_WING = new Color(170, 240, 255, 150), SPIRIT_EDGE = new Color(230, 255, 255, 220);
    private static final Color BAR_BACK = new Color(20, 20, 20, 200);
    private static final Color BAR_ALLY = new Color(80, 220, 90);
    private static final Color BAR_ENEMY = new Color(230, 60, 50);
    private static final Stroke HERO_STROKE = new BasicStroke(2f);
    private static final Stroke THIN = new BasicStroke(1f);
}
