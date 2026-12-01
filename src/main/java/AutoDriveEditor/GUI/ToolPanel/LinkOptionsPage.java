package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.LegendColours;
import AutoDriveEditor.GUI.Help.LegendModel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Link tool's page of the Tool panel: link type (with its legend symbol), node type of the new
 * nodes, node spacing, Continuous, and the pending links with Apply and Cancel.
 */
public class LinkOptionsPage extends JPanel {

    private final Map<LinkType, JRadioButton> typeButtons = new EnumMap<>(LinkType.class);
    private final JCheckBox continuous = new JCheckBox(getLocaleString("toolpanel_continuous"));
    private final JPanel pendingSection = new JPanel(new MigLayout("insets 6 0 0 0, gap 6 4", "[grow, fill][][]"));
    private final JLabel pendingLabel = new JLabel();

    public LinkOptionsPage() {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);

        add(new JLabel(getLocaleString("toolpanel_link_type_label")));
        JPanel types = new JPanel(new MigLayout("wrap 2, insets 0 8 0 0, gap 8 2", "[][]"));
        types.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        List<LegendModel.ConnectionRow> rows = LegendModel.connectionRows(LegendColours.fromEditorSettings());
        LinkType[] order = {LinkType.ONE_WAY, LinkType.TWO_WAY, LinkType.REVERSE, LinkType.REVERSE_PLUS_ONE_WAY};
        for (int i = 0; i < order.length; i++) {
            LinkType type = order[i];
            JRadioButton radio = new JRadioButton(getLocaleString("toolpanel_link_type_" + type.name().toLowerCase(Locale.ROOT)));
            radio.setOpaque(false);
            radio.setFocusable(false);
            radio.addActionListener(e -> ToolSettings.setLinkType(type));
            group.add(radio);
            typeButtons.put(type, radio);
            types.add(radio);
            types.add(new JLabel(LegendSymbols.connection(rows.get(i).main)));
        }
        add(types);

        add(new NodeTypeChooser("toolpanel_new_nodes_label"), "gaptop 4");
        add(new SpacingSlider(), "gaptop 4");

        continuous.setOpaque(false);
        continuous.setFocusable(false);
        continuous.setToolTipText(getLocaleString("toolpanel_continuous_tooltip"));
        continuous.addActionListener(e -> {
            EditorXML.bContinuousConnections = continuous.isSelected();
            AutoDriveEditor.GUI.ActionBar.refreshAllStates();
        });
        add(continuous);

        pendingSection.setOpaque(false);
        pendingSection.add(pendingLabel);
        JButton cancel = new JButton(getLocaleString("toolpanel_pending_cancel"));
        cancel.setFocusable(false);
        cancel.addActionListener(e -> LinkButton.cancelPending());
        JButton apply = new JButton(getLocaleString("toolpanel_pending_apply"));
        apply.setFocusable(false);
        apply.addActionListener(e -> LinkButton.applyPending());
        pendingSection.add(cancel);
        pendingSection.add(apply);
        add(pendingSection, "gaptop 4");
        putClientProperty("pendingLabel", pendingLabel);

        Runnable follow = this::showState;
        addHierarchyListener(e -> {
            ToolSettings.removeListener(follow);
            LinkButton.removePendingListener(follow);
            if (getParent() != null) {
                ToolSettings.addListener(follow);
                LinkButton.addPendingListener(follow);
            }
        });
        showState();
    }

    private void showState() {
        JRadioButton type = typeButtons.get(ToolSettings.getLinkType());
        if (type != null) type.setSelected(true);
        continuous.setSelected(EditorXML.bContinuousConnections);
        int n = LinkButton.pendingCount();
        pendingLabel.setText(getLocaleString(n == 1 ? "toolpanel_pending_one" : "toolpanel_pending_many").replace("{n}", String.valueOf(n)));
        pendingSection.setVisible(n > 0);
        revalidate();
        repaint();
    }
}
