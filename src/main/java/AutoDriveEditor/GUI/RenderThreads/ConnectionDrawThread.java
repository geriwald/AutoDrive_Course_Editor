package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.ArrowHead;
import AutoDriveEditor.GUI.Checks.ChecksRunner;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.function.Function;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.bDebugShowRenderProfileInfo;
import static AutoDriveEditor.RoadNetwork.MapNode.isSubprio;
import static AutoDriveEditor.RoadNetwork.MapNode.toggleSubprio;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class ConnectionDrawThread implements Runnable{

    // The connection drawing thread finishes last in almost all cases, so we keep this as small as possible
    // we only draw the connections in the visible area (plus some extra padding) so we don't see the
    // connections clipping.

    private static ArrayList<MapNode> visibleNodes;

    private static volatile boolean isStopped = false;
    private final ArrayList<ConnectionDrawList> drawList = new ArrayList<>();

    public static final ProfileUtil connectionComputeTimer = new ProfileUtil();
    public static final ProfileUtil connectionDrawTimer = new ProfileUtil();

    public static int connectionDrawTotal;
    public static int skippedConnections;

    public static class ConnectionDrawList {
        final Point2D startPos;
        final Point2D endPos;
        // the arrow colour; the line too, unless lineColour says otherwise
        final Color colour;
        // a Reverse + one-way pair draws one line in its own colour under its two arrows
        final Color lineColour;
        final boolean isDual;
        final boolean isHidden;
        final boolean endSelected;
        // a hovered or selected node marks its links with a thin white edge
        final boolean marked;

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, boolean dual, boolean hidden, boolean endSelected) {
            this(start, end, colour, dual, hidden, endSelected, false);
        }

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, boolean dual, boolean hidden, boolean endSelected, boolean marked) {
            this(start, end, colour, colour, dual, hidden, endSelected, marked);
        }

        public ConnectionDrawList(Point2D start, Point2D end, Color colour, Color lineColour, boolean dual, boolean hidden, boolean endSelected, boolean marked) {
            this.marked = marked;
            this.endSelected = endSelected;
            this.startPos = start;
            this.endPos = end;
            this.colour = colour;
            this.lineColour = lineColour;
            this.isDual = dual;
            this.isHidden = hidden;
        }
    }

    // A link is secondary when it leads into a secondary node, like AutoDrive's route cost
    // (PathCalculation.lua applies its x20 factor when entering a subprio node). Only the
    // subprio bit counts, see MapNode.isSubprio(). A two-way link leads into both of its
    // nodes, so it is secondary when either node is.
    public static Color regularColour(int targetFlag) {
        return isSubprio(targetFlag) ? colourConnectSubprio : colourConnectRegular;
    }

    public static Color dualColour(int startFlag, int endFlag) {
        return isSubprio(startFlag) || isSubprio(endFlag) ? colourConnectDualSubprio : colourConnectDual;
    }

    public static Color reverseColour(int targetFlag) {
        return isSubprio(targetFlag) ? colourConnectReverseSubprio : colourConnectReverse;
    }

    /**
     * A link is marked when it touches the hovered node, is the hovered link, or joins two selected nodes.
     */
    public static boolean isMarked(MapNode start, MapNode target, MapNode hovered, HoverHighlight.HoveredLink hoveredLink, boolean startSelected, boolean targetSelected) {
        return (hovered != null && (start == hovered || target == hovered)) || (hoveredLink != null && hoveredLink.joins(start, target))
                || (startSelected && targetSelected);
    }

    /** The marked version of an entry, or the entry itself when it is not marked. */
    static ConnectionDrawList marked(ConnectionDrawList entry, boolean marked) {
        if (entry == null || !marked) return entry;
        return new ConnectionDrawList(entry.startPos, entry.endPos, entry.colour, entry.lineColour, entry.isDual, entry.isHidden, entry.endSelected, true);
    }

    /**
     * What the map draws for the link start -> target, or null when it draws nothing for it.
     * A one-way that has a reverse link coming back (a Reverse + one-way pair) and two reverse
     * links in opposite directions are drawn as two one-way links, so their centred arrows
     * pair up. The Reverse + one-way pair shares one line in its own colour; each arrow keeps
     * the colour of its direction, judged by the node it leads into.
     */
    static ConnectionDrawList linkEntry(MapNode start, MapNode target, Point2D startPos, Point2D targetPos, int startFlag, int targetFlag, boolean hidden, boolean endSelected) {
        return linkEntry(start, target, startPos, targetPos, startFlag, targetFlag, hidden, endSelected, MapColours.links(), ChecksRunner::speedOf);
    }

    /**
     * The same, in a Links mode of the Map colours menu. Priority: blue or orange by the rule of
     * the direction colours (the node a link leads into; either node for a two-way link and for
     * the shared line of a Reverse + one-way pair). Speed: the colour of the slower end, line and
     * arrows alike; the direction colours until both ends are measured.
     */
    static ConnectionDrawList linkEntry(MapNode start, MapNode target, Point2D startPos, Point2D targetPos, int startFlag, int targetFlag,
                                        boolean hidden, boolean endSelected, MapColours.Links mode, Function<MapNode, NodeSpeed> speeds) {
        ConnectionDrawList entry = directionEntry(start, target, startPos, targetPos, startFlag, targetFlag, hidden, endSelected);
        if (entry == null || mode == MapColours.Links.DIRECTION) return entry;
        Color colour, line;
        if (mode == MapColours.Links.PRIORITY) {
            boolean either = isSubprio(startFlag) || isSubprio(targetFlag);
            colour = MapColours.priorityColour(entry.isDual ? either : isSubprio(targetFlag));
            boolean pair = RoadMap.isCrossedRegular(start, target) || RoadMap.isCrossedReverse(start, target);
            line = pair ? MapColours.priorityColour(either) : colour;
        } else {
            colour = MapColours.speedColour(speeds.apply(start), speeds.apply(target));
            if (colour == null) return entry;
            line = colour;
        }
        return new ConnectionDrawList(entry.startPos, entry.endPos, colour, line, entry.isDual, entry.isHidden, entry.endSelected, entry.marked);
    }

    private static ConnectionDrawList directionEntry(MapNode start, MapNode target, Point2D startPos, Point2D targetPos, int startFlag, int targetFlag, boolean hidden, boolean endSelected) {
        if (RoadMap.isCrossedRegular(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, regularColour(targetFlag), colourConnectReverseOneWay, false, hidden, endSelected, false);
        } else if (RoadMap.isCrossedReverse(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, reverseColour(targetFlag), colourConnectReverseOneWay, false, hidden, endSelected, false);
        } else if (RoadMap.isRegular(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, regularColour(targetFlag), false, hidden, endSelected);
        } else if (RoadMap.isDual(start, target)) {
            // a two-way link leads into both nodes: secondary when either is
            return new ConnectionDrawList(startPos, targetPos, dualColour(startFlag, targetFlag), true, hidden, endSelected);
        } else if (RoadMap.isReverse(start, target) || isReverseBothWays(start, target)) {
            return new ConnectionDrawList(startPos, targetPos, reverseColour(targetFlag), false, hidden, endSelected);
        }
        return null;
    }

    private static boolean isReverseBothWays(MapNode start, MapNode target) {
        return start.outgoing.contains(target) && target.outgoing.contains(start)
                && !target.incoming.contains(start) && !start.incoming.contains(target);
    }

    public static void setVisibleNodes(ArrayList<MapNode> nodeList) {
        visibleNodes = nodeList;
    }


    public static void stop() {
        LOG.info("Stopping ConnectionDraw Thread");
        isStopped = true;
    }

    @Override
    public synchronized void run() {

        LOG.info("Starting ConnectionDraw Thread");

        while ( !isStopped ) {

            try {
                drawList.clear();
                this.wait();
            } catch (InterruptedException e) {
                if (isStopped) {
                    LOG.info("ConnectionDraw Thread exiting");
                    return;
                }

                if (bDebugShowRenderProfileInfo) {
                    connectionDrawTimer.resetTimer();
                    connectionComputeTimer.resetTimer();
                    connectionComputeTimer.startTimer();
                }

                if (renderGraphics != null && pdaImage != null) {
                    MapNode hovered = AutoDriveEditor.AutoDriveEditor.editorSplitPane != null ? AutoDriveEditor.AutoDriveEditor.getMapPanel().hoveredNode : null;
                    HoverHighlight.HoveredLink hoveredLink = AutoDriveEditor.AutoDriveEditor.editorSplitPane != null ? AutoDriveEditor.AutoDriveEditor.getMapPanel().hoveredLink : null;
                    for (MapNode mapNode : visibleNodes) {
                        if (!mapNode.outgoing.isEmpty()) {
                            Point2D nodePos = worldPosToScreenPos(mapNode.x, mapNode.z);
                            for (MapNode outgoing : mapNode.outgoing) {
                                Point2D outPos = worldPosToScreenPos(outgoing.x, outgoing.z);
                                int mapNodeFlag = (mapNode.getPreviewNodeFlagChange())? toggleSubprio(mapNode.flag) : mapNode.flag;
                                int outFlag = (outgoing.getPreviewNodeFlagChange())? toggleSubprio(outgoing.flag) : outgoing.flag;
                                boolean hidden = mapNode.getPreviewConnectionHiddenList().contains(outgoing) != mapNode.isConnectionHidden(outgoing);
                                boolean endSelected = SelectionHighlight.isShownSelected(outgoing.isSelected(), outgoing.getPreviewNodeSelectionChange());
                                if (!mapNode.getIgnoreDrawingConnectionsList().contains(outgoing)
                                        && !AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview.hidesLink(mapNode, outgoing)) {
                                    boolean startSelected = SelectionHighlight.isShownSelected(mapNode.isSelected(), mapNode.getPreviewNodeSelectionChange());
                                    ConnectionDrawList entry = marked(linkEntry(mapNode, outgoing, nodePos, outPos, mapNodeFlag, outFlag, hidden, endSelected),
                                            isMarked(mapNode, outgoing, hovered, hoveredLink, startSelected, endSelected));
                                    if (entry != null) drawList.add(entry);
                                }
                            }
                        }
//                        if (!mapNode.connections.isEmpty()) {
//                            Point2D nodePos = mapNode.getScreenPosition2D();
//                            for (Connection connection : mapNode.connections) {
//                                Point2D outPos = connection.getEndNodeScreenPos();
//                                drawList.add(new ConnectionDrawList(nodePos, outPos, connection.getColor(), false, false));
//                            }
//                        }

                    }



                    if (bDebugShowRenderProfileInfo) connectionComputeTimer.stopTimer();
                    drawLock.lock();
                    try {
                        if (bDebugShowRenderProfileInfo) connectionDrawTimer.startTimer();
                        skippedConnections = drawArrowList(renderGraphics, drawList);
                        if (bDebugShowRenderProfileInfo) connectionDrawTimer.stopTimer();
                    } finally {
                        drawLock.unlock();
                    }
                }
                connectionDrawTotal = drawList.size();
                threadCountLatch.countDown();
                drawOrderLatch.countDown();
            }
        }
    }

    /**
     * Marks the one-way links whose two nodes are also joined the other way by another
     * one-way link (for example a regular link and a reverse one): their centred arrows
     * are drawn base to base.
     */
    static boolean[] pairedLinks(java.util.List<ConnectionDrawList> links) {
        java.util.Set<String> directed = new java.util.HashSet<>();
        for (ConnectionDrawList link : links) {
            if (!link.isDual) directed.add(key(link.startPos, link.endPos));
        }
        boolean[] paired = new boolean[links.size()];
        for (int i = 0; i < links.size(); i++) {
            ConnectionDrawList link = links.get(i);
            paired[i] = !link.isDual && directed.contains(key(link.endPos, link.startPos));
        }
        return paired;
    }

    private static String key(Point2D from, Point2D to) {
        return Math.round(from.getX()) + "," + Math.round(from.getY()) + ">" + Math.round(to.getX()) + "," + Math.round(to.getY());
    }

    /**
     * Draws the links, then their arrowheads on top, so no line crosses an arrow (the two
     * arrows of a Reverse + one-way pair stay whole). An arrow ending at a selected node stops
     * outside its selection ring. In the centred style, dual links have no arrowhead and
     * one-way links have one in their middle.
     *
     * @return the number of links too short to draw
     */
    public static int drawLinks(Graphics2D g, java.util.List<ConnectionDrawList> links, double nodeSize, double arrowLength, boolean filled, float hiddenAlpha, boolean centred) {
        Graphics2D gTrans = (Graphics2D) g.create();
        double half = nodeSize / 2;
        int skipped = 0;
        for (ConnectionDrawList link : links) {
            int sx = (int) link.startPos.getX(), sy = (int) link.startPos.getY(), ex = (int) link.endPos.getX(), ey = (int) link.endPos.getY();
            double distance = Math.hypot(ex - sx, ey - sy);
            if (distance < 1) {
                skipped++;
                continue;
            }
            double ox = half * (sx - ex) / distance, oy = half * (sy - ey) / distance;
            gTrans.setComposite(AlphaComposite.SrcOver.derive(link.isHidden ? hiddenAlpha : 1f));
            if (link.marked) {
                // a thin white edge on each side, the link in its own colour inside, the arrow on top
                float width = markedWidth(nodeSize);
                Stroke plain = gTrans.getStroke();
                gTrans.setStroke(new BasicStroke(width + 3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                gTrans.setColor(MARK_EDGE);
                gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
                gTrans.setStroke(new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                gTrans.setColor(link.lineColour);
                gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
                gTrans.setStroke(plain);
            } else {
                gTrans.setColor(link.lineColour);
                gTrans.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
            }
        }
        if (ArrowHead.arrowVisible(nodeSize)) drawArrows(gTrans, links, nodeSize, arrowLength, filled, hiddenAlpha, centred);
        gTrans.dispose();
        return skipped;
    }

    private static void drawArrows(Graphics2D gTrans, java.util.List<ConnectionDrawList> links, double nodeSize, double arrowLength, boolean filled, float hiddenAlpha, boolean centred) {
        Polygon p = new Polygon();
        boolean[] paired = centred ? pairedLinks(links) : null;
        for (int i = 0; i < links.size(); i++) {
            ConnectionDrawList link = links.get(i);
            int sx = (int) link.startPos.getX(), sy = (int) link.startPos.getY(), ex = (int) link.endPos.getX(), ey = (int) link.endPos.getY();
            if (Math.hypot(ex - sx, ey - sy) < 1) continue;
            double[] arrow;
            if (centred) {
                if (link.isDual) continue;
                arrow = ArrowHead.centred(sx, sy, ex, ey, SelectionHighlight.arrowTipRadius(nodeSize, link.endSelected), arrowLength, paired[i]);
            } else {
                arrow = ArrowHead.compute(sx, sy, ex, ey, SelectionHighlight.arrowTipRadius(nodeSize, link.endSelected), arrowLength, link.isDual);
            }
            gTrans.setComposite(AlphaComposite.SrcOver.derive(link.isHidden ? hiddenAlpha : 1f));
            gTrans.setColor(link.colour);
            drawArrow(gTrans, p, arrow, filled);
        }
    }

    private static final Color MARK_EDGE = new Color(255, 255, 255, 235);

    // the line width of a marked link, growing with the (capped) node size
    static float markedWidth(double nodeSize) {
        return Math.max(1.5f, (float) nodeSize * 0.18f);
    }

    private int drawArrowList(Graphics g, ArrayList<ConnectionDrawThread.ConnectionDrawList> nodeList) {
        if (nodeList.isEmpty()) return 0;
        return drawLinks((Graphics2D) g, nodeList, nodeSizeScaled, NodeScreenSize.arrowBase(nodeSize, zoomLevel) * 0.7,
                bFilledArrows, hiddenNodesTransparencyLevel, bCentredArrows);
    }

    /**
     * Draws one connection line and its arrowhead at the end node, exactly as the map does.
     * The Controls &amp; Legend panel calls it too, so its arrows match the map.
     *
     * @param g graphics with the colour and composite already set
     * @param p scratch polygon, reset after use
     * @param scaledNodeSize node diameter on screen, in pixels
     * @param arrowBase base arrow length before scaling (the map passes the capped NodeScreenSize.arrowBase)
     * @return false when the two nodes are too close to draw anything
     */
    public static boolean drawConnection(Graphics2D g, Polygon p, int sx, int sy, int ex, int ey, boolean isDual,
                                         double scaledNodeSize, double arrowBase, boolean filledArrows) {
        return drawConnection(g, p, sx, sy, ex, ey, isDual, scaledNodeSize, arrowBase, filledArrows, false);
    }

    /** As above; {@code paired} puts a centred arrow beside the middle, base to base with a link coming back. */
    public static boolean drawConnection(Graphics2D g, Polygon p, int sx, int sy, int ex, int ey, boolean isDual,
                                         double scaledNodeSize, double arrowBase, boolean filledArrows, boolean paired) {
        double maxDistance = Math.hypot(ex - sx, ey - sy);
        if (maxDistance < 1) return false;

        double angleRad = Math.atan2(sy - ey, sx - ex);

        double offsetX = scaledNodeSize * 0.5 * Math.cos(angleRad);
        double offsetY = scaledNodeSize * 0.5 * Math.sin(angleRad);

        if (scaledNodeSize >= 2.0) {
            // tip just outside the drawn node edge, wings measured from the tip;
            // the centred style puts it in the middle and leaves dual links without one
            double[] arrow = bCentredArrows
                    ? (isDual ? null : ArrowHead.centred(sx, sy, ex, ey, scaledNodeSize * 0.5, arrowBase * 0.7, paired))
                    : ArrowHead.compute(sx, sy, ex, ey, scaledNodeSize * 0.5, arrowBase * 0.7, isDual);
            drawArrow(g, p, arrow, filledArrows);
        }
        g.drawLine((int) (sx - offsetX), (int) (sy - offsetY), (int) (ex + offsetX), (int) (ey + offsetY));
        return true;
    }

    /**
     * Draws a Reverse + one-way pair as the map does: one line in its own colour, then the
     * one-way arrow towards the end node and the reverse arrow back towards the start node,
     * base to base in the centred style. The Controls &amp; Legend panel and the link preview use it.
     *
     * @param arrows false to draw the line alone, as the map does when nodes are too small for arrows
     * @return false when the two nodes are too close to draw anything
     */
    public static boolean drawReverseOneWayPair(Graphics2D g, Polygon p, int sx, int sy, int ex, int ey, double scaledNodeSize,
                                               double arrowBase, boolean filledArrows, boolean arrows,
                                               Color line, Color forward, Color back) {
        double distance = Math.hypot(ex - sx, ey - sy);
        if (distance < 1) return false;
        double ox = scaledNodeSize * 0.5 * (sx - ex) / distance, oy = scaledNodeSize * 0.5 * (sy - ey) / distance;
        g.setColor(line);
        g.drawLine((int) (sx - ox), (int) (sy - oy), (int) (ex + ox), (int) (ey + oy));
        if (!arrows) return true;
        double radius = scaledNodeSize * 0.5, length = arrowBase * 0.7;
        g.setColor(forward);
        drawArrow(g, p, bCentredArrows ? ArrowHead.centred(sx, sy, ex, ey, radius, length, true)
                : ArrowHead.compute(sx, sy, ex, ey, radius, length, false), filledArrows);
        g.setColor(back);
        drawArrow(g, p, bCentredArrows ? ArrowHead.centred(ex, ey, sx, sy, radius, length, true)
                : ArrowHead.compute(ex, ey, sx, sy, radius, length, false), filledArrows);
        return true;
    }

    private static void drawArrow(Graphics2D g, Polygon p, double[] arrow, boolean filled) {
        if (arrow == null) return;
        if (filled) {
            p.addPoint((int) arrow[0], (int) arrow[1]);
            p.addPoint((int) arrow[2], (int) arrow[3]);
            p.addPoint((int) arrow[4], (int) arrow[5]);
            g.fillPolygon(p);
            p.reset();
        } else {
            g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[2], (int) arrow[3]);
            g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[4], (int) arrow[5]);
        }
    }
}
