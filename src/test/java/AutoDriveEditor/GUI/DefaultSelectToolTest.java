package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.assertSame;

/** The Select tool is the default tool: there is no "no tool" state (spec 6.1). */
public class DefaultSelectToolTest {

    @Before
    public void setUp() {
        SharedToolbar.reset();
        buttonManager.enableAllButtons();
        buttonManager.deSelectAll();
    }

    @After
    public void back() {
        SharedToolbar.reset();
        buttonManager.deSelectAll();
    }

    private static BaseButton select() { return SharedToolbar.byId("MultiSelectButton"); }

    @Test
    public void theSelectToolIsTheDefaultTool() {
        assertSame(select(), buttonManager.getCurrentButton());
    }

    @Test
    public void turningAToolOffFallsBackToSelect() {
        BaseButton line = SharedToolbar.byId("LinkButton");
        line.getButton().doClick();
        assertSame(line, buttonManager.getCurrentButton());
        line.getButton().doClick();
        assertSame(select(), buttonManager.getCurrentButton());
    }

    @Test
    public void clickingTheActiveSelectToolKeepsIt() {
        select().getButton().doClick();
        assertSame(select(), buttonManager.getCurrentButton());
    }
}
