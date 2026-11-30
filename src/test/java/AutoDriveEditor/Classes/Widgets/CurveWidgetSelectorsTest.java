package AutoDriveEditor.Classes.Widgets;

import org.junit.Test;

import static org.junit.Assert.*;

public class CurveWidgetSelectorsTest {

    @Test
    public void gameControlsHideTheCurveWidgetBecauseControlPointsAreDraggedDirectly() {
        assertFalse(CurveWidget.showsSelectorsIn(true));
    }

    @Test
    public void withoutGameControlsTheCurveWidgetIsShown() {
        assertTrue(CurveWidget.showsSelectorsIn(false));
    }
}
