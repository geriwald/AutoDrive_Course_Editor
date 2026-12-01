package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.XMLConfig.ToolSettings;
import AutoDriveEditor.XMLConfig.ToolSettings.NodeType;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Node type row, first on the pages of the tools that use it: Main or Secondary, each card with
 * its node dot in the node colour. Shared by the Node tool and the new nodes of the Link tool.
 */
public class NodeTypeChooser extends OptionRow {

    public NodeTypeChooser() { this(ToolSettings::getNodeType, ToolSettings::setNodeType); }

    /** The same row on another setting (the Manoeuvre tool keeps its own node type). */
    public NodeTypeChooser(java.util.function.Supplier<NodeType> get, java.util.function.Consumer<NodeType> set) {
        super("toolpanel_node_type_label", () -> get.get().ordinal(),
                new OptionCard(getLocaleString("toolpanel_node_type_main"), CardGlyphs.node(true),
                        () -> set.accept(NodeType.MAIN)).describe("help_option_node_main_what"),
                new OptionCard(getLocaleString("toolpanel_node_type_secondary"), CardGlyphs.node(false),
                        () -> set.accept(NodeType.SECONDARY)).describe("help_option_node_secondary_what"));
        ToolPanelListeners.followToolSettings(this, this::sync);
    }
}
