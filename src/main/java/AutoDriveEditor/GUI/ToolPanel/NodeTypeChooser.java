package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.XMLConfig.ToolSettings;
import AutoDriveEditor.XMLConfig.ToolSettings.NodeType;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.colourNodeRegular;
import static AutoDriveEditor.XMLConfig.EditorXML.colourNodeSubprio;

/** Main or Secondary for new nodes and for the Node tool, each with its node dot in the theme colour. */
public class NodeTypeChooser extends JPanel {

    private final JRadioButton main = new JRadioButton(getLocaleString("toolpanel_node_type_main"), new Dot(true));
    private final JRadioButton secondary = new JRadioButton(getLocaleString("toolpanel_node_type_secondary"), new Dot(false));

    /** @param labelKey the locale key of the row label, e.g. "Node type" or "New nodes" */
    public NodeTypeChooser(String labelKey) {
        super(new MigLayout("insets 0, gap 8 0", "[][][]"));
        setOpaque(false);
        add(new JLabel(getLocaleString(labelKey)));
        ButtonGroup group = new ButtonGroup();
        for (JRadioButton b : new JRadioButton[]{main, secondary}) {
            b.setOpaque(false);
            b.setFocusable(false);
            group.add(b);
            add(b);
        }
        main.addActionListener(e -> ToolSettings.setNodeType(NodeType.MAIN));
        secondary.addActionListener(e -> ToolSettings.setNodeType(NodeType.SECONDARY));
        Runnable follow = this::showType;
        ToolSettings.addListener(follow);
        addHierarchyListener(e -> {
            ToolSettings.removeListener(follow);
            if (getParent() != null) ToolSettings.addListener(follow);
        });
        showType();
    }

    private void showType() {
        (ToolSettings.getNodeType() == NodeType.MAIN ? main : secondary).setSelected(true);
    }

    /** The radio button's own circle, then a node dot in the node colour. */
    private static final class Dot implements Icon {
        private final boolean mainNode;

        Dot(boolean mainNode) { this.mainNode = mainNode; }

        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 12; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            AbstractButton b = (AbstractButton) c;
            Color fill = mainNode ? colourNodeRegular : colourNodeSubprio;
            g2.setColor(fill != null ? fill : Color.GRAY);
            g2.fillOval(x + 1, y + 1, 10, 10);
            if (b.isSelected()) {
                Color accent = UIManager.getColor("Component.accentColor");
                g2.setColor(accent != null ? accent : Color.WHITE);
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(x, y, 11, 11);
            }
            g2.dispose();
        }
    }
}
