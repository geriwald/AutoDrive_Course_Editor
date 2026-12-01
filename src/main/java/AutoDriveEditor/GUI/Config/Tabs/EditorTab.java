package AutoDriveEditor.GUI.Config.Tabs;

import AutoDriveEditor.GUI.Labels.MapTooltips;

import AutoDriveEditor.Managers.SessionManager;
import AutoDriveEditor.GUI.StartPage.StartPage;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ItemEvent;

import AutoDriveEditor.GUI.Config.NodeSize;
import AutoDriveEditor.GUI.Config.NodeSizeControls;

import static AutoDriveEditor.Classes.Util_Classes.GUIUtils.makeCheckBox;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class EditorTab extends JPanel {

    public EditorTab() {

        setLayout(new MigLayout("center, insets 10 30 0 30", "[]", "[]15[]20[]20[]20[]"));

        // Network Label

        JLabel onlineLabel = new JLabel(getLocaleString("panel_config_tab_editor_network"));
        add(onlineLabel, "center, wrap");

        // Network panel

        JPanel onlinePanel = new JPanel(new MigLayout("center"));
        onlinePanel.putClientProperty("FlatLaf.style", "border: 10,10,10,10,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        FlatSVGIcon downloadIcon = getSVGIcon(DOWNLOAD_ICON);
        downloadIcon.setColorFilter(FlatSVGIcon.ColorFilter.getInstance()
                .add( new Color(0,92,255), null, new Color(68,143,255))
                .add( new Color(0,103,20), null, new Color(0,193,38)));
        JLabel networkIconLabel = new JLabel(downloadIcon);

        // Use online images checkbox

        JLabel enableOnlineImagesLabel = new JLabel(getLocaleString("panel_config_tab_editor_use_online_images"), JLabel.TRAILING);
        JCheckBox cbEnableOnlineImages = makeCheckBox(enableOnlineImagesLabel, getLocaleString("panel_config_tab_editor_use_online_images"), null, true, bUseOnlineMapImages);
        cbEnableOnlineImages.addItemListener(e -> bUseOnlineMapImages = e.getStateChange() == ItemEvent.SELECTED);
        enableOnlineImagesLabel.setLabelFor(cbEnableOnlineImages);
        onlinePanel.add(networkIconLabel, "gap 0 10 0 0");
        onlinePanel.add(enableOnlineImagesLabel);
        onlinePanel.add(cbEnableOnlineImages);

        add(onlinePanel, "center, grow, wrap");

        // Start page panel

        JLabel startPageLabel = new JLabel(getLocaleString("panel_config_tab_editor_startpage"));
        JPanel startPagePanel = new JPanel(new MigLayout("center"));
        startPagePanel.putClientProperty("FlatLaf.style", "border: 10,10,10,10,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        JLabel whatsNewLabel = new JLabel(getLocaleString("panel_config_tab_editor_whats_new"), JLabel.TRAILING);
        JCheckBox cbWhatsNew = makeCheckBox(whatsNewLabel, getLocaleString("panel_config_tab_editor_whats_new"), null, true, bShowWhatsNew);
        cbWhatsNew.addItemListener(e -> StartPage.setShowWhatsNew(e.getStateChange() == ItemEvent.SELECTED));
        whatsNewLabel.setLabelFor(cbWhatsNew);
        startPagePanel.add(whatsNewLabel);
        startPagePanel.add(cbWhatsNew);
        add(startPageLabel, "center, wrap");
        add(startPagePanel, "center, grow, wrap");

        // Map Movement Panel

        JLabel mapLabel = new JLabel(getLocaleString("panel_config_tab_editor_map"));
        JPanel mapPanel = new JPanel(new MigLayout("center"));
        mapPanel.putClientProperty("FlatLaf.style", "border: 10,10,10,10,@disabledForeground,1,16; background: darken($Panel.background,5%)");

        // Middle mouse button move checkbox

        FlatSVGIcon monitorIcon = getSVGIcon(MONITOR_ICON);
        addDarkColourFilter(true, monitorIcon, new Color(70,70,70), new Color(150,150,150));
        JLabel monitorIconLabel = new JLabel(monitorIcon);
        JLabel middleMouseMoveLabel = new JLabel(getLocaleString("panel_config_tab_editor_middle_mouse_move"), JLabel.TRAILING);
        JCheckBox cbMiddleMouseMove = makeCheckBox(middleMouseMoveLabel, getLocaleString("panel_config_tab_editor_middle_mouse_move"), null, true, bMiddleMouseMove);
        cbMiddleMouseMove.addItemListener(e -> bMiddleMouseMove = e.getStateChange() == ItemEvent.SELECTED);
        middleMouseMoveLabel.setLabelFor(cbMiddleMouseMove);
        middleMouseMoveLabel.setToolTipText(getLocaleString("panel_config_tab_editor_middle_mouse_move_tooltip"));
        cbMiddleMouseMove.setToolTipText(getLocaleString("panel_config_tab_editor_middle_mouse_move_tooltip"));
        mapPanel.add(monitorIconLabel, "span 1 3, gap 0 20 0 0");
        mapPanel.add(middleMouseMoveLabel);
        mapPanel.add(cbMiddleMouseMove, "wrap");

        // Lock toolbar checkbox

//        JLabel lockToolbarLabel = new JLabel(getLocaleString("panel_config_tab_mappanel_lock_toolbar") + "  ", JLabel.TRAILING);
//        JCheckBox cbLockToolbar = makeCheckBox(lockToolbarLabel, getLocaleString("panel_config_tab_mappanel_lock_toolbar"), null, true, bLockToolbarPosition);
//        cbLockToolbar.addItemListener(e -> bLockToolbarPosition = e.getStateChange() == ItemEvent.SELECTED);
//        lockToolbarLabel.setLabelFor(cbLockToolbar);
//        mapPanel.add(lockToolbarLabel);
//        mapPanel.add(cbLockToolbar, "wrap");
//
//        cbLockToolbar.addPropertyChangeListener(evt -> {
//            if ("UNCHECKEDHOT".equals(evt.getNewValue())) {
//                bLockToolbarPosition = false;
//            } else if ("CHECKEDHOT".equals(evt.getNewValue())) {
//                bLockToolbarPosition = true;
//            }
//        });

        // Maximum zoom level text field and buttons

//        JPanel zoomPanel = new JPanel();
//        zoomPanel.setBorder(new EmptyBorder(new Insets(3,0,0,0)));
//        zoomPanel.setLayout(new FlowLayout(FlowLayout.LEADING));

        JLabel maxZoomLabel = new JLabel(getLocaleString("panel_config_tab_editor_max_zoom"), JLabel.TRAILING);

        SpinnerModel spinnerValue = new SpinnerNumberModel(maxZoomLevel, 1, 250, 1);
        JSpinner spinner = new JSpinner(spinnerValue);
        spinner.setPreferredSize(new Dimension(50,20));

        spinner.addChangeListener(e -> {
            JSpinner spinner1 = (JSpinner) e.getSource();
            maxZoomLevel = (int) spinner1.getValue();
        });

        mapPanel.add(maxZoomLabel);
        mapPanel.add(spinner);
        add(mapLabel, "center, wrap");
        add(mapPanel, "center, grow, wrap");

        // Toolbar panel

        JLabel toolbarLabel = new JLabel(getLocaleString("panel_config_tab_editor_toolbar"));
        JPanel toolbarPanel = new JPanel(new MigLayout("center"));
        toolbarPanel.putClientProperty("FlatLaf.style", "border: 10,10,10,10,@disabledForeground,1,16; background: darken($Panel.background,5%)");

        JLabel legacyAlignmentLabel = new JLabel(getLocaleString("panel_config_tab_editor_legacy_alignment"), JLabel.TRAILING);
        legacyAlignmentLabel.setToolTipText(getLocaleString("panel_config_tab_editor_legacy_alignment_tooltip"));
        JCheckBox cbLegacyAlignment = makeCheckBox(legacyAlignmentLabel, getLocaleString("panel_config_tab_editor_legacy_alignment"), null, true, bLegacyAlignmentTools);
        cbLegacyAlignment.setToolTipText(getLocaleString("panel_config_tab_editor_legacy_alignment_tooltip"));
        cbLegacyAlignment.addItemListener(e -> SelectionTools.setLegacyShown(e.getStateChange() == ItemEvent.SELECTED));
        legacyAlignmentLabel.setLabelFor(cbLegacyAlignment);
        toolbarPanel.add(legacyAlignmentLabel);
        toolbarPanel.add(cbLegacyAlignment, "wrap");

        add(toolbarLabel, "center, wrap");
        add(toolbarPanel, "center, grow, wrap");

        // Display panel: the node size, applied live (was the Size + / Size - buttons)

        JLabel displayLabel = new JLabel(getLocaleString("panel_config_tab_editor_display"));
        JPanel displayPanel = new JPanel(new MigLayout("center"));
        displayPanel.putClientProperty("FlatLaf.style", "border: 10,10,10,10,@disabledForeground,1,16; background: darken($Panel.background,5%)");
        JLabel nodeSizeLabel = new JLabel(getLocaleString("panel_config_tab_editor_node_size"), JLabel.TRAILING);
        JSlider nodeSizeSlider = new JSlider(NodeSize.sliderMin(), NodeSize.sliderMax(), NodeSize.toSlider(NodeSize.clamp(nodeSize)));
        nodeSizeSlider.setMajorTickSpacing(10);
        nodeSizeSlider.setMinorTickSpacing(5);
        nodeSizeSlider.setPaintTicks(true);
        java.util.Hashtable<Integer, JLabel> labels = new java.util.Hashtable<>();
        for (int i = 10; i <= NodeSize.sliderMax(); i += 10) labels.put(i, new JLabel(String.valueOf(i / 10)));
        nodeSizeSlider.setLabelTable(labels);
        nodeSizeSlider.setPaintLabels(true);
        JLabel nodeSizeValue = new JLabel(String.format(java.util.Locale.ROOT, "%.1f", NodeSize.clamp(nodeSize)));
        boolean[] syncing = {false};
        nodeSizeSlider.addChangeListener(e -> {
            nodeSizeValue.setText(String.format(java.util.Locale.ROOT, "%.1f", NodeSize.fromSlider(nodeSizeSlider.getValue())));
            if (!syncing[0]) NodeSizeControls.apply(NodeSize.fromSlider(nodeSizeSlider.getValue()));
        });
        NodeSizeControls.addListener(() -> {
            syncing[0] = true;
            nodeSizeSlider.setValue(NodeSize.toSlider(NodeSize.clamp(nodeSize)));
            syncing[0] = false;
        });
        nodeSizeLabel.setLabelFor(nodeSizeSlider);
        nodeSizeLabel.setToolTipText(getLocaleString("panel_config_tab_editor_node_size_tooltip"));
        displayPanel.add(nodeSizeLabel);
        displayPanel.add(nodeSizeSlider, "w 260!");
        displayPanel.add(nodeSizeValue, "w 30!, wrap");
        // Why the slider matters less than it seems when zoomed out: NodeScreenSize caps the on-screen size
        JTextArea nodeSizeHint = new JTextArea(getLocaleString("panel_config_tab_editor_node_size_hint"));
        nodeSizeHint.setEditable(false);
        nodeSizeHint.setFocusable(false);
        nodeSizeHint.setOpaque(false);
        nodeSizeHint.setLineWrap(true);
        nodeSizeHint.setWrapStyleWord(true);
        nodeSizeHint.putClientProperty("FlatLaf.style", "font: -1; foreground: $Label.disabledForeground; border: 0,0,0,0");
        displayPanel.add(nodeSizeHint, "span 3, growx, w 10:10:n, wrap");
        // the hover boxes of nodes and links: Off, Simple or Detailed, also in the View menu
        JLabel tooltipsLabel = new JLabel(getLocaleString("panel_config_tab_editor_map_tooltips"), JLabel.TRAILING);
        JComboBox<MapTooltips> tooltipsBox = new JComboBox<>(MapTooltips.values());
        tooltipsBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                return super.getListCellRendererComponent(list, getLocaleString(((MapTooltips) value).localeKey), index, isSelected, cellHasFocus);
            }
        });
        tooltipsBox.setSelectedItem(MapTooltips.current());
        tooltipsBox.addActionListener(e -> MapTooltips.set((MapTooltips) tooltipsBox.getSelectedItem()));
        MapTooltips.addListener(() -> tooltipsBox.setSelectedItem(MapTooltips.current()));
        tooltipsLabel.setLabelFor(tooltipsBox);
        tooltipsLabel.setToolTipText(getLocaleString("panel_config_tab_editor_map_tooltips_tooltip"));
        tooltipsBox.setToolTipText(getLocaleString("panel_config_tab_editor_map_tooltips_tooltip"));
        displayPanel.add(tooltipsLabel);
        displayPanel.add(tooltipsBox, "span 2, wrap");
        add(displayLabel, "center, wrap");
        add(displayPanel, "center, grow, wrap");
    }
}
