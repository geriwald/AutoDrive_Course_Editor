package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/** Ctrl + drag on a handle is listed in the Link tool's controls while paths are pending. */
public class CtrlConstrainedHandleControlsTest {

    @Before
    public void setUp() {
        SharedToolbar.get();
    }

    @Test
    public void theControlsListCtrlDragOnAHandleWhilePathsArePending() {
        LinkButton tool = (LinkButton) SharedToolbar.byId("LinkButton");
        ToolControls controls = tool.controls();
        GestureRow row = controls.row("controls_link_ctrl_drag_handle");
        assertNotNull(row);
        assertEquals(GestureRow.Mouse.LEFT_DRAG, row.mouse);
        assertEquals(java.util.Collections.singletonList("Ctrl"), row.keys);
        assertTrue(controls.availableIn(LinkButton.STATE_PENDING).contains(row));
        assertTrue(controls.availableIn(LinkButton.STATE_DRAWING_PENDING).contains(row));
        assertFalse(controls.availableIn(LinkButton.STATE_IDLE).contains(row));
        assertFalse(controls.availableIn(LinkButton.STATE_DRAWING).contains(row));
        assertNotNull(AutoDriveEditor.Locale.LocaleManager.getLocaleStringOrEnglish("controls_link_ctrl_drag_handle"));
    }
}
