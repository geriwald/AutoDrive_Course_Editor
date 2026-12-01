package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.XMLConfig.ToolSettings;
import AutoDriveEditor.XMLConfig.ToolSettings.NodeType;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * Row 1 of every tool page: Node type, Main or Secondary, each card with its node dot in the node
 * colour. Shared by the Node tool and the new nodes of the Link tool; greyed out for other tools.
 */
public class NodeTypeChooser extends OptionRow {

    public NodeTypeChooser(boolean applies) {
        super("toolpanel_node_type_label", () -> ToolSettings.getNodeType().ordinal(),
                new OptionCard(getLocaleString("toolpanel_node_type_main"), CardGlyphs.node(true),
                        () -> ToolSettings.setNodeType(NodeType.MAIN)).describe("help_option_node_main_what"),
                new OptionCard(getLocaleString("toolpanel_node_type_secondary"), CardGlyphs.node(false),
                        () -> ToolSettings.setNodeType(NodeType.SECONDARY)).describe("help_option_node_secondary_what"));
        setApplies(applies);
        ToolPanelListeners.followToolSettings(this, this::sync);
    }
}
