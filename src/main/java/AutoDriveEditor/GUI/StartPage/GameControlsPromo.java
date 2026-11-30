package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Managers.GameControlsManager;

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
        public final List<String> lineKeys = Arrays.asList("startpage_gc_line_game", "startpage_gc_line_mouse", "startpage_gc_line_ctrl");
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
            JLabel title = new JLabel(getLocaleString(c.titleKey));
            title.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 2f));
            text.add(title);
            text.add(Box.createVerticalStrut(4));
            for (String key : c.lineKeys) {
                JLabel line = new JLabel(getLocaleString(key));
                line.setForeground(secondary);
                text.add(line);
            }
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
            actions.add(Box.createHorizontalStrut(8));
            JButton learnMore = new JButton(getLocaleString("startpage_gc_learn_more"));
            learnMore.putClientProperty("JButton.buttonType", "borderless");
            learnMore.setForeground(colour("Component.linkColor", new Color(0x2675BF)));
            learnMore.setMargin(new Insets(4, 6, 4, 6));
            learnMore.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            learnMore.addActionListener(e -> TextPanel.setPanelVisible(true));
            actions.add(learnMore);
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

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }
}
