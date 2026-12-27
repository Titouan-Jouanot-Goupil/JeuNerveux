package com.example.app.core;

import java.util.ArrayList;
import java.util.List;

/** A text with important words: between two stars in the files ("Bring me *three* of them"), drawn in a colour of their own. */
public final class Marked {

    /** One line of it, its stars still in; important: it begins between two of them. */
    public record Line(String text, boolean important) {
    }

    private Marked() {
    }

    public static String plain(String text) {
        return text.replace("*", "");
    }

    /** In as many lines as it takes, cut at its spaces, none wider than maxWidth. */
    public static List<Line> wrap(Gfx g, String text, TextStyle font, int maxWidth) {
        List<Line> lines = new ArrayList<>();
        boolean important = false;
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && g.stringWidth(font, Lang.asIs(plain(longer))) > maxWidth) {
                lines.add(new Line(line, important));
                important ^= stars(line) % 2 != 0;
                longer = word;
            }
            line = longer;
        }
        lines.add(new Line(line, important));
        return lines;
    }

    private static long stars(String text) {
        return text.chars().filter(c -> c == '*').count();
    }

    /** That text in pages of so many lines: as many whole sentences as a page holds, so that one reads a thought at a time. */
    public static List<List<Line>> pages(Gfx g, String text, TextStyle font, int maxWidth, int linesEach) {
        List<List<Line>> pages = new ArrayList<>();
        String page = "";
        for (String sentence : text.split("(?<=[.!?]\\*?) ")) {
            String longer = page.isEmpty() ? sentence : page + " " + sentence;
            if (!page.isEmpty() && wrap(g, longer, font, maxWidth).size() > linesEach) {
                pages.add(wrap(g, page, font, maxWidth));
                longer = sentence;
            }
            page = longer;
        }
        pages.add(wrap(g, page, font, maxWidth));
        return pages;
    }

    /** That line, its baseline at y. */
    public static void draw(Gfx g, Line line, int x, int y, TextStyle font, Rgb color, Rgb marked) {
        boolean important = line.important;
        for (String piece : line.text.split("\\*", -1)) {
            if (!piece.isEmpty()) {
                Ui.text(g, Lang.asIs(piece), x, y, font, important ? marked : color);
                x += g.stringWidth(font, piece);
            }
            important = !important;
        }
    }

    /** The whole text from the baseline y down, that many pixels a line; the height of the next one. */
    public static int paragraph(Gfx g, String text, int x, int y, int maxWidth, int lineHeight, TextStyle font, Rgb color, Rgb marked) {
        for (Line line : text.isEmpty() ? List.<Line>of() : wrap(g, text, font, maxWidth)) {
            draw(g, line, x, y, font, color, marked);
            y += lineHeight;
        }
        return y;
    }
}
