package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Managers.IconManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.util.Collection;
import java.util.Locale;
import java.util.function.Function;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Speed row: AutoDrive's slowest corner where the tool is working ("Slowest 3 km/h (turn
 * 58°)"), and a toggle card for the speed view, the same switch as View › Speed View.
 */
public class SpeedRow extends OptionRow {

    private final JLabel value;

    public SpeedRow() {
        this(new JLabel(), speedViewCard());
    }

    private SpeedRow(JLabel value, OptionCard toggle) {
        super("toolpanel_speed_label", () -> EditorXML.bSpeedView ? 1 : 0, content(value, toggle), toggle);
        this.value = value;
        value.setFont(ToolPanel.textFont());
        setSpeed(null);
        // the menu, the toolbar button and the key switch it too: the card follows at once
        Runnable follow = this::sync;
        ViewState.addListener(follow);
        addHierarchyListener(e -> {
            ViewState.removeListener(follow);
            if (getParent() != null) ViewState.addListener(follow);
        });
    }

    private static JComponent content(JLabel value, OptionCard toggle) {
        JPanel p = new JPanel(new MigLayout("insets 0, gap 6 0", "[grow, fill][]", "[center]"));
        p.setOpaque(false);
        p.add(value, "wmin 0");
        p.add(toggle, "wmin pref");
        return p;
    }

    private static OptionCard speedViewCard() {
        FlatSVGIcon icon = IconManager.getSVGIcon(IconManager.BUTTON_SPEED_VIEW_ICON, 20, 20);
        OptionCard[] card = new OptionCard[1];
        card[0] = new OptionCard(getLocaleString("toolpanel_speed_view"),
                (g, ink, onAccent) -> icon.paintIcon(null, g, (OptionCard.Glyph.WIDTH - 20) / 2, 0),
                () -> ViewState.setShown(ViewItem.SPEED_VIEW, card[0].isSelected()));
        return card[0].describe("help_action_SpeedViewButton_what");
    }

    /** Shows this slowest corner, short ("3 km/h · 58°") so it never truncates, the full sentence as tooltip; null for none. */
    public void setSpeed(NodeSpeed slowest) {
        value.setText(shortText(slowest));
        value.setToolTipText(slowestText(slowest));
    }

    public String getValueText() { return value.getText(); }

    public String getValueToolTip() { return value.getToolTipText(); }

    /** "3 km/h · 58°", or "No slow-down". */
    public static String shortText(NodeSpeed slowest) {
        if (slowest == null || slowest.isUnlimited()) return getLocaleString("toolpanel_speed_none");
        return String.format(Locale.ROOT, getLocaleString("toolpanel_speed_short"), slowest.kmh, slowest.turnDegrees);
    }

    /** "Slowest 3 km/h (turn 58°)", or "No slow-down" when no corner slows AutoDrive down. */
    public static String slowestText(NodeSpeed slowest) {
        if (slowest == null || slowest.isUnlimited()) return getLocaleString("toolpanel_speed_none");
        return String.format(Locale.ROOT, getLocaleString("toolpanel_speed_value"), slowest.kmh, slowest.turnDegrees);
    }

    /** The slowest of these nodes whose speed is known, or null. */
    public static NodeSpeed slowestOf(Collection<MapNode> nodes, Function<MapNode, NodeSpeed> speedOf) {
        NodeSpeed slowest = null;
        for (MapNode n : nodes) {
            NodeSpeed s = speedOf.apply(n);
            if (s != null && (slowest == null || s.turnDegrees > slowest.turnDegrees)) slowest = s;
        }
        return slowest;
    }
}
