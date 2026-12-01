package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.WrappedText;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The tooltip of a tool or an action button: its name in bold, its one description (the same text
 * the Help panel shows for it), and "Shortcut:" with the SVG key caps when it has a shortcut.
 */
public class ToolToolTip extends JToolTip {

    /** The client property of a component whose tooltip is a {@link ToolToolTip}: a {@code Supplier<JToolTip>}. */
    public static final String FACTORY = "ade.richToolTip";
    /** The description the tooltip shows, kept on its owner so it can be read back. */
    public static final String DESCRIPTION = "ade.richToolTipDescription";
    /** The client property holding the tooltip's name, as installed. */
    public static final String NAME = "ade.richToolTipName";
    private static final int TEXT_WIDTH = 280;

    /**
     * @param shortcut the shortcut as written in tooltips, e.g. "Shift + M", or empty for none
     * @param altKey   another key doing the same, e.g. "Backspace", or null
     */
    public ToolToolTip(String name, String description, String shortcut, String altKey) {
        setLayout(new MigLayout("wrap 1, insets 6 8 6 8, gap 0 4", "[]"));
        Color fg = UIManager.getColor("ToolTip.foreground");
        JLabel title = new JLabel(name);
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        if (fg != null) title.setForeground(fg);
        add(title);
        WrappedText text = new WrappedText(description);
        if (fg != null) text.setForeground(fg);
        // measured at its own width, so the tooltip is as tall as its text
        text.setSize(TEXT_WIDTH, 1);
        add(text, "w " + TEXT_WIDTH + "!");
        if (shortcut != null && !shortcut.isEmpty()) {
            JPanel row = new JPanel(new MigLayout("insets 0, gap 4 0", "", "[center]"));
            row.setOpaque(false);
            JLabel caption = new JLabel(getLocaleString("toolpanel_shortcut_caption"));
            caption.setForeground(UIManager.getColor("Label.disabledForeground"));
            row.add(caption);
            // "Delete / Backspace": one cap set per key, a slash between them
            java.util.List<String> alternatives = new java.util.ArrayList<>(Arrays.asList(shortcut.split("\\s+/\\s+")));
            if (altKey != null) alternatives.add(altKey);
            for (int i = 0; i < alternatives.size(); i++) {
                if (i > 0) {
                    JLabel or = new JLabel("/");
                    or.setForeground(UIManager.getColor("Label.disabledForeground"));
                    row.add(or);
                }
                row.add(new LegendSymbols.KeyCaps(keys(alternatives.get(i))));
            }
            add(row, "gaptop 2");
        }
    }

    private static List<String> keys(String shortcut) {
        return Arrays.asList(shortcut.split("\\s+\\+\\s+"));
    }

    @Override public Dimension getPreferredSize() { return getLayout().preferredLayoutSize(this); }

    // the background and border of a tooltip, and the content above; no tip text of its own
    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    /** The rich tooltip of a component that has one, else null: its {@code createToolTip()} calls this first. */
    @SuppressWarnings("unchecked")
    public static JToolTip createFor(JComponent owner) {
        Object factory = owner.getClientProperty(FACTORY);
        if (!(factory instanceof Supplier)) return null;
        JToolTip tip = ((Supplier<JToolTip>) factory).get();
        tip.setComponent(owner);
        return tip;
    }

    /** Gives a component this tooltip; its tooltip text stays the plain version, for accessibility. */
    public static void install(JComponent owner, String name, String description, String shortcut, String altKey) {
        owner.putClientProperty(FACTORY, (Supplier<JToolTip>) () -> new ToolToolTip(name, description, shortcut, altKey));
        owner.putClientProperty(DESCRIPTION, description);
        owner.putClientProperty(NAME, name);
        String plain = name + "\n" + description + (shortcut == null || shortcut.isEmpty() ? "" : "\n\n( Shortcut: " + shortcut
                + (altKey != null ? " / " + altKey : "") + " )");
        owner.setToolTipText(AutoDriveEditor.GUI.Help.ControlText.toHtml(plain));
    }

    /** A push button whose tooltip can be a {@link ToolToolTip}. */
    public static class Button extends JButton {
        public Button() { super(); }
        public Button(String text, Icon icon) { super(text, icon); }

        @Override
        public JToolTip createToolTip() {
            JToolTip tip = createFor(this);
            return tip != null ? tip : super.createToolTip();
        }
    }

    /** A toggle button whose tooltip can be a {@link ToolToolTip}. */
    public static class Toggle extends JToggleButton {
        @Override
        public JToolTip createToolTip() {
            JToolTip tip = createFor(this);
            return tip != null ? tip : super.createToolTip();
        }
    }
}
