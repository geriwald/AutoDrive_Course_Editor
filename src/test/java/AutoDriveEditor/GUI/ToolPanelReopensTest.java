package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Selecting a tool, by any path, shows the Tool panel again when it was closed. */
public class ToolPanelReopensTest {

    private boolean savedShown;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedShown = ViewState.isShown(ViewItem.TOOL_PANEL);
    }

    @After
    public void tearDown() {
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.TOOL_PANEL, savedShown);
        AutoDriveEditor.buttonManager.deSelectAll();
    }

    @Test
    public void selectingAToolShowsTheClosedToolPanelAndTheViewMenuFollows() {
        ViewState.setConfigLoaded(true);
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        AtomicInteger notified = new AtomicInteger();
        ViewState.addListener(notified::incrementAndGet);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("CutLinkButton").buttonNode);
        assertTrue(ViewState.isShown(ViewItem.TOOL_PANEL));
        assertTrue("the View menu checkbox listens to ViewState", notified.get() > 0);
    }

    @Test
    public void theDefaultSelectToolAlsoShowsIt() {
        ViewState.setConfigLoaded(true);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("CutLinkButton").buttonNode);
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        AutoDriveEditor.buttonManager.selectDefaultTool();
        assertTrue(ViewState.isShown(ViewItem.TOOL_PANEL));
    }

    @Test
    public void onTheStartPageNothingIsReopened() {
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("CutLinkButton").buttonNode);
        assertFalse("the start-up default tool does not override a closed panel", ViewState.isShown(ViewItem.TOOL_PANEL));
    }
}
