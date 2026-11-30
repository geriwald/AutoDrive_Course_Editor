package AutoDriveEditor.GameControls;

/**
 * The modifier keys AutoDrive's in-game editor looks at. The game tells the
 * left and right keys apart and only uses these four; right Ctrl, right Alt
 * and AltGr have no meaning in the game editor.
 */
public enum GameModifier {
    LEFT_SHIFT,
    LEFT_CTRL,
    LEFT_ALT,
    RIGHT_SHIFT
}
