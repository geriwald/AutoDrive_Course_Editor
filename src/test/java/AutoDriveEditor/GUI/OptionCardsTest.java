package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.ToolPanel.CardGlyphs;
import AutoDriveEditor.GUI.ToolPanel.SpacingSlider;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import com.formdev.flatlaf.FlatLightLaf;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** Option cards of the Tool panel (variant A): row order and greying per tool, cards and settings both ways. */
public class OptionCardsTest {

    private ToolSettings.NodeType node;
    private LinkType link;
    private ToolSettings.Shape shape;
    private boolean rect, snap;
    private int points;
    private Color green, blue, cyan, violet;

    @Before
    public void save() {
        SharedToolbar.get();
        node = ToolSettings.getNodeType();
        link = ToolSettings.getLinkType();
        shape = ToolSettings.getShape();
        rect = MultiSelectManager.useRectangularSelection;
        snap = EditorXML.bRotationSnapEnabled;
        points = EditorXML.curveControlPointDefault;
        green = EditorXML.colourConnectRegular;
        blue = EditorXML.colourConnectDual;
        cyan = EditorXML.colourConnectReverse;
        violet = EditorXML.colourConnectReverseOneWay;
    }

    @After
    public void restore() {
        ToolSettings.setNodeType(node);
        ToolSettings.setLinkType(link);
        ToolSettings.setShape(shape);
        MultiSelectManager.setUseRectangularSelection(rect);
        EditorXML.bUseRectangularSelection = rect;
        EditorXML.bRotationSnapEnabled = snap;
        EditorXML.curveControlPointDefault = points;
        EditorXML.colourConnectRegular = green;
        EditorXML.colourConnectDual = blue;
        EditorXML.colourConnectReverse = cyan;
        EditorXML.colourConnectReverseOneWay = violet;
        LinkButton.cancelPending();
        AutoDriveEditor.buttonManager.deSelectAll();
    }

    private static ToolPanel panelFor(String id) {
        BaseButton tool = SharedToolbar.byId(id);
        ToolPanel panel = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        panel.refresh(true);
        return panel;
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        collect(c, type, into);
        return into;
    }

    private static <T> void collect(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) collect((Container) ch, type, into);
        }
    }

    private static OptionRow row(Container c, String labelKey) {
        for (OptionRow r : all(c, OptionRow.class)) if (r.getLabelKey().equals(labelKey)) return r;
        throw new AssertionError("no row " + labelKey);
    }

    private static List<String> rowKeys(Container c) {
        List<String> keys = new ArrayList<>();
        for (OptionRow r : all(c, OptionRow.class)) keys.add(r.getLabelKey());
        return keys;
    }

    // --- 1. order and greying ---

    @Test
    public void everyToolShowsNodeTypeThenLinkTypeThenItsOwnOptions() {
        assertEquals(Arrays.asList("toolpanel_node_type_label", "toolpanel_link_type_label", "toolpanel_shape_label"),
                rowKeys(panelFor("LinkButton")).subList(0, 3));
        assertEquals(Arrays.asList("toolpanel_node_type_label", "toolpanel_link_type_label"), rowKeys(panelFor("NodeButton")));
        assertEquals(Arrays.asList("toolpanel_node_type_label", "toolpanel_link_type_label", "toolpanel_selection_shape"),
                rowKeys(panelFor("MultiSelectButton")));
        assertEquals(Arrays.asList("toolpanel_node_type_label", "toolpanel_link_type_label", "toolpanel_rotate_label"),
                rowKeys(panelFor("RotateButton")));
        assertEquals(Arrays.asList("toolpanel_node_type_label", "toolpanel_link_type_label"), rowKeys(panelFor("CutLinkButton")));
    }

    @Test
    public void rowsThatDoNotApplyAreGreyedAndNotClickable() {
        String[][] expected = {{"LinkButton", "true", "true"}, {"NodeButton", "true", "false"},
                {"MultiSelectButton", "false", "false"}, {"RotateButton", "false", "false"}, {"CutLinkButton", "false", "false"}};
        for (String[] e : expected) {
            ToolPanel p = panelFor(e[0]);
            OptionRow nodeRow = row(p, "toolpanel_node_type_label"), linkRow = row(p, "toolpanel_link_type_label");
            assertEquals(e[0] + " node type", Boolean.parseBoolean(e[1]), nodeRow.applies());
            assertEquals(e[0] + " link type", Boolean.parseBoolean(e[2]), linkRow.applies());
            for (OptionRow r : new OptionRow[]{nodeRow, linkRow}) for (OptionCard c : r.getCards()) assertEquals(r.applies(), c.isEnabled());
        }
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        OptionCard twoWay = row(panelFor("NodeButton"), "toolpanel_link_type_label").getCards().get(1);
        twoWay.doClick();
        assertEquals("a greyed card does nothing", LinkType.ONE_WAY, ToolSettings.getLinkType());
        assertEquals(0.38f, OptionRow.GREYED_ALPHA, 0.001f);
    }

    @Test
    public void theLinkToolCallsItsRowNodeTypeAndHasNoContinuousNorRadioButtons() {
        ToolPanel p = panelFor("LinkButton");
        assertFalse(rowKeys(p).contains("toolpanel_new_nodes_label"));
        assertTrue(all(p, JRadioButton.class).isEmpty());
        assertTrue(all(p, JCheckBox.class).isEmpty());
        for (JLabel l : all(p, JLabel.class)) assertFalse(String.valueOf(l.getText()), String.valueOf(l.getText()).contains("Continuous"));
    }

    // --- 2. cards and settings, both ways ---

    @Test
    public void nodeAndLinkTypeCardsFollowAndSetTheSharedSettings() {
        ToolPanel p = panelFor("LinkButton");
        List<OptionCard> nodes = row(p, "toolpanel_node_type_label").getCards();
        List<OptionCard> links = row(p, "toolpanel_link_type_label").getCards();
        nodes.get(1).doClick();
        assertEquals(ToolSettings.NodeType.SECONDARY, ToolSettings.getNodeType());
        ToolSettings.setNodeType(ToolSettings.NodeType.MAIN);
        assertTrue(nodes.get(0).isSelected());
        for (LinkType t : LinkType.values()) {
            links.get(t.ordinal()).doClick();
            assertEquals(t, ToolSettings.getLinkType());
        }
        ToolSettings.setLinkType(LinkType.TWO_WAY);
        assertTrue("follows L", links.get(1).isSelected());
        assertEquals("Reverse +\none-way", links.get(3).getText());
    }

    @Test
    public void shapeAndControlPointCardsFollowAndSetTheSettings() {
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        ToolPanel p = panelFor("LinkButton");
        OptionRow shapes = row(p, "toolpanel_shape_label");
        OptionRow cps = row(p, "panel_curve_label_control_points");
        assertFalse("control points only for Curve", cps.isVisible());
        shapes.getCards().get(1).doClick();
        assertEquals(ToolSettings.Shape.CURVE, ToolSettings.getShape());
        assertTrue(cps.isVisible());
        cps.getCards().get(2).doClick();
        assertEquals(3, EditorXML.curveControlPointDefault);
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        assertTrue(shapes.getCards().get(0).isSelected());
        assertNull("number cards have no icon", cps.getCards().get(0).getGlyph());
    }

    @Test
    public void selectionAndSnapCardsFollowAndSetTheSettings() {
        ToolPanel select = panelFor("MultiSelectButton");
        OptionRow sel = row(select, "toolpanel_selection_shape");
        sel.getCards().get(1).doClick();
        assertTrue(MultiSelectManager.useFreeformSelection);
        assertFalse(EditorXML.bUseRectangularSelection);
        MultiSelectManager.setUseRectangularSelection(true);
        select.refresh(false);
        assertTrue("follows a change made elsewhere", sel.getCards().get(0).isSelected());

        EditorXML.bRotationSnapEnabled = false;
        ToolPanel rotate = panelFor("RotateButton");
        OptionRow rot = row(rotate, "toolpanel_rotate_label");
        OptionCard snapCard = rot.getCards().get(0);
        assertFalse(snapCard.isSelected());
        snapCard.doClick();
        assertTrue(EditorXML.bRotationSnapEnabled);
        EditorXML.bRotationSnapEnabled = false;
        rotate.refresh(false);
        assertFalse("follows the action bar", snapCard.isSelected());
        assertEquals(1, all(rot, JSpinner.class).size());
    }

    // --- 3. link icons in the settings colours ---

    @Test
    public void linkIconsUseTheMapColoursOfTheSettings() {
        EditorXML.colourConnectRegular = new Color(0x10, 0xE0, 0x20);
        EditorXML.colourConnectDual = new Color(0x20, 0x30, 0xD0);
        EditorXML.colourConnectReverse = new Color(0x30, 0xD0, 0xE0);
        EditorXML.colourConnectReverseOneWay = new Color(0xA0, 0x50, 0xF0);
        assertTrue(contains(CardGlyphs.link(LinkType.ONE_WAY), EditorXML.colourConnectRegular));
        assertTrue(contains(CardGlyphs.link(LinkType.TWO_WAY), EditorXML.colourConnectDual));
        assertTrue(contains(CardGlyphs.link(LinkType.REVERSE), EditorXML.colourConnectReverse));
        OptionCard.Glyph rpo = CardGlyphs.link(LinkType.REVERSE_PLUS_ONE_WAY);
        assertTrue("violet line", contains(rpo, EditorXML.colourConnectReverseOneWay));
        assertTrue("one-way arrow", contains(rpo, EditorXML.colourConnectRegular));
        assertTrue("reverse arrow", contains(rpo, EditorXML.colourConnectReverse));
    }

    private static boolean contains(OptionCard.Glyph glyph, Color colour) {
        BufferedImage img = new BufferedImage(OptionCard.Glyph.WIDTH, OptionCard.Glyph.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        glyph.paint(g, Color.BLACK, false);
        g.dispose();
        for (int x = 0; x < img.getWidth(); x++)
            for (int y = 0; y < img.getHeight(); y++) if ((img.getRGB(x, y) & 0xFFFFFF) == (colour.getRGB() & 0xFFFFFF)) return true;
        return false;
    }

    @Test
    public void linkIconsAreDrawnPlainWithoutAnyOutlineOrHalo() {
        EditorXML.colourConnectRegular = new Color(0x10, 0xE0, 0x20);
        EditorXML.colourConnectDual = new Color(0x20, 0x30, 0xD0);
        EditorXML.colourConnectReverse = new Color(0x30, 0xD0, 0xE0);
        EditorXML.colourConnectReverseOneWay = new Color(0xA0, 0x50, 0xF0);
        for (LinkType t : LinkType.values()) {
            for (boolean onAccent : new boolean[]{false, true}) {
                for (Color ink : new Color[]{Color.BLACK, Color.WHITE}) {
                    BufferedImage img = new BufferedImage(OptionCard.Glyph.WIDTH, OptionCard.Glyph.HEIGHT, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = img.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    CardGlyphs.link(t).paint(g, ink, onAccent);
                    g.dispose();
                    for (int x = 0; x < img.getWidth(); x++)
                        for (int y = 0; y < img.getHeight(); y++) {
                            int argb = img.getRGB(x, y);
                            if ((argb >>> 24) == 0) continue;
                            Color c = new Color(argb);
                            assertFalse(t + " has an outline at " + x + "," + y, near(c, Color.BLACK) || near(c, Color.WHITE)
                                    || near(c, new Color(0x303030)) || near(c, new Color(0xd8d8d8)));
                        }
                }
            }
        }
    }

    // --- text one step smaller, like the Help panel ---

    @Test
    public void theToolPanelTextIsOneStepSmallerLikeTheHelp() {
        float body = GuidePanel.bodyFont().getSize2D();
        float base = UIManager.getFont("Label.font").getSize2D();
        assertEquals(base - 1, body, 0.01f);
        LinkButton.cancelPending();
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        ToolPanel p = panelFor("LinkButton");
        JComponent page = p.getOptionsPage();
        assertEquals("row label", body, row(p, "toolpanel_node_type_label").getLabel().getFont().getSize2D(), 0.01f);
        assertEquals("pending header", body, ((JLabel) page.getClientProperty("pendingLabel")).getFont().getSize2D(), 0.01f);
        for (String key : new String[]{"reverseButton", "cancelButton", "applyButton"})
            assertEquals(key, body, ((JComponent) page.getClientProperty(key)).getFont().getSize2D(), 0.01f);
        SpacingSlider slider = all(page, SpacingSlider.class).get(0);
        assertEquals("slider value", body, slider.getValueLabel().getFont().getSize2D(), 0.01f);
        for (JLabel l : all(slider, JLabel.class)) if (l.getText() != null && !l.getText().isEmpty()) assertTrue("slider labels " + l.getText(), l.getFont().getSize2D() <= body + 0.01f);
        assertTrue("state line", p.getStateLine().getFont().getSize2D() <= body + 0.01f);
        assertTrue("commands title", p.getCommandsTitle().getFont().getSize2D() <= body + 0.01f);
        assertTrue("card labels", row(p, "toolpanel_link_type_label").getCards().get(0).labelFont().getSize2D() < body);
        assertEquals("tool name 1.2 times the text", body * 1.2f, p.getNameLabel().getFont().getSize2D(), 0.01f);
    }

    @Test
    public void everyCardLabelFitsInsideItsCardAtTheDockedWidth() {
        for (String id : new String[]{"LinkButton", "NodeButton", "MultiSelectButton", "RotateButton"}) {
            ToolSettings.setShape(ToolSettings.Shape.CURVE);
            ToolPanel p = panelFor(id);
            p.setSize(DockablePanel.DOCK_WIDTH - 2, 2000);
            layoutAll(p);
            for (OptionRow r : all(p, OptionRow.class)) {
                for (OptionCard c : r.getCards()) {
                    FontMetrics fm = c.getFontMetrics(c.labelFont());
                    for (String line : c.getText().split("\n"))
                        assertTrue(id + ": \"" + line + "\" " + fm.stringWidth(line) + " in " + c.getWidth(), fm.stringWidth(line) <= c.getWidth() - 6);
                }
            }
        }
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layoutAll((Container) ch);
    }

    // --- 4. pending section: Apply is the primary button ---

    @Test
    public void applyIsFilledWithTheAccentLikeADefaultButton() throws Exception {
        LookAndFeel saved = UIManager.getLookAndFeel();
        try {
            FlatLightLaf.setup();
            JComponent page = SharedToolbar.byId("LinkButton").createToolOptions();
            JButton apply = (JButton) page.getClientProperty("applyButton");
            JButton cancel = (JButton) page.getClientProperty("cancelButton");
            assertEquals("Apply (Enter)", apply.getText());
            assertEquals("Cancel (Esc)", cancel.getText());
            Color accent = UIManager.getColor("Component.accentColor");
            assertTrue(near(centre(apply), accent));
            assertFalse(near(centre(cancel), accent));
            assertTrue(apply.getFont().isBold());
        } finally {
            UIManager.setLookAndFeel(saved);
        }
    }

    private static Color centre(JButton b) {
        b.setSize(b.getPreferredSize());
        BufferedImage img = new BufferedImage(b.getWidth(), b.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        b.paint(g);
        g.dispose();
        return new Color(img.getRGB(3, b.getHeight() / 2));
    }

    private static boolean near(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue()) < 40;
    }

    // --- 5. a pick repaints the map at once ---

    @Test
    public void everyCardRepaintsTheMapAtOnce() {
        Component map = AutoDriveEditor.editorSplitPane.getTopComponent();
        map.setSize(200, 200);
        List<Component> dirty = new ArrayList<>();
        RepaintManager previous = RepaintManager.currentManager(map);
        RepaintManager.setCurrentManager(new RepaintManager() {
            @Override public void addDirtyRegion(JComponent c, int x, int y, int w, int h) { dirty.add(c); }
        });
        try {
            for (String id : new String[]{"LinkButton", "NodeButton", "MultiSelectButton", "RotateButton"}) {
                ToolSettings.setShape(ToolSettings.Shape.CURVE);
                ToolPanel p = panelFor(id);
                for (OptionRow r : all(p, OptionRow.class)) {
                    if (!r.applies()) continue;
                    for (OptionCard c : r.getCards()) {
                        dirty.clear();
                        c.doClick();
                        assertTrue(id + " " + r.getLabelKey() + " " + c.getText(), dirty.contains(map));
                    }
                }
            }
        } finally {
            RepaintManager.setCurrentManager(previous);
        }
    }

    // --- 6. keyboard and tooltips ---

    @Test
    public void cardsAreFocusableTogglesInOneGroupWithTheHelpDescriptionAsTooltip() {
        ToolPanel p = panelFor("LinkButton");
        for (OptionRow r : all(p, OptionRow.class)) {
            List<OptionCard> cards = r.getCards();
            ButtonGroup group = ((DefaultButtonModel) cards.get(0).getModel()).getGroup();
            for (OptionCard c : cards) {
                assertTrue(c.isFocusable());
                assertTrue(c instanceof JToggleButton);
                if (cards.size() > 1) assertSame(r.getLabelKey(), group, ((DefaultButtonModel) c.getModel()).getGroup());
                assertNotNull(c.getText(), c.getClientProperty(ToolToolTip.FACTORY));
            }
        }
        OptionCard oneWay = row(p, "toolpanel_link_type_label").getCards().get(0);
        assertTrue(oneWay.getToolTipText().contains(LocaleManager.getLocaleString("help_option_link_one_way_what").substring(0, 20)));
    }
}
