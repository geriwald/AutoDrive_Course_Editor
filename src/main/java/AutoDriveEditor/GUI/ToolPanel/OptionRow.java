package AutoDriveEditor.GUI.ToolPanel;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * One row of the Tool panel: its label in the label column, then a row of {@link OptionCard}s
 * side by side in one button group (or any other content). A row whose setting does not apply to
 * the current tool stays shown, greyed out as a whole (38 % opacity) and not clickable.
 */
public class OptionRow extends JPanel {

    /** The opacity of a row that does not apply to the tool. */
    public static final float GREYED_ALPHA = 0.38f;
    // every card row label, so all card rows share one label column; the spacing slider's longer
    // label is left out, so it never narrows the cards
    private static final String[] LABEL_KEYS = {"toolpanel_node_type_label", "toolpanel_link_type_label", "toolpanel_shape_label",
            "panel_curve_label_control_points", "toolpanel_selection_shape", "toolpanel_rotate_label"};

    private final String labelKey;
    private final JLabel label;
    private final List<OptionCard> cards = new ArrayList<>();
    private final IntSupplier current;
    private boolean applies = true;

    /** A row of exclusive cards; {@code current} gives the index of the card the settings hold. */
    public OptionRow(String labelKey, IntSupplier current, OptionCard... cards) {
        this(labelKey, current, cardStrip(cards), cards);
    }

    /** A row with its own content; the given cards (toggles, not exclusive) follow {@code current} as 1 = selected. */
    public OptionRow(String labelKey, IntSupplier current, JComponent content, OptionCard... cards) {
        super(new MigLayout("insets 0, gap 6 0", "[" + labelWidth() + "!][grow, fill]", "[center]"));
        setOpaque(false);
        this.labelKey = labelKey;
        this.current = current;
        label = new JLabel(getLocaleString(labelKey));
        label.setFont(ToolPanel.textFont());
        add(label);
        add(content, "growx, wmin 0");
        int lines = 1;
        for (OptionCard c : cards) lines = Math.max(lines, c.textLines());
        for (OptionCard c : cards) {
            c.setRowLines(lines);
            this.cards.add(c);
            c.addKeyListener(arrowKeys);
        }
        if (cards.length > 1) {
            ButtonGroup group = new ButtonGroup();
            for (OptionCard c : cards) group.add(c);
        }
        sync();
    }

    private static JComponent cardStrip(OptionCard[] cards) {
        JPanel strip = new JPanel(new GridLayout(1, cards.length, 4, 0));
        strip.setOpaque(false);
        for (OptionCard c : cards) strip.add(c);
        return strip;
    }

    /** The label column: the widest row label, so every row's cards start at the same x. */
    public static int labelWidth() {
        JLabel probe = new JLabel();
        FontMetrics fm = probe.getFontMetrics(ToolPanel.textFont());
        int w = 0;
        for (String key : LABEL_KEYS) w = Math.max(w, fm.stringWidth(getLocaleString(key)));
        return Math.max(84, w + 6);
    }

    /** Selects the card the settings hold; changes made elsewhere (a shortcut, the action bar) show here. */
    public void sync() {
        int i = current.getAsInt();
        if (cards.size() == 1) cards.get(0).setSelected(i == 1);
        else if (i >= 0 && i < cards.size()) cards.get(i).setSelected(true);
    }

    /** Shows the row live, or greyed out and not clickable when its setting does not apply to the tool. */
    public OptionRow setApplies(boolean applies) {
        this.applies = applies;
        label.setForeground(UIManager.getColor(applies ? "Label.foreground" : "Label.disabledForeground"));
        for (OptionCard c : cards) c.setEnabled(applies);
        repaint();
        return this;
    }

    public boolean applies() { return applies; }

    public String getLabelKey() { return labelKey; }

    public JLabel getLabel() { return label; }

    public List<OptionCard> getCards() { return cards; }

    @Override
    public void paint(Graphics g) {
        if (!applies) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(GREYED_ALPHA));
            super.paint(g2);
            g2.dispose();
        } else super.paint(g);
    }

    // Left and Right move along the row, as in a radio group
    private final KeyAdapter arrowKeys = new KeyAdapter() {
        @Override
        public void keyPressed(KeyEvent e) {
            int step = e.getKeyCode() == KeyEvent.VK_RIGHT ? 1 : e.getKeyCode() == KeyEvent.VK_LEFT ? -1 : 0;
            if (step == 0 || cards.size() < 2) return;
            int i = cards.indexOf((OptionCard) e.getSource());
            int next = Math.floorMod(i + step, cards.size());
            OptionCard card = cards.get(next);
            card.requestFocusInWindow();
            card.doClick(0);
            e.consume();
        }
    };
}
