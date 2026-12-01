package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer;
import AutoDriveEditor.GUI.Labels.MarkerHit;
import AutoDriveEditor.GUI.Labels.NodeDragLabelHider;
import static AutoDriveEditor.GUI.Labels.MapLabelLayout.markerPinCentre;
import static AutoDriveEditor.GUI.Labels.MapLabelLayout.pinHitBounds;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.Segment;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowAllNodeIDMenu.bDebugShowAllNodeID;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowNodeHeightMenu.bDebugShowHeight;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.bDebugShowRenderProfileInfo;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NodeWarning.NODE_WARNING_OVERLAP;
import static AutoDriveEditor.XMLConfig.EditorXML.bShowCheckBadges;
import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.ChecksRunner;
import AutoDriveEditor.GUI.Checks.NodeFindings;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Speed.SpeedView;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public class NodeDrawThread implements Runnable {

    // The NodeDraw thread is 2 or 3 times quicker to execute than the connectionDraw() thread,
    // so we try and spread the draw load around by doing the curve/line/rectangle drawing here

    public static final ProfileUtil nodeComputeTimer = new ProfileUtil();
    public static final ProfileUtil nodeDrawTimer = new ProfileUtil();
    public static final ProfileUtil imageDrawTimer = new ProfileUtil();
    public static final ProfileUtil textDrawTimer = new ProfileUtil();

    public static int nodeComputeTotal;

    private static volatile boolean isStopped = false;

    private static ArrayList<MapNode> visibleNodes;

    // pins and name labels of the markers drawn in the last frame, read by the mouse click on the EDT
    private static volatile List<MarkerHit<MapNode>> markerHits = new ArrayList<>();

    public static List<MarkerHit<MapNode>> getMarkerHits() { return markerHits; }

    public static void setVisibleNodes(ArrayList<MapNode> nodes) {
        visibleNodes = nodes;
    }


    public static void stop() {
        LOG.info("Stopping NodeDraw thread");
        isStopped = true;
    }

    @Override
    public synchronized void run() {

        LOG.info("Starting NodeDraw thread");
        ArrayList<NodeDisplayList> nodeDrawArray = new ArrayList<>();
        ArrayList<ImageDisplayList> imageDrawArray = new ArrayList<>();
        ArrayList<TextDisplayStore> textDrawArray = new ArrayList<>();
        ArrayList<MarkerHit<MapNode>> frameMarkerHits = new ArrayList<>();

        while ( !isStopped ) {

            try {
                nodeDrawArray.clear();
                imageDrawArray.clear();
                textDrawArray.clear();
                frameMarkerHits = new ArrayList<>();
                this.wait();
            } catch (InterruptedException e) {

                if (isStopped) {
                    LOG.info("NodeDraw Thread exiting");
                    return;
                }

                if (bDebugShowRenderProfileInfo) {
                    nodeComputeTimer.resetTimer();
                    nodeDrawTimer.resetTimer();
                    imageDrawTimer.resetTimer();
                    textDrawTimer.resetTimer();
                    nodeComputeTimer.startTimer();
                }

                if (renderGraphics != null && pdaImage != null) {

                    //
                    // Draw all visible nodes in screen area
                    //

                    boolean select;
                    boolean vis;
                    int flag;

                    MapNode hovered = getMapPanel().hoveredNode;
                    HoverHighlight.HoveredLink hoveredLink = getMapPanel().hoveredLink;

                    for (MapNode mapNode : visibleNodes) {
                        Point nodePos = worldPosToScreenPos(mapNode.x, mapNode.z);
                        // an old node the resample preview replaces: the preview draws it dimmed
                        if (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview.hidesNode(mapNode)) continue;
                        if (nodeSizeScaled >= 2.0) {
                            if (mapNode != getMapPanel().hoveredNode || !mapNode.isSpecialNode()) {
                                vis = mapNode.isNodeHidden() == mapNode.getPreviewNodeHiddenChange();
                                select = SelectionHighlight.isShownSelected(mapNode.isSelected(), mapNode.getPreviewNodeSelectionChange());
                                flag = (mapNode.getPreviewNodeFlagChange())? MapNode.toggleSubprio(mapNode.flag) : mapNode.flag;
                                boolean neighbour = HoverHighlight.isNeighbour(mapNode, hovered, hoveredLink);
                                nodeDrawArray.add(new NodeDisplayList((int) nodePos.getX(), (int) nodePos.getY(), flag, select, vis, bShowJunctionNodes && mapNode.isJunction(), neighbour, speedColour(mapNode)));
                            }
                        }

                        if (bDebugShowAllNodeID) {
                            textDrawArray.add(TextDisplayStore.centred(nodePos, Segment.strong(String.valueOf(mapNode.id))));
                        }

                        if (bDebugShowHeight) {
                            Point2D newPoint = new Point2D.Double(nodePos.getX(), nodePos.getY() + 25);
                            textDrawArray.add(TextDisplayStore.centred(newPoint, Segment.strong(String.valueOf(mapNode.y))));
                        }

                        // one badge per node, at its upper right so the node stays visible: the glyph of the
                        // worst of the checks' findings (once nodes are drawn) with their count; the overlap
                        // mark of a scan and the old Y = -1 badge raise it to a warning, and keep their own
                        // badge on a node the checks have not seen yet
                        NodeFindings findings = bShowCheckBadges && nodeSizeScaled >= 2.0 ? ChecksRunner.findingsOf(mapNode) : null;
                        boolean overlapMarked = mapNode.hasWarning() && mapNode.getWarningType() == NODE_WARNING_OVERLAP;
                        boolean minusOne = !mapNode.hasWarning() && mapNode.y == -1;
                        // the hover box shows the hovered node's findings, so its badge steps aside
                        boolean inHoverBox = getMapPanel().hoveredNode == mapNode && nodeSizeScaled >= MIN_VISIBLE_NODE_SIZE && !AutoDriveEditor.GUI.MapPanel.hoverBoxHidden();
                        CheckBadges.Badge badge = CheckBadges.mapBadge(findings, overlapMarked, minusOne, inHoverBox);
                        if (badge != null) {
                            Point2D disc = CheckBadges.centre(nodePos.getX(), nodePos.getY(), nodeSizeScaledHalf);
                            imageDrawArray.add(new ImageDisplayList(CheckBadges.image(badge, ChecksRunner.isStale(mapNode)), (int) Math.round(disc.getX()), (int) Math.round(disc.getY())));
                        }

                        boolean hasName = mapNode.hasMapMarker() && mapNode.getMarkerName() != null;
                        // the hover box shows the name of the hovered destination, so its own label goes
                        boolean showLabel = hasName && bShowMarkerNames && !inHoverBox && !NodeDragLabelHider.hidesLabelOf(mapNode);
                        boolean showParking = mapNode.isParkDestination() && bShowParkingIcons;

                        // the parking badge moves into the name label, or the hover box, when there is one
                        if (ParkingBadge.onNode(showParking, showLabel, inHoverBox)) {
                            imageDrawArray.add(new ImageDisplayList(getParkingImage(), (int) nodePos.getX(), (int) nodePos.getY()));
                        }

                        // show the node ID if we in debug mode, the higher the node count, the more text spam there is :-P
                        // It will affect editor speed, the more nodes the worse it will get, you have been warned :)

                        if (hasName) {
                            // the pin tip sits on the node at every zoom; the label goes beside the pin,
                            // or beside the node when pins are hidden
                            int pinSize = getMarkerImage().getHeight();
                            Point2D pinPos = markerPinCentre(nodePos.getX(), nodePos.getY(), pinSize, nodeSizeScaledHalf);
                            MarkerHit<MapNode> hit = new MarkerHit<>(mapNode, bShowMarkerIcons ? pinHitBounds(pinPos.getX(), pinPos.getY(), pinSize) : null);
                            frameMarkerHits.add(hit);
                            if (showLabel) {
                                Point2D anchor = bShowMarkerIcons ? pinPos : nodePos;
                                Segment name = Segment.strong(mapNode.getMarkerName());
                                textDrawArray.add(TextDisplayStore.marker(anchor, showParking, hit, name));
                            }
                            if (bShowMarkerIcons) {
                                imageDrawArray.add(new ImageDisplayList(getMarkerImage(), (int) Math.round(pinPos.getX()), (int) Math.round(pinPos.getY())));
                            }
                        }
                    }

                    // do we draw the node hover-over image and add the marker name/group to the drawToScreen list

                    MapNode hoverNode = getMapPanel().getHoveredNode();
                    if (hoverNode != null) {
                        if (hoverNode.isMapNode()) {
                            boolean selected = buttonManager.getCurrentButton() == null || buttonManager.getCurrentButton().showHoverNodeSelect() || hoverNode.isSelected();
                            Point2D hoverNodePos = worldPosToScreenPos(hoverNode.x, hoverNode.z);
                            nodeDrawArray.add(new NodeDisplayList((int) hoverNodePos.getX(), (int) hoverNodePos.getY(), hoverNode.flag, selected, !hoverNode.isNodeHidden(), bShowJunctionNodes && hoverNode.isJunction(), false, speedColour(hoverNode)));
                        }
                    }
                }

                if (bDebugShowRenderProfileInfo) nodeComputeTimer.stopTimer();
                try {
                    drawOrderLatch.await();
                    drawLock.lock();
                    if (bDebugShowRenderProfileInfo) nodeDrawTimer.startTimer();
                    if (!nodeDrawArray.isEmpty() && nodeSizeScaled >= MIN_VISIBLE_NODE_SIZE) drawNodes(renderGraphics, nodeDrawArray);
                    if (bDebugShowRenderProfileInfo) nodeDrawTimer.stopTimer();
                    if (bDebugShowRenderProfileInfo) imageDrawTimer.startTimer();
                    if (!imageDrawArray.isEmpty()) drawImages(renderGraphics, imageDrawArray);
                    if (bDebugShowRenderProfileInfo) imageDrawTimer.stopTimer();
                    if (bDebugShowRenderProfileInfo) textDrawTimer.startTimer();
                    if (!textDrawArray.isEmpty()) drawText(renderGraphics, textDrawArray);
                    markerHits = frameMarkerHits;
                    if (bDebugShowRenderProfileInfo) textDrawTimer.stopTimer();
                } catch (InterruptedException ex) {
                    ex.printStackTrace();
                    throw new RuntimeException(ex);
                } finally {
                    drawLock.unlock();
                }

                if (bDebugShowRenderProfileInfo) {
                    nodeComputeTotal = nodeDrawArray.size();
                }
                threadCountLatch.countDown();
            }
        }
    }

    /** The speed view colour of a node, or null when the view is off or the node not measured yet. */
    private static Color speedColour(MapNode node) {
        if (!SpeedView.isOn()) return null;
        NodeSpeed speed = ChecksRunner.speedOf(node);
        return speed == null ? null : SpeedView.colourOf(speed);
    }

    /** Draws the nodes with the images and size of MapPanel; public so the render boards use this very code. */
    public static void drawNodes(Graphics g, List<NodeDisplayList> nodeList) {
        Graphics2D gTrans = (Graphics2D) g.create();
        Composite visible = AlphaComposite.SrcOver.derive(1f);
        Composite hidden = AlphaComposite.SrcOver.derive(hiddenNodesTransparencyLevel);

        for (NodeDisplayList node : nodeList) {
            gTrans.setComposite((node.isVisible) ? visible : hidden);
            // the speed view replaces the node's type colour by its corner speed colour
            BufferedImage image = node.speedColour != null ? SpeedView.nodeImage(node.speedColour, (int) nodeSizeScaled)
                    : node.isJunction ? junctionNodeImage : (!MapNode.isSubprio(node.flag)) ? regularNodeImage : subprioNodeImage;
            gTrans.drawImage(image, (int) (node.x - (double) (regularNodeImage.getWidth()-1) / 2), (int) (node.y - (double) (regularNodeImage.getHeight()-1) / 2), (int) nodeSizeScaled, (int) nodeSizeScaled, null);

            // the ring images are larger than the node: centre them, at their own size;
            // a selected neighbour keeps its thicker selection ring
            BufferedImage ring = node.isSelected ? selectedNodeOverlayImage : node.isNeighbour ? neighbourNodeOverlayImage : null;
            if (ring != null) {
                gTrans.drawImage(ring, (int) Math.round(node.x - ring.getWidth() / 2.0), (int) Math.round(node.y - ring.getHeight() / 2.0), null);
            }
        }
        gTrans.dispose();
    }

    private void drawImages(Graphics g, ArrayList<ImageDisplayList> imageList) {
        int imageWidth;
        int imageHeight;
        for (ImageDisplayList list : imageList)  {
            imageWidth = list.image.getWidth();
            imageHeight = list.image.getHeight();
            g.drawImage(list.image, (list.x - (imageWidth / 2)), (list.y - (imageHeight / 2)), imageWidth, imageHeight, null);
        }
    }

    private void drawText(Graphics g, ArrayList<TextDisplayStore> textList) {
        Graphics2D gText = MapLabelRenderer.labelGraphics(g);
        // marker labels already drawn in this frame, used to flip a label that would overlap
        ArrayList<Rectangle2D> placed = new ArrayList<>();
        for (TextDisplayStore entry : textList) {
            if (entry.isMarker) {
                entry.hit.setLabel(MapLabelRenderer.drawMarkerLabel(gText, entry.position.getX(), entry.position.getY(), placed, entry.parking, entry.segments));
            } else {
                MapLabelRenderer.drawCentredLabel(gText, entry.position.getX(), entry.position.getY(), entry.segments);
            }
        }
        gText.dispose();
    }

    public static class NodeDisplayList {
        final double x;
        final double y;
        final int flag;
        final boolean isSelected;
        final boolean isVisible;
        final boolean isJunction;
        // linked to the hovered node, or an end of the hovered link: the thinner ring
        final boolean isNeighbour;
        final Color speedColour;

        public NodeDisplayList(int x, int y, int flag, boolean isSelected, boolean isVisible, boolean isJunction) {
            this(x, y, flag, isSelected, isVisible, isJunction, false);
        }

        public NodeDisplayList(int x, int y, int flag, boolean isSelected, boolean isVisible, boolean isJunction, boolean isNeighbour) {
            this(x, y, flag, isSelected, isVisible, isJunction, isNeighbour, null);
        }

        /** @param speedColour the speed view colour, null to draw the node in its type colour */
        public NodeDisplayList(int x, int y, int flag, boolean isSelected, boolean isVisible, boolean isJunction, boolean isNeighbour, Color speedColour) {
            this.speedColour = speedColour;
            this.isNeighbour = isNeighbour;
            this.isJunction = isJunction;
            this.x = x;
            this.y = y;
            this.flag = flag;
            this.isSelected = isSelected;
            this.isVisible = isVisible;
        }
    }

    private static class ImageDisplayList {
        final BufferedImage image;
        final int x;
        final int y;

        public ImageDisplayList(BufferedImage image, int x, int y) {
            this.image = image;
            this.x = x;
            this.y = y;
        }
    }

    private static class TextDisplayStore {
        final Point2D position;
        final boolean isMarker;
        final boolean parking;
        final MarkerHit<MapNode> hit;
        final Segment[] segments;

        private TextDisplayStore(Point2D position, boolean isMarker, boolean parking, MarkerHit<MapNode> hit, Segment... segments) {
            this.position = position;
            this.isMarker = isMarker;
            this.parking = parking;
            this.hit = hit;
            this.segments = segments;
        }

        static TextDisplayStore marker(Point2D pinPos, boolean parking, MarkerHit<MapNode> hit, Segment... segments) { return new TextDisplayStore(pinPos, true, parking, hit, segments); }
        static TextDisplayStore centred(Point2D pos, Segment... segments) { return new TextDisplayStore(pos, false, false, null, segments); }
    }
}
