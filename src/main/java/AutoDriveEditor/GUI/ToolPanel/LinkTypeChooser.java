package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.ToolSettings;

import java.util.Locale;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Link type row, after Node type on the pages of the tools that write links: One-way, Two-way,
 * Reverse, Reverse + one-way, each card with the link drawn in its map colour.
 */
public class LinkTypeChooser extends OptionRow {

    public LinkTypeChooser() {
        super("toolpanel_link_type_label", () -> ToolSettings.getLinkType().ordinal(), cards());
        ToolPanelListeners.followToolSettings(this, this::sync);
    }

    private static OptionCard[] cards() {
        LinkType[] types = LinkType.values();
        OptionCard[] cards = new OptionCard[types.length];
        for (LinkType type : types) {
            String key = type.name().toLowerCase(Locale.ROOT);
            // "Reverse + one-way" on two lines, as narrow as the other cards
            String text = getLocaleString("toolpanel_link_type_" + key).replace(" + ", " +\n");
            cards[type.ordinal()] = new OptionCard(text, CardGlyphs.link(type), () -> ToolSettings.setLinkType(type))
                    .describe("help_option_link_" + key + "_what");
        }
        return cards;
    }
}
