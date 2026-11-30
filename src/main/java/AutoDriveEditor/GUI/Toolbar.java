package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.DepthAlignButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.DistributeEvenlyButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.EditLocationButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Alignment.FixHeightButton;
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
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.bSimplifiedAlignment;
import static AutoDriveEditor.XMLConfig.EditorXML.bToolbarLabels;
import static AutoDriveEditor.XMLConfig.EditorXML.bToolBarVisible;

public class Toolbar extends JPanel {

    private static final int GRID_COLUMNS = 4;
    // gap between the map edges and the toolbar plate, so no window edge clips it
    private static final int MAP_MARGIN = 6;

    // hidden when the simplified alignment tools are on: Align on line does their job
    private static final Set<String> AXIS_ALIGN_TOOLS = Set.of("HorizontalAlignButton", "VerticalAlignButton", "DepthAlignButton");
    private static Toolbar instance;

    private final JToggleButton labelToggle;
    private final List<JPanel> groupPanels = new ArrayList<>();
    private final List<BaseButton> toolbarButtons = new ArrayList<>();

    public Toolbar() {

        // Constructor
        setLayout(new MigLayout("hidemode 3, wrap 1, insets 4, gap 0 1", "[fill]"));
        setOpaque(false);

        // Icons only by default; the toggle shows a labelled row per tool
        labelToggle = new JToggleButton("Aa", bToolbarLabels);
        labelToggle.putClientProperty("JButton.buttonType", "toolBarButton");
        labelToggle.putClientProperty("FlatLaf.style", "font: -2 bold");
        labelToggle.setMargin(new Insets(1, 4, 1, 4));
        labelToggle.setFocusable(false);
        labelToggle.setToolTipText(getLocaleString("toolbar_labels_tooltip"));
        labelToggle.addActionListener(e -> setLabelsShown(labelToggle.isSelected()));
        // the toggle itself lives in the action bar (see ActionBar); this one drives the tests

        // Add the toolbar panel to the JLayeredPane
        JLayeredPane layeredPane = getMapPanel().getRootPane().getLayeredPane();
        layeredPane.add(this, JLayeredPane.POPUP_LAYER);

        //
        // Node panel
        //

        JPanel nodePanel = addButtonPanel("toolbar_nodes");
        // select, place nodes (Normal or Secondary mode) and set their priority, move, rotate,
        // merge, delete. Hiding Move in game controls mode lets the others close the gap.
        addToolbarButton(new MultiSelectButton(nodePanel));
        addToolbarButton(new AddPrimaryNodeButton(nodePanel));
        addToolbarButton(new SwapNodePriorityButton(nodePanel));
        addToolbarButton(new MoveNodeButton(nodePanel));
        addToolbarButton(new RotationButton(nodePanel));
        addToolbarButton(new MergeNodesButton(nodePanel));
        addToolbarButton(new DeleteNodeButton(nodePanel));

        //
        // Links panel: draw links, fix them, then the curves
        //

        JPanel linksPanel = addButtonPanel("toolbar_links");
        addToolbarButton(new NormalConnectionButton(linksPanel));
        addToolbarButton(new DualConnectionButton(linksPanel));
        addToolbarButton(new ReverseConnectionButton(linksPanel));
        addToolbarButton(new CycleConnectionTypeButton(linksPanel));
        addToolbarButton(new FlipDirectionButton(linksPanel));
        addToolbarButton(new CutLinkButton(linksPanel));
        addToolbarButton(new BezierCurveButton(linksPanel));
        if (EXPERIMENTAL) addToolbarButton(new ArcSplineButton(linksPanel));

        //
        // Marker panel
        //

        JPanel markerPanel = addButtonPanel("toolbar_markers");
        addToolbarButton(new AddMarkerButton(markerPanel));
        addToolbarButton(new EditMarkerButton(markerPanel));
        addToolbarButton(new DeleteMarkerButton(markerPanel));

        //
        // Alignment panel
        //

        JPanel alignPanel = addButtonPanel("toolbar_align");
        addToolbarButton(new HorizontalAlignButton(alignPanel));
        addToolbarButton(new VerticalAlignButton(alignPanel));
        addToolbarButton(new DepthAlignButton(alignPanel));
        addToolbarButton(new FixHeightButton(alignPanel));
        addToolbarButton(new LineAlignButton(alignPanel));
        addToolbarButton(new DistributeEvenlyButton(alignPanel));
        addToolbarButton(new EditLocationButton(alignPanel));

        //
        // Node/Connection visibility panel
        //

        JPanel visibilityPanel = addButtonPanel("toolbar_display");
        addToolbarButton(new HideNodeButton(visibilityPanel));
        addToolbarButton(new HideRegularConnectionsButton(visibilityPanel));
        addToolbarButton(new HideSubprioConnectionsButton(visibilityPanel));
        addToolbarButton(new HideDualConnectionsButton(visibilityPanel));
        addToolbarButton(new HideReverseConnectionsButton(visibilityPanel));

        //
        // Early testing, may not make it into release..
        //
        if (EXPERIMENTAL) {
            JPanel experimentalPanel = addButtonPanel("toolbar_experimental");
            addToolbarButton(new TestButton(experimentalPanel));
            addToolbarButton(new RoadConnection(experimentalPanel));
            addToolbarButton(new ScaleButton(experimentalPanel));
            //addToolbarButton(new BoundaryButton(experimentalPanel));
        }

        // every shortcut group is complete now: rebuild the tooltips that name it
        for (BaseButton toolbarButton : toolbarButtons) toolbarButton.updateTooltip();
        setLabelsShown(bToolbarLabels);
        GameControlsManager.updateToolbar();
        instance = this;
        // hiding the Tool Bar keeps its shortcuts: they are registered on the map panel
        ViewState.setApplier(ViewItem.TOOL_BAR, this::setVisible);
        setVisible(bToolBarVisible);
        applySimplifiedAlignment();

        // Calculate toolbar location

        Point mapPanelLocation = SwingUtilities.convertPoint(getMapPanel(), getMapPanel().getLocation(), layeredPane);

        // Set the initial position of the toolbar panel on the left-hand side, centered vertically
        setLocation(mapPanelLocation.x + MAP_MARGIN, mapPanelLocation.y + MAP_MARGIN);

    }

    JToggleButton getLabelToggle() { return labelToggle; }

    /** Shows or hides the labels of the toolbar rows and of the action bar; the "Aa" toggle calls it. */
    public static void setLabels(boolean shown) {
        if (instance != null) {
            instance.labelToggle.setSelected(shown);
            instance.setLabelsShown(shown);
        } else {
            bToolbarLabels = shown;
            ActionBar.setLabelsShown(shown);
        }
    }

    List<BaseButton> getToolbarButtons() { return toolbarButtons; }

    /** Switches every group between the icon grid and the labelled rows. */
    private void setLabelsShown(boolean shown) {
        bToolbarLabels = shown;
        for (JPanel groupPanel : groupPanels) {
            groupPanel.setLayout(shown
                    ? new MigLayout("hidemode 3, wrap 1, insets 0, gap 0 0", "[fill]")
                    : new MigLayout("hidemode 3, wrap " + GRID_COLUMNS + ", insets 0, gap 2 2", "[fill, sizegroup toolbar]"));
        }
        for (BaseButton toolbarButton : toolbarButtons) toolbarButton.showLabel(shown);
        ActionBar.setLabelsShown(shown);
        resizeToContent();
    }

    /** Turns the simplified alignment tools on or off and updates the toolbar at once. */
    public static void setSimplifiedAlignment(boolean on) {
        bSimplifiedAlignment = on;
        instance.applySimplifiedAlignment();
    }

    private void applySimplifiedAlignment() {
        for (BaseButton toolbarButton : toolbarButtons) {
            if (AXIS_ALIGN_TOOLS.contains(toolbarButton.getButtonID())) {
                if (bSimplifiedAlignment && buttonManager.getCurrentButton() == toolbarButton) buttonManager.deSelectAll();
                toolbarButton.getButton().setVisible(!bSimplifiedAlignment);
            }
            // the short labels depend on the setting
            toolbarButton.showLabel(bToolbarLabels);
        }
        resizeToContent();
    }

    private void resizeToContent() {
        // measure the new layout now: revalidate() only defers it off the EDT
        invalidateTree(this);
        setSize(getPreferredSize());
        revalidate();
        repaint();
    }

    private static void invalidateTree(Container container) {
        container.invalidate();
        for (Component child : container.getComponents()) {
            if (child instanceof Container) invalidateTree((Container) child);
        }
    }

    // Every group stays open: a slim header line, then its buttons.
    private JPanel addButtonPanel(String title) {
        JLabel header = new JLabel(getLocaleString(title));
        header.putClientProperty("FlatLaf.style", "font: -2 bold; foreground: $Label.disabledForeground");
        add(header, "split 2, growx 0, gaptop 3");
        add(new JSeparator(), "growx, gaptop 3");

        JPanel subPanel = new JPanel();
        subPanel.setOpaque(false);
        add(subPanel);
        groupPanels.add(subPanel);
        return subPanel;
    }

    private void addToolbarButton(BaseButton toolbarButton) {
        buttonManager.addButton(toolbarButton);
        toolbarButtons.add(toolbarButton);
    }

    // A plate in the theme's panel colour keeps the headers and labels readable on any map.
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color background = UIManager.getColor("Panel.background");
        g2.setColor(new Color(background.getRed(), background.getGreen(), background.getBlue(), 235));
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
        g2.setColor(UIManager.getColor("Component.borderColor"));
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
        g2.dispose();
    }
}
