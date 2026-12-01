package AutoDriveEditor.RoadNetwork;

/**
 * The link types the tools write between two nodes. REVERSE_PLUS_ONE_WAY is a one-way
 * link one way and a reverse link back: forward from A to B, then reversing from B to A.
 */
public enum LinkType { ONE_WAY, TWO_WAY, REVERSE, REVERSE_PLUS_ONE_WAY }
