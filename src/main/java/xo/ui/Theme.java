package xo.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Colors and fonts of the dark theme, in one place so every screen looks consistent.
 */
public final class Theme {

    // backgrounds
    public static final Color BACKGROUND = new Color(0x0E1016);
    public static final Color SURFACE = new Color(0x161A23);
    public static final Color SURFACE_HIGH = new Color(0x1E2330);
    public static final Color BORDER = new Color(0x2A3040);

    // text
    public static final Color TEXT = new Color(0xE9ECF3);
    public static final Color TEXT_MUTED = new Color(0x8A93A8);
    public static final Color TEXT_FAINT = new Color(0x5A6276);

    // accents
    public static final Color ACCENT = new Color(0x7C83FF);
    public static final Color ACCENT_HOVER = new Color(0x9197FF);
    public static final Color X_COLOR = new Color(0x4FE3C1);
    public static final Color O_COLOR = new Color(0xFF6FA5);
    public static final Color SUCCESS = new Color(0x4ADE80);
    public static final Color WARNING = new Color(0xFBBF24);
    public static final Color DANGER = new Color(0xF87171);

    private static final String FAMILY = pickFamily();

    public static final Font TITLE = font(Font.BOLD, 34);
    public static final Font HEADING = font(Font.BOLD, 20);
    public static final Font BODY = font(Font.PLAIN, 14);
    public static final Font BODY_BOLD = font(Font.BOLD, 14);
    public static final Font SMALL = font(Font.PLAIN, 12);
    public static final Font LABEL = font(Font.BOLD, 11);

    private Theme() {
    }

    /** Prefers a modern system font (Segoe UI on Windows), then common fallbacks. */
    private static String pickFamily() {
        Set<String> available = new HashSet<>();
        try {
            available.addAll(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getAvailableFontFamilyNames()));
        } catch (RuntimeException e) {
            return Font.SANS_SERIF;
        }
        for (String candidate : new String[]{"Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue",
                "Roboto", "Noto Sans", "DejaVu Sans"}) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return Font.SANS_SERIF;
    }

    public static Font font(int style, float size) {
        return new Font(FAMILY, style, Math.round(size));
    }

    public static Color colorOf(xo.model.Symbol s) {
        return s == xo.model.Symbol.X ? X_COLOR : O_COLOR;
    }

    /** Color with alpha (0..255). */
    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    public static void antialias(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }
}
