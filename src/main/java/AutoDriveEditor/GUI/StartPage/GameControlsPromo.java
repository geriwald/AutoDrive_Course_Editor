package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.Managers.GameControlsManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bGameControls;

/**
 * A small banner under the start page cards that presents the Game Controls mode,
 * shows whether it is on, and toggles it.
 */
public final class GameControlsPromo {

    /** The locale keys the banner shows for one state of the mode. */
    public static final class Content {
        public final String titleKey = "startpage_gc_title";
        public final String introKey = "startpage_gc_line_game";
        // the same mouse glyphs and key caps as the Help panel
        public final List<GestureRow> gestures = Arrays.asList(
                new GestureRow(GestureRow.Mouse.LEFT_DRAG, "startpage_gc_gesture_pan"),
                new GestureRow(GestureRow.Mouse.LEFT_DRAG, "startpage_gc_gesture_select", "L-Shift"),
                new GestureRow(GestureRow.Mouse.RIGHT_DRAG, "startpage_gc_gesture_move"),
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "startpage_gc_gesture_add", "L-Ctrl"));
        public final String statusKey;
        public final String actionKey;

        private Content(String statusKey, String actionKey) {
            this.statusKey = statusKey;
            this.actionKey = actionKey;
        }
    }

    private GameControlsPromo() {}

    public static Content content(boolean gameControlsOn) {
        return gameControlsOn
                ? new Content("startpage_gc_status_on", "startpage_gc_turn_off")
                : new Content(null, "startpage_gc_enable");
    }

    public static JComponent create() {
        Banner banner = new Banner();
        banner.fill();
        return banner;
    }

    private static final class Banner extends JPanel {
        private static final int ARC = 14;

        Banner() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        }

        void fill() {
            removeAll();
            Content c = content(bGameControls);
            Font base = UIManager.getFont("Label.font");
            if (base == null) base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
            Color secondary = colour("Label.disabledForeground", new Color(0x8C8C8C));

            JPanel text = new JPanel();
            text.setOpaque(false);
            text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
            JLabel title = new JLabel(getLocaleString(c.titleKey), new GamepadIcon(), SwingConstants.LEFT);
            title.setIconTextGap(7);
            title.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 2f));
            text.add(title);
            text.add(Box.createVerticalStrut(4));
            JLabel intro = new JLabel(getLocaleString(c.introKey));
            intro.setForeground(secondary);
            text.add(intro);
            text.add(Box.createVerticalStrut(6));
            // glyph column, then what the gesture does
            JPanel gestures = new JPanel(new MigLayout("insets 0, gap 10 3", "[right][left]"));
            gestures.setOpaque(false);
            for (GestureRow r : c.gestures) {
                JPanel glyphs = new JPanel(new MigLayout("insets 0, gap 3, aligny center"));
                glyphs.setOpaque(false);
                if (!r.keys.isEmpty()) {
                    glyphs.add(new LegendSymbols.KeyCaps(r.keys));
                    JLabel plus = new JLabel("+");
                    plus.setForeground(secondary);
                    glyphs.add(plus);
                }
                glyphs.add(new JLabel(LegendSymbols.mouse(r.mouse)));
                gestures.add(glyphs);
                JLabel meaning = new JLabel(getLocaleString(r.meaningKey));
                meaning.setForeground(secondary);
                gestures.add(meaning, "wrap");
            }
            gestures.setAlignmentX(Component.LEFT_ALIGNMENT);
            text.add(gestures);
            if (c.statusKey != null) {
                text.add(Box.createVerticalStrut(6));
                JLabel status = new JLabel(getLocaleString(c.statusKey));
                status.setForeground(colour("Actions.Green", new Color(0x389E3C)));
                text.add(status);
            }
            add(text, BorderLayout.CENTER);

            // the actions sit under the text so the lines keep the banner's full width
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            actions.setOpaque(false);
            actions.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
            JButton toggle = new JButton(getLocaleString(c.actionKey));
            // FlatLaf ignores a margin set in the style property
            toggle.setMargin(new Insets(4, 12, 4, 12));
            toggle.addActionListener(e -> {
                GameControlsManager.setGameControls(!bGameControls);
                fill();
            });
            actions.add(toggle);
            add(actions, BorderLayout.SOUTH);

            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, ARC, ARC);
            g2.setColor(colour("TextField.background", Color.WHITE));
            g2.fill(shape);
            g2.setColor(colour("Component.borderColor", new Color(0xC2C2C2)));
            g2.draw(shape);
            g2.dispose();
        }
    }

    /** A small muted game controller, drawn so it follows the theme colours. */
    private static final class GamepadIcon implements Icon {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 16; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            Color line = colour("Label.disabledForeground", new Color(0x8C8C8C));
            Color accent = colour("Component.accentColor", new Color(0x2675BF));
            // body with two grips
            java.awt.geom.Path2D body = new java.awt.geom.Path2D.Float();
            body.moveTo(5, 4);
            body.lineTo(13, 4);
            body.curveTo(16.5, 4, 17.5, 9, 17.2, 12);
            body.curveTo(16.9, 14.6, 14.5, 14.8, 13.2, 12.6);
            body.lineTo(12.2, 11);
            body.lineTo(5.8, 11);
            body.lineTo(4.8, 12.6);
            body.curveTo(3.5, 14.8, 1.1, 14.6, 0.8, 12);
            body.curveTo(0.5, 9, 1.5, 4, 5, 4);
            body.closePath();
            g2.setStroke(new BasicStroke(1.2f));
            g2.setColor(line);
            g2.draw(body);
            // d-pad
            g2.draw(new java.awt.geom.Line2D.Float(3.6f, 7.5f, 6.6f, 7.5f));
            g2.draw(new java.awt.geom.Line2D.Float(5.1f, 6f, 5.1f, 9f));
            // buttons
            g2.setColor(accent);
            g2.fill(new java.awt.geom.Ellipse2D.Float(11.6f, 5.6f, 2.2f, 2.2f));
            g2.fill(new java.awt.geom.Ellipse2D.Float(13.4f, 7.6f, 2.2f, 2.2f));
            g2.dispose();
        }
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }
}
