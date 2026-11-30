package AutoDriveEditor.GameControls;

import java.awt.event.MouseEvent;

public enum GameMouseButton {
    LEFT,
    MIDDLE,
    RIGHT;

    /** @return the button of a press, release or click, from MouseEvent.getButton(); null for none or extra buttons */
    public static GameMouseButton fromAwt(int awtButton) {
        switch (awtButton) {
            case MouseEvent.BUTTON1: return LEFT;
            case MouseEvent.BUTTON2: return MIDDLE;
            case MouseEvent.BUTTON3: return RIGHT;
            default: return null;
        }
    }
}
