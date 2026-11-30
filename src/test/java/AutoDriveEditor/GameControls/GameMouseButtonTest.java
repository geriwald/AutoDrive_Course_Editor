package AutoDriveEditor.GameControls;

import org.junit.Test;

import java.awt.event.MouseEvent;

import static org.junit.Assert.*;

public class GameMouseButtonTest {

    @Test
    public void theButtonNumberDecidesNotTheModifierMasks() {
        // old AWT masks share a bit between Alt and the middle button: never read the button from them
        assertEquals(GameMouseButton.RIGHT, GameMouseButton.fromAwt(MouseEvent.BUTTON3));
        assertEquals(GameMouseButton.MIDDLE, GameMouseButton.fromAwt(MouseEvent.BUTTON2));
        assertEquals(GameMouseButton.LEFT, GameMouseButton.fromAwt(MouseEvent.BUTTON1));
        assertNull(GameMouseButton.fromAwt(MouseEvent.NOBUTTON));
    }
}
