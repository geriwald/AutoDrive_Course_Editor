package AutoDriveEditor.GameControls;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EnumSet;
import java.util.Set;

/**
 * Tells left and right modifier keys apart. Mouse events only say that "a"
 * Shift, Ctrl or Alt key is down; the game needs to know which one.
 * <p>
 * Key events give the side, but a release can be missed while another window
 * has the focus. {@link #modifiersFor} therefore trusts the mouse event for
 * whether a key is down, and only uses the tracked keys to know which side.
 */
public class ModifierKeyTracker implements KeyEventDispatcher {

    private boolean leftShift, rightShift, leftCtrl, rightCtrl, leftAlt, rightAlt;

    public void install() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getID() == KeyEvent.KEY_PRESSED) {
            update(e.getKeyCode(), e.getKeyLocation(), true);
        } else if (e.getID() == KeyEvent.KEY_RELEASED) {
            update(e.getKeyCode(), e.getKeyLocation(), false);
        }
        return false;
    }

    void update(int keyCode, int location, boolean down) {
        boolean right = location == KeyEvent.KEY_LOCATION_RIGHT;
        switch (keyCode) {
            case KeyEvent.VK_SHIFT:
                if (right) rightShift = down; else leftShift = down;
                break;
            case KeyEvent.VK_CONTROL:
                if (right) rightCtrl = down; else leftCtrl = down;
                break;
            case KeyEvent.VK_ALT:
                if (right) rightAlt = down; else leftAlt = down;
                break;
            default:
                break;
        }
    }

    /**
     * The game modifiers held during a mouse event.
     *
     * @param modifiersEx the mouse event's {@link InputEvent#getModifiersEx()}
     */
    public Set<GameModifier> modifiersFor(int modifiersEx) {
        Set<GameModifier> mods = EnumSet.noneOf(GameModifier.class);
        if ((modifiersEx & InputEvent.SHIFT_DOWN_MASK) != 0) {
            // unknown side: assume the left key, the one the game uses most
            if (leftShift || !rightShift) mods.add(GameModifier.LEFT_SHIFT);
            if (rightShift) mods.add(GameModifier.RIGHT_SHIFT);
        } else {
            leftShift = rightShift = false;
        }
        if ((modifiersEx & InputEvent.CTRL_DOWN_MASK) != 0) {
            if (leftCtrl || !rightCtrl) mods.add(GameModifier.LEFT_CTRL);
        } else {
            leftCtrl = rightCtrl = false;
        }
        if ((modifiersEx & InputEvent.ALT_DOWN_MASK) != 0) {
            if (leftAlt || !rightAlt) mods.add(GameModifier.LEFT_ALT);
        } else {
            leftAlt = rightAlt = false;
        }
        return mods;
    }
}
