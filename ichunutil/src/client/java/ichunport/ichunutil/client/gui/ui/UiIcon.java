/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Small pixel-art icons drawn with {@code fill} in any token colour (no textures, so they follow the theme). Each is an
 * 8x8 bitmap; {@link #draw} centres it in a box.
 */
public enum UiIcon
{
    SEARCH("..###...", ".#...#..", "#.....#.", "#.....#.", "#.....#.", ".#...#..", "..####..", "......##"),
    CLOSE("#......#", ".#....#.", "..#..#..", "...##...", "...##...", "..#..#..", ".#....#.", "#......#"),
    CHEVRON_DOWN("........", "........", "#......#", ".#....#.", "..#..#..", "...##...", "........", "........"),
    CHEVRON_RIGHT("..#.....", "...#....", "....#...", ".....#..", ".....#..", "....#...", "...#....", "..#....."),
    CHECK("........", ".......#", "......#.", ".....#..", "#...#...", ".#.#....", "..#.....", "........"),
    PLUS("...##...", "...##...", "...##...", "########", "########", "...##...", "...##...", "...##..."),
    MINUS("........", "........", "........", "########", "########", "........", "........", "........"),
    STAR("...##...", "...##...", "########", ".######.", "..####..", ".##..##.", ".#....#.", "........"),
    HEART("........", ".##..##.", "########", "########", ".######.", "..####..", "...##...", "........"),
    GEAR("...##...", ".######.", ".##..##.", "##....##", "##....##", ".##..##.", ".######.", "...##..."),
    ROTATE("..####..", ".#....#.", "#......#", "#.......", "#.....#.", "#....###", ".#....#.", "..###..."),
    EYE("........", "..####..", ".#....#.", "#..##..#", "#..##..#", ".#....#.", "..####..", "........"),
    LOCK("..####..", ".#....#.", ".#....#.", "########", "########", "###..###", "########", "########"),
    TRASH(".######.", "########", ".#.#.#..", ".#.#.#..", ".#.#.#..", ".#.#.#..", ".#.#.#..", "..####..");

    private final String[] rows;

    UiIcon(String... rows)
    {
        this.rows = rows;
    }

    /** Draws the icon centred in the box, scaled by whole pixels to fit (at least 1x). */
    public void draw(GuiGraphicsExtractor g, int x, int y, int w, int h, int color)
    {
        int scale = Math.max(1, Math.min(w, h) / 8);
        int ox = x + (w - 8 * scale) / 2, oy = y + (h - 8 * scale) / 2;
        for(int r = 0; r < 8; r++)
        {
            String row = rows[r];
            int c = 0;
            while(c < 8)
            {
                if(row.charAt(c) != '#')
                {
                    c++;
                    continue;
                }
                int start = c;
                while(c < 8 && row.charAt(c) == '#')
                {
                    c++;
                }
                g.fill(ox + start * scale, oy + r * scale, ox + c * scale, oy + (r + 1) * scale, color);
            }
        }
    }
}
