package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** No tool has modes on its button any more: their choices are on its Tool panel page (spec 2.2, 5.2, AC1). */
public class ToolPanelPagesTest {

    private boolean rect, snap, continuous;
    private int step;

    @Before
    public void save() {
        SharedToolbar.get();
        rect = MultiSelectManager.useRectangularSelection;
        snap = EditorXML.bRotationSnapEnabled;
        step = EditorXML.rotationStep;
        continuous = EditorXML.bContinuousConnections;
    }

    @After
    public void restore() {
        MultiSelectManager.setUseRectangularSelection(rect);
        EditorXML.bUseRectangularSelection = rect;
        EditorXML.bRotationSnapEnabled = snap;
        EditorXML.rotationStep = step;
        EditorXML.bContinuousConnections = continuous;
        MultiSelectManager.clearMultiSelection();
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

    @Test
    public void noToolbarButtonCarriesAModeMarkAndARightClickOnSelectDoesNothing() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            Icon icon = b.getButton().getIcon();
            assertFalse(b.getButtonID(), icon != null && icon.getClass().getSimpleName().equals("ModeMarkIcon"));
        }
        MultiSelectManager.setUseRectangularSelection(true);
        AbstractButton select = SharedToolbar.byId("MultiSelectButton").getButton();
        select.dispatchEvent(new MouseEvent(select, MouseEvent.MOUSE_CLICKED, 0, 0, 2, 2, 1, false, MouseEvent.BUTTON3));
        assertTrue(MultiSelectManager.useRectangularSelection);
    }

    @Test
    public void theSelectPageChoosesTheSelectionShapeAndCountsTheSelection() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        List<JRadioButton> radios = all(page, JRadioButton.class);
        assertEquals(2, radios.size());
        radios.get(1).doClick();
        assertTrue(MultiSelectManager.useFreeformSelection);
        assertFalse(EditorXML.bUseRectangularSelection);
        radios.get(0).doClick();
        assertTrue(MultiSelectManager.useRectangularSelection);
        assertTrue(EditorXML.bUseRectangularSelection);
        JLabel count = (JLabel) page.getClientProperty("selectionCount");
        MultiSelectManager.addToMultiSelectList(new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false));
        assertTrue(count.getText(), count.getText().startsWith("1 "));
    }

    @Test
    public void theRotatePageSetsTheSnapAndItsStep() {
        JComponent page = SharedToolbar.byId("RotateButton").createToolOptions();
        JCheckBox snapBox = all(page, JCheckBox.class).get(0);
        JSpinner stepSpinner = all(page, JSpinner.class).get(0);
        EditorXML.bRotationSnapEnabled = true;
        snapBox.doClick();
        assertEquals(snapBox.isSelected(), EditorXML.bRotationSnapEnabled);
        stepSpinner.setValue(15);
        assertEquals(15, EditorXML.rotationStep);
    }

    @Test
    public void continuousLivesInTheToolPanelAndOnItsKeyNotInTheActionBar() {
        for (BaseButton b : ActionBar.barButtons()) assertNotEquals("ContinuousConnectButton", b.getButtonID());
        Action key = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.TOGGLE_CONTINUOUS_CONNECTION_SHORTCUT);
        assertNotNull(key);
        boolean before = EditorXML.bContinuousConnections;
        key.actionPerformed(null);
        assertEquals(!before, EditorXML.bContinuousConnections);
    }
}
