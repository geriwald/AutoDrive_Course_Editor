package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertSame;

/** A toolbar button's icon never changes with its tool's settings (spec 3.1). */
public class FixedToolIconsTest {

    private ToolSettings.NodeType savedNodeType;
    private LinkType savedLinkType;
    private ToolSettings.Shape savedShape;
    private boolean savedRectangle;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedNodeType = ToolSettings.getNodeType();
        savedLinkType = ToolSettings.getLinkType();
        savedShape = ToolSettings.getShape();
        savedRectangle = EditorXML.bUseRectangularSelection;
    }

    @After
    public void tearDown() throws Exception {
        ToolSettings.setNodeType(savedNodeType);
        ToolSettings.setLinkType(savedLinkType);
        ToolSettings.setShape(savedShape);
        MultiSelectManager.setUseRectangularSelection(savedRectangle);
        EditorXML.bUseRectangularSelection = savedRectangle;
        flushEdt();
    }

    @Test
    public void changingAnyToolSettingLeavesEveryToolbarIconAsItWas() throws Exception {
        ToolSettings.setNodeType(ToolSettings.NodeType.MAIN);
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        List<OptionCard> shapes = radios(SharedToolbar.byId("MultiSelectButton").createToolOptions());
        shapes.get(0).doClick();
        flushEdt();
        Map<String, Icon> before = icons();

        ToolSettings.setNodeType(ToolSettings.NodeType.SECONDARY);
        ToolSettings.setLinkType(LinkType.TWO_WAY);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        shapes.get(1).doClick();
        flushEdt();
        assertUnchanged(before);

        ToolSettings.setLinkType(LinkType.REVERSE);
        flushEdt();
        assertUnchanged(before);
    }

    private static void assertUnchanged(Map<String, Icon> before) {
        Map<String, Icon> after = icons();
        for (Map.Entry<String, Icon> e : before.entrySet()) assertSame(e.getKey(), e.getValue(), after.get(e.getKey()));
    }

    // the icon each toolbar button paints, unwrapped from its animation
    private static Map<String, Icon> icons() {
        Map<String, Icon> map = new LinkedHashMap<>();
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            Icon icon = b.getButton().getIcon();
            if (icon instanceof ScaleAnimIcon) icon = ((ScaleAnimIcon) icon).getIcon();
            map.put(b.getButtonID(), icon);
        }
        return map;
    }

    private static List<OptionCard> radios(Container c) {
        List<OptionCard> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (ch instanceof OptionCard) into.add((OptionCard) ch);
            if (ch instanceof Container) into.addAll(radios((Container) ch));
        }
        return into;
    }

    private static void flushEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {});
    }
}
