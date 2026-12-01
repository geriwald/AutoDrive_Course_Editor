package AutoDriveEditor.GUI.Checks;

/** AutoDrive's corner speed at one node: the sharpest turn it can drive through the node, and the speed for it. */
public final class NodeSpeed {

    /** the turn, in degrees; 0 for a node with no way through */
    public final double turnDegrees;
    /** km/h, {@link Double#POSITIVE_INFINITY} where AutoDrive does not slow down */
    public final double kmh;

    public NodeSpeed(double turnDegrees) {
        this.turnDegrees = turnDegrees;
        this.kmh = NetworkChecks.cornerSpeedKmh(turnDegrees);
    }

    public boolean isUnlimited() { return kmh == Double.POSITIVE_INFINITY; }
}
