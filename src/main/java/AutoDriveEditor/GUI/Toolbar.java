package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.DepthAlignButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.EditLocationButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.HorizontalAlignButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.LineAlignButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.VerticalAlignButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Experimental.*;
import AutoDriveEditor.GUI.Buttons.Toolbar.Curves.BezierCurveButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Display.*;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.AddMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.DeleteMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.EditMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.*;
import AutoDriveEditor.Managers.GameControlsManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;

public class Toolbar extends JPanel {

    // width of the label under each button, in pixels
    private static final int LABEL_WIDTH = 64;
    private static final int BUTTON_COLUMNS = 4;

    public Toolbar() {

        // Constructor
        setLayout(new MigLayout("hidemode 3, wrap 1, gap 0 2"));
        setOpaque(false);

        // Add the toolbar panel to the JLayeredPane
        JLayeredPane layeredPane = getMapPanel().getRootPane().getLayeredPane();
        layeredPane.add(this, JLayeredPane.POPUP_LAYER);

        //
        // Node panel
        //

        JPanel nodePanel = addButtonPanel("toolbar_nodes", NODE_PANEL_ICON);
        addToolbarButton(new MultiSelectButton(nodePanel));
        addToolbarButton(new MoveNodeButton(nodePanel));
        addToolbarButton(new NormalConnectionButton(nodePanel));
        addToolbarButton(new AddPrimaryNodeButton(nodePanel));
        addToolbarButton(new DualConnectionButton(nodePanel));
        addToolbarButton(new AddSecondaryNodeButton(nodePanel));
        addToolbarButton(new ReverseConnectionButton(nodePanel));
        addToolbarButton(new SwapNodePriorityButton(nodePanel));
        addToolbarButton(new FlipDirectionButton(nodePanel));
        addToolbarButton(new RotationButton(nodePanel));
        addToolbarButton(new DeleteNodeButton(nodePanel));

        //
        // Curve panel
        //

        JPanel curvesPanel = addButtonPanel("toolbar_curves", CURVE_PANEL_ICON);
        addToolbarButton(new BezierCurveButton(curvesPanel));

        //
        // Marker panel
        //

        JPanel markerPanel = addButtonPanel("toolbar_markers", MARKER_PANEL_ICON);
        addToolbarButton(new AddMarkerButton(markerPanel));
        addToolbarButton(new EditMarkerButton(markerPanel));
        addToolbarButton(new DeleteMarkerButton(markerPanel));

        //
        // Alignment panel
        //

        JPanel alignPanel = addButtonPanel("toolbar_align", ALIGNMENT_PANEL_ICON);
        addToolbarButton(new HorizontalAlignButton(alignPanel));
        addToolbarButton(new VerticalAlignButton(alignPanel));
        addToolbarButton(new DepthAlignButton(alignPanel));
        addToolbarButton(new LineAlignButton(alignPanel));
        addToolbarButton(new EditLocationButton(alignPanel));

        //
        // Node/Connection visibility panel
        //

        JPanel visibilityPanel = addButtonPanel("toolbar_display", VISIBILITY_PANEL_ICON);
        addToolbarButton(new HideNodeButton(visibilityPanel));
        addToolbarButton(new HideRegularConnectionsButton(visibilityPanel));
        addToolbarButton(new HideSubprioConnectionsButton(visibilityPanel));
        addToolbarButton(new HideDualConnectionsButton(visibilityPanel));
        addToolbarButton(new HideReverseConnectionsButton(visibilityPanel));

        //
        // Early testing, may not make it into release..
        //
        if (EXPERIMENTAL) {
            JPanel experimentalPanel = addButtonPanel("toolbar_experimental", EXPERIMENTAL_PANEL_ICON);
            addToolbarButton(new ArcSplineButton(experimentalPanel));
            addToolbarButton(new TestButton(experimentalPanel));
            addToolbarButton(new RoadConnection(experimentalPanel));
            addToolbarButton(new ScaleButton(experimentalPanel));
            //addToolbarButton(new BoundaryButton(experimentalPanel));
        }

        GameControlsManager.updateToolbar();

        // Calculate toolbar location

        setSize(getPreferredSize());
        Point mapPanelLocation = SwingUtilities.convertPoint(getMapPanel(), getMapPanel().getLocation(), layeredPane);

        // Set the initial position of the toolbar panel on the left-hand side, centered vertically
        setLocation(mapPanelLocation);

    }

    // Every group stays open: a header, then its buttons with their labels.
    private JPanel addButtonPanel(String title, String icon) {
        JLabel header = new JLabel(getLocaleString(title), getSVGIcon(icon), SwingConstants.LEADING);
        header.putClientProperty("FlatLaf.style", "font: bold");
        add(header, "gaptop 4");

        JPanel subPanel = new JPanel(new MigLayout("hidemode 3, wrap " + BUTTON_COLUMNS + ", insets 0 4 0 0, gap 2 2", "[fill, sizegroup toolbar]"));
        subPanel.setOpaque(false);
        add(subPanel);
        return subPanel;
    }

    private void addToolbarButton(BaseButton toolbarButton) {
        buttonManager.addButton(toolbarButton);
        toolbarButton.showLabel(LABEL_WIDTH);
        AbstractButton button = toolbarButton.getButton();
        if (button != null) button.setMargin(new Insets(2, 2, 2, 2));
    }
}
