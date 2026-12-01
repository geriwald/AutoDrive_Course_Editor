package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.ToolPanel.MapRefresh;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.RotateOptionsPage;
import AutoDriveEditor.GUI.ToolPanel.SelectOptionsPage;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Every Tool panel setting change repaints the map at once, without waiting for the mouse. */
public class ToolSettingsRepaintTest {

    private static void assertRepaints(String what, Runnable change) {
        SharedToolbar.get();
        int before = MapRefresh.requests();
        change.run();
        assertTrue(what + " repaints the map", MapRefresh.requests() > before);
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) into.addAll(all((Container) ch, type));
        }
        return into;
    }

    @Test
    public void everyToolPanelSettingRepaintsTheMap() {
        SharedToolbar.get();
        LinkType type = ToolSettings.getLinkType();
        ToolSettings.NodeType node = ToolSettings.getNodeType();
        ToolSettings.Shape shape = ToolSettings.getShape();
        double spacing = ToolSettings.getSpacing();
        int points = EditorXML.curveControlPointDefault;
        boolean rect = MultiSelectManager.useRectangularSelection, snap = EditorXML.bRotationSnapEnabled;
        int step = EditorXML.rotationStep;
        try {
            assertRepaints("link type", () -> ToolSettings.setLinkType(type == LinkType.TWO_WAY ? LinkType.REVERSE : LinkType.TWO_WAY));
            assertRepaints("node type", () -> ToolSettings.setNodeType(node == ToolSettings.NodeType.MAIN ? ToolSettings.NodeType.SECONDARY : ToolSettings.NodeType.MAIN));
            assertRepaints("shape", () -> ToolSettings.setShape(shape == ToolSettings.Shape.CURVE ? ToolSettings.Shape.STRAIGHT : ToolSettings.Shape.CURVE));
            assertRepaints("spacing", () -> ToolSettings.setSpacing(spacing == 3 ? 4 : 3));
            assertRepaints("control points", () -> LinkButton.setControlPoints(points == 2 ? 3 : 2));
            assertRepaints("flip direction", LinkButton::reversePending);
            SelectOptionsPage select = new SelectOptionsPage(() -> {});
            for (OptionCard r : all(select, OptionCard.class).subList(0, 2)) if (!r.isSelected()) assertRepaints("selection shape", r::doClick);
            RotateOptionsPage rotate = new RotateOptionsPage();
            assertRepaints("rotate snap", () -> all(rotate, OptionCard.class).get(0).doClick());
            assertRepaints("rotate step", () -> {
                JSpinner s = all(rotate, JSpinner.class).get(0);
                s.setValue((Integer) s.getValue() == 10 ? 15 : 10);
            });
        } finally {
            ToolSettings.setLinkType(type);
            ToolSettings.setNodeType(node);
            ToolSettings.setShape(shape);
            ToolSettings.setSpacing(spacing);
            LinkButton.setControlPoints(points);
            MultiSelectManager.setUseRectangularSelection(rect);
            EditorXML.bUseRectangularSelection = rect;
            EditorXML.bRotationSnapEnabled = snap;
            EditorXML.rotationStep = step;
        }
    }
}
