package AutoDriveEditor.Classes.Widgets;

import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
import AutoDriveEditor.Classes.Widgets.Selectors.MoveSelector;
import AutoDriveEditor.Classes.Widgets.Selectors.SelectorBase;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

import static org.junit.Assert.assertEquals;

/**
 * A move widget without an anchor draws no arrows, so a press where its arrows
 * used to be must not grab them. It used to start a widget drag and throw on the
 * null anchor (MoveWidget.mousePressed), e.g. after a right click cleared the anchor
 * of a curve widget that stays enabled.
 */
public class MoveWidgetAnchorTest {

    /** An enabled widget whose anchor was cleared. */
    private static WidgetInterface enabledWidgetWithoutAnchor() {
        return (WidgetInterface) Proxy.newProxyInstance(WidgetInterface.class.getClassLoader(),
                new Class<?>[]{WidgetInterface.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "isEnabled": return true;
                        case "getCurrentAnchor": return null;
                        case "getWidgetPosWorld": return new Point2D.Double();
                        default: return method.getReturnType() == boolean.class ? false : null;
                    }
                });
    }

    @Test
    public void staleArrowsOfAWidgetWithoutAnchorAreNotHit() throws Exception {
        MoveSelector selector = new MoveSelector();
        selector.setOwnerWidget(enabledWidgetWithoutAnchor());

        // the free-move square still holds the screen position of the last anchor
        Field rectField = MoveSelector.class.getDeclaredField("freeMoveRect");
        rectField.setAccessible(true);
        ((Rectangle) rectField.get(selector)).setBounds(0, 0, 100, 100);

        assertEquals(SelectorBase.SELECTED_AXIS.NONE, selector.checkSelectedAxis(new Point(10, 10)));
    }
}
