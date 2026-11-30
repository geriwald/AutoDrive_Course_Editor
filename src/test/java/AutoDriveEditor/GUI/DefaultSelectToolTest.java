package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.GameControlsManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.assertSame;

/** In game-controls mode the Select tool is the default tool: there is no "no tool" state. */
public class DefaultSelectToolTest {

    @Before
    public void gameControlsOn() {
        SharedToolbar.reset();
        buttonManager.enableAllButtons();
        GameControlsManager.setGameControls(true);
    }

    @After
    public void back() {
        SharedToolbar.reset();
        buttonManager.deSelectAll();
    }

    private static BaseButton select() { return SharedToolbar.byId("MultiSelectButton"); }

    @Test
    public void turningGameControlsOnSelectsTheSelectTool() {
        assertSame(select(), buttonManager.getCurrentButton());
    }

    @Test
    public void turningAToolOffFallsBackToSelect() {
        BaseButton line = SharedToolbar.byId("NormalConnectionButton");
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
