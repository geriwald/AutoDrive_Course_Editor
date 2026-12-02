package AutoDriveEditor.GUI;

import AutoDriveEditor.Managers.ShortcutManager;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;

import AutoDriveEditor.Classes.Curves.CurveHandleDisplay;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Util_Classes.ColourUtils;
import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.EditMarkerButton;
import AutoDriveEditor.GUI.Labels.MapLabelLayout;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer;
import AutoDriveEditor.GUI.Labels.NodeDragLabelHider;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.Segment;
import AutoDriveEditor.GUI.Labels.MarkerHit;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import AutoDriveEditor.GUI.RenderThreads.NodeDrawThread;
import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.GUI.StartPage.StartPage;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.GUI.RenderThreads.HoverHighlight;
import AutoDriveEditor.GUI.RenderThreads.SelectionHighlight;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.RenderManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.RasterFormatException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.GUIUtils.InputEvent_NONE;
import static AutoDriveEditor.Classes.Util_Classes.ImageUtils.getNewBufferImage;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitDoubleToDecimalPlaces;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitFloatToDecimalPlaces;
import static AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.RotationButton.rotation;
import static AutoDriveEditor.GUI.MapImage.*;
import static AutoDriveEditor.GUI.MapPanel.NodeHoverTextList.TYPE_FOOTER;
import static AutoDriveEditor.GUI.MapPanel.NodeHoverTextList.TYPE_HEADER;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogHeightmapInfoMenu.bDebugLogHeightMapInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogLinearLineInfoMenu.bDebugLogLinearlineInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogZoomScaleMenu.bDebugLogZoomScale;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowFrameInfo.bDebugShowFPSInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowFrameInfo.fpsProfileGroup;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowHeightMapInfo.bDebugShowHeightMapInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowHeightMapInfo.heightMapProfileGroup;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowNodeLocationInfo.bDebugShowNodeLocationInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.bDebugShowRenderProfileInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowRenderProfileInfo.renderProfileGroup;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowZoomLevelInfo.bDebugShowZoomLevelInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.ShowZoomLevelInfo.zoomProfileGroup;
import static AutoDriveEditor.GUI.Menus.FileMenu.SaveConfigMenu.menu_SaveConfig;
import static AutoDriveEditor.GUI.Menus.RoutesMenu.SaveRoutesXML.menu_SaveRoutesXML;
import static AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread.*;
import static AutoDriveEditor.GUI.RenderThreads.NodeDrawThread.*;
import static AutoDriveEditor.Listeners.MouseListener.currentPanButton;
import static AutoDriveEditor.Listeners.MouseListener.prevMousePosX;
import static AutoDriveEditor.Listeners.MouseListener.prevMousePosY;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.FOCUS_NODE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.RoadNetwork.RoadMap.getConnection;
import static AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList;
import static AutoDriveEditor.XMLConfig.AutoSave.startAutoSaveThread;
import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static AutoDriveEditor.XMLConfig.GameXML.saveGameConfig;
import static AutoDriveEditor.XMLConfig.RoutesXML.saveRouteManagerXML;

@SuppressWarnings("LoggingSimilarMessage")
public class MapPanel extends JLayeredPane {

    public static final int CONFIG_SAVEGAME = 1;
    public static final int CONFIG_ROUTEMANAGER = 2;

    public static int MIN_VISIBLE_NODE_SIZE = 2;
    public static int configType;

    public final Thread nodeDrawThread;
    public final Thread connectionDrawThread;

    public static final Lock drawLock = new ReentrantLock();
    public static CountDownLatch threadCountLatch;
    public static CountDownLatch drawOrderLatch;
    private byte frameCounter = 0;
    private int averageFPS = 0;
    private float averageFrame = 0;
    private float totalTime;

    public static BufferedImage regularNodeImage;
    public static BufferedImage rotationNodeImage;
    public static BufferedImage subprioNodeImage;
    public static BufferedImage junctionNodeImage;
    public static BufferedImage selectedNodeOverlayImage;
    // the thinner ring of the nodes linked to the hovered node or link
    public static BufferedImage neighbourNodeOverlayImage;
    public static BufferedImage controlNodeImage;
    public static BufferedImage radiusNodeImage;
    // the same handles while hovered or dragged
    public static BufferedImage controlNodeActiveImage, rotationNodeActiveImage, radiusNodeActiveImage;
    private static BufferedImage parkingImage;
    private static BufferedImage markerImage;


    public static float nodeSizeScaled;
    public static float nodeSizeScaledHalf;
    public static float nodeSizeScaledQuarter;
    // on-screen size of the curve control point icons, see CurveHandleDisplay
    public static int curveHandleSize = CurveHandleDisplay.MIN_HANDLE_SIZE;
    public static float nodeSizeWorld;

    public static float gridSpacingX;
    public static float gridSpacingY;
    public static int gridSubDivisions;

    public static double relativeCentreX = 0.5;
    public static double relativeCentreY = 0.5;
    public static double zoomLevel = 1F;
    public static int mapScale = 1;
    public Timer zoomTimer;

    public static boolean stale = false;
    public static RoadMap roadMap;

    public MapNode hoveredNode = null;
    // the link under the pointer when no node is (read by the render threads)
    public volatile HoverHighlight.HoveredLink hoveredLink = null;
    // where the pointer was when the link under it was first hovered: the link's hover box goes beside it
    private volatile int hoverPointerX, hoverPointerY;
    // the hover box of a node or link waits until the pointer rests on it
    private static AutoDriveEditor.GUI.Labels.TooltipDwell tooltipDwell;
    public static boolean isDraggingMap = false;
    private static int panDragButton = MouseEvent.NOBUTTON;
    public static boolean bIsShiftPressed;
    public static Graphics renderGraphics;

    public MapPanel() {

        setLayer(this, 0);
        ShortcutManager.bindMenuAlternates(this);
        AutoDriveEditor.GUI.Labels.MapTooltips.addListener(this::repaint);

        // Add the Listeners needed to handle user input
        MouseListener mouseListener = new MouseListener(this);
        addMouseListener(mouseListener);
        addMouseMotionListener(mouseListener);
        NodeDragLabelHider dragLabelHider = new NodeDragLabelHider();
        addMouseListener(dragLabelHider);
        addMouseMotionListener(dragLabelHider);
        addMouseWheelListener(mouseListener);
        tooltipDwell = new AutoDriveEditor.GUI.Labels.TooltipDwell(AutoDriveEditor.GUI.Labels.TooltipDwell.DELAY_MS, this::repaint);
        addMouseListener(tooltipDwell);
        addMouseMotionListener(tooltipDwell);
        addMouseWheelListener(tooltipDwell);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(tooltipDwell);

        // every Tool panel setting change, pending paths included, repaints the map at once
        AutoDriveEditor.XMLConfig.ToolSettings.addListener(AutoDriveEditor.GUI.ToolPanel.MapRefresh::request);
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton.addPendingListener(AutoDriveEditor.GUI.ToolPanel.MapRefresh::request);

        // Add all keybindings

        InputMap iMap = this.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap aMap = this.getActionMap();
        iMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_SHIFT, InputEvent.SHIFT_DOWN_MASK),"ShiftPressed");
        iMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_SHIFT, InputEvent_NONE, true),"ShiftReleased");
        // Redo's second key (its first is the Ctrl + Y accelerator of the Edit menu)
        iMap.put(AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.ALTERNATE, "RedoAlternate");
        aMap.put("RedoAlternate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JMenuItem redo = AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.menu_Redo;
                if (redo != null && redo.isEnabled()) redo.doClick(0);
            }
        });
        aMap.put("ShiftPressed", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                bIsShiftPressed = true;
            }
        });
        aMap.put("ShiftReleased", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                bIsShiftPressed = false;
            }
        });


        Shortcut focusShortcut = getUserShortcutByID(FOCUS_NODE_SHORTCUT);
        if (focusShortcut != null) {
            Action focusButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (hoveredNode != null) centreNodeInMapPanel(hoveredNode);
                }
            };
            registerShortcut(this, focusShortcut, focusButtonAction, this);
        }

        // Add a ComponentListener to handle window resizing and refreshing
        addComponentListener(new ComponentAdapter(){
            @Override
            public void componentResized(ComponentEvent e) {
                // Part 2 of work around for map resize bug, force a refresh of all the values
                // used to redraw the map.
                forceMapImageRedraw();
            }
        });

        setFocusable(true);

        // start the thread responsible for drawing node connections

        ConnectionDrawThread t1 = new ConnectionDrawThread();
        connectionDrawThread = new Thread(t1 ,"ConnectionDraw Thread");
        connectionDrawThread.start();

        // start the thread responsible for drawing nodes

        NodeDrawThread t2 = new NodeDrawThread();
        nodeDrawThread = new Thread(t2 ,"NodeDraw Thread");
        nodeDrawThread.start();

        // Start the autosave thread ( if enabled in Editor.xml )

        if (bAutoSaveEnabled) {
            startAutoSaveThread();
        } else {
            LOG.info("AutoSave is disabled");
        }

        // Create the map panel icons
        markerImage = getSVGBufferImage(MARKER_ICON, 25, 25);
        parkingImage = getSVGBufferImage(PARKING_ICON, 20, 20);


        // Not sure if this helps, but does not appear to have a negative effect either
        setDoubleBuffered(true);
    }

    // Draw the snap grid

    public synchronized void drawGrid(Graphics g) {

        if (zoomLevel > 2) {

            Point2D panelWorldTopLeft = screenPosToWorldPos(0, 0);
            Point2D panelWorldBottomRight = screenPosToWorldPos(this.getWidth(), this.getHeight());

            g.setColor(colourGridLines);

            double startX = Math.floor(panelWorldTopLeft.getX() / gridSpacingX) * gridSpacingX;
            for (double worldX = startX; worldX < panelWorldBottomRight.getX(); worldX += gridSpacingX) {
                Point2D worldStart = worldPosToScreenPos(worldX, panelWorldTopLeft.getY());
                g.drawLine((int) worldStart.getX(), (int) worldStart.getY(), (int) worldStart.getX(), getMapPanel().getHeight());
            }

            // Draw horizontal lines
            double startY = Math.floor(panelWorldTopLeft.getY() / gridSpacingY) * gridSpacingY;
            for (double worldY = startY; worldY < panelWorldBottomRight.getY(); worldY += gridSpacingY) {
                Point2D worldStart = worldPosToScreenPos(panelWorldTopLeft.getX(), worldY);
                g.drawLine((int) worldStart.getX(), (int) worldStart.getY(), getMapPanel().getWidth(), (int) worldStart.getY());
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        ProfileUtil totalDrawTimer = new ProfileUtil();
        ProfileUtil scaledDrawTimer = new ProfileUtil();
        ProfileUtil gridDrawTimer = new ProfileUtil();
        ProfileUtil renderTimer = new ProfileUtil();
        ProfileUtil buttonDrawTimer = new ProfileUtil();

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED);
        g2.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_SPEED);
        g2.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_DISABLE);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_DEFAULT);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);

        if (roadMap != null) {

            if (bDebugShowRenderProfileInfo || bDebugShowFPSInfo) totalDrawTimer.startTimer();

            if (bDebugShowRenderProfileInfo) scaledDrawTimer.startTimer();
            getResizedMap(g2);
            if (bDebugShowRenderProfileInfo) scaledDrawTimer.stopTimer();

            if (bShowGrid) {
                gridDrawTimer.startTimer();
                drawGrid(g2);
                gridDrawTimer.stopTimer();
            }

            ArrayList<MapNode> visibleNodes = new ArrayList<>();
            Point2D topLeft = screenPosToWorldPos(0, 0);
            Point2D bottomRight = screenPosToWorldPos(getWidth(), getHeight());
            double offScreenDistance = 24 * mapScale;

            // Calculate visible nodes
            for (MapNode mapNode : RoadMap.networkNodesList) {
                if (topLeft.getX() - offScreenDistance < mapNode.x &&
                        bottomRight.getX() + offScreenDistance > mapNode.x &&
                        topLeft.getY() - offScreenDistance < mapNode.z &&
                        bottomRight.getY() + offScreenDistance > mapNode.z) {
                    visibleNodes.add(mapNode);
                }
            }

            // Pass visible nodes to threads
            NodeDrawThread.setVisibleNodes(visibleNodes);
            ConnectionDrawThread.setVisibleNodes(visibleNodes);

            if (bDebugShowRenderProfileInfo) renderTimer.startTimer();
            if (roadMap != null) {

                renderGraphics = g2;
                threadCountLatch = new CountDownLatch(2);
                drawOrderLatch = new CountDownLatch(1);

                connectionDrawThread.interrupt();
                nodeDrawThread.interrupt();

                try {
                    threadCountLatch.await();
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                drawNodeInfo(g2);
            }
            if (bDebugShowRenderProfileInfo) buttonDrawTimer.startTimer();
            RenderManager.drawAll(g2);
            if (bDebugShowRenderProfileInfo) {
                buttonDrawTimer.stopTimer();
                renderTimer.stopTimer();
            }
            if (bDebugShowRenderProfileInfo || bDebugShowFPSInfo) {
                totalDrawTimer.stopTimer();
            }

            if (bDebugShowFPSInfo) {
                float frameTime = (float) totalDrawTimer.getTime(3);
                byte maxFrameCount = 50;
                if (frameCounter < maxFrameCount) {
                    totalTime += frameTime;
                    frameCounter++;
                } else {
                    averageFrame = totalTime / maxFrameCount;
                    averageFPS = (int) (1000 / averageFrame);

                    totalTime = 0;
                    frameCounter = 0;
                }
            }
        } else {

            FlatSVGIcon logo = getSVGIcon(LOGO);
            if (logo != null) {
                int panelWidth = getWidth();
                int panelHeight = getHeight();
                int imageWidth = logo.getWidth();
                int imageHeight = logo.getHeight();

                // Calculate the scaling factor to maintain aspect ratio
                double scaleFactor = Math.min((double) panelWidth / imageWidth, (double) panelHeight / imageHeight);

                // Calculate the new dimensions
                int newWidth = (int) (imageWidth * scaleFactor);
                int newHeight = (int) (imageHeight * scaleFactor);

                BufferedImage buff = getSVGBufferImage(logo, newWidth, newHeight, null);

                // Calculate the top-left coordinates to centre the image
                int x = (panelWidth - newWidth) / 2;
                int y = (panelHeight - newHeight) / 2;

                g.drawImage(buff, x, y, newWidth, newHeight, this);
            }
        }

        if (bDebugShowRenderProfileInfo) {
            renderProfileGroup.reset();
            renderProfileGroup.addText("Connection Compute", connectionComputeTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Connection Drawn", String.valueOf(connectionDrawTotal - skippedConnections));
            renderProfileGroup.addText("Connection Skipped", String.valueOf(skippedConnections));
            renderProfileGroup.addText("Connection Render", connectionDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Node Compute", nodeComputeTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Node Drawn", String.valueOf(nodeComputeTotal));
            renderProfileGroup.addText("Node Render", nodeDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Image Render", imageDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Text Render", textDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Button Render", buttonDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addEmptyLine();
            renderProfileGroup.addCenteredText("Render Times", true);
            renderProfileGroup.addText("Render Thread", renderTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Map Image Render", scaledDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addText("Grid Render", gridDrawTimer.getTime(3) + " ms");
            renderProfileGroup.addLine();
            renderProfileGroup.addText("Total Render Time", totalDrawTimer.getTime(3) + " ms");
        }

        if (bDebugShowZoomLevelInfo) {
            zoomProfileGroup.reset();
            zoomProfileGroup.addText("Current", String.valueOf(limitDoubleToDecimalPlaces(zoomLevel, 1, RoundingMode.HALF_UP)));
            zoomProfileGroup.addText("Maximum", String.valueOf(maxZoomLevel));
        }

        if (bDebugShowFPSInfo) {
            fpsProfileGroup.reset();
            fpsProfileGroup.addText("Average FPS", String.valueOf(averageFPS));
            fpsProfileGroup.addText("Average Frame", limitFloatToDecimalPlaces(averageFrame, 3, RoundingMode.HALF_UP) + " ms");
        }

        debugDisplayManager.drawDebug(g2);

        g2.dispose();
    }

    /**
     * True while the hover box must not show: a node is being dragged (it would hide the snapping
     * guides), or the current tool previews an action on the node (the Node tool's Ctrl removal).
     */
    public static boolean hoverBoxHidden() {
        if (!AutoDriveEditor.GUI.Labels.MapTooltips.current().shows() || NodeDragLabelHider.hidesHoverBox()) return true;
        ButtonManager.ButtonInterface current = buttonManager == null ? null : buttonManager.getCurrentButton();
        return current != null && current.hidesHoverBox();
    }

    /** True when the hover box is drawn: nothing hides it and the pointer has rested on the node or link (TooltipDwell). */
    public static boolean hoverBoxShown() {
        return !hoverBoxHidden() && (tooltipDwell == null || tooltipDwell.shows());
    }

    private void drawNodeInfo(Graphics2D g2) {
        if (!hoverBoxShown()) return;
        HoverHighlight.HoveredLink link = hoveredLink;
        if (hoveredNode == null && link != null) {
            drawLinkInfo(g2, link);
            return;
        }
        ArrayList<NodeHoverTextList> infoList = new ArrayList<>();
        java.util.List<HoverRow> cardRows = java.util.Collections.emptyList();

        if (hoveredNode != null && nodeSizeScaled >= MIN_VISIBLE_NODE_SIZE) {

            // what the node is, its destination, its ID and every finding of the checks
            // the speed view's row comes after the ID: "Speed: 24 km/h, turn 18°"
            HoverRow speedRow = hoveredNode.isControlNode() ? null : AutoDriveEditor.GUI.Speed.SpeedView.hoverRow(AutoDriveEditor.GUI.Checks.ChecksRunner.speedOf(hoveredNode));
            cardRows = AutoDriveEditor.GUI.Labels.HoverCards.nodeRows(hoveredNode,
                    AutoDriveEditor.GUI.Checks.FindingRows.findings(AutoDriveEditor.GUI.Checks.ChecksRunner.findingsOf(hoveredNode)),
                    AutoDriveEditor.Locale.LocaleManager::getLocaleString, bShowParkingIcons, speedRow);

            if (hoveredNode.hasWarning()) {
                infoList.add(new NodeHoverTextList((hoveredNode.getWarningNodes().size()) + " Overlapping Nodes", TYPE_HEADER, Color.BLACK, Color.YELLOW, true, 1.0f));
                int numWarnings = 0;
                for (MapNode overlapNode: hoveredNode.getWarningNodes()) {
                    infoList.add(new NodeHoverTextList("ID: " + overlapNode.id, TYPE_FOOTER, Color.BLACK, new Color(255,255,170), false, 0.75f));
                    numWarnings++;
                    if (numWarnings >= 9) {
                        infoList.add(new NodeHoverTextList(" + " + ((hoveredNode.getWarningNodes().size() + 1) - numWarnings) + " Others", TYPE_FOOTER, Color.BLACK, new Color(255,255,170), true, 0.75f));
                        break;
                    }
                }
            }

            if (bDebugShowNodeLocationInfo) {
                Color nodeInfoBGColour = new Color(200,255,200);
                Color nodeInfoFGColour = Color.BLACK;
                Color connectionBGColour = new Color(255, 200, 0);
                Color connectionFGColour = Color.BLACK;
                infoList.add(new NodeHoverTextList("Node Information", TYPE_HEADER, nodeInfoFGColour, Color.GREEN, true, 1.0f));
                infoList.add(new NodeHoverTextList(getLocaleString("dialog_node_position_x") + ": " + hoveredNode.x, TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                if (!hoveredNode.isControlNode()) infoList.add(new NodeHoverTextList(getLocaleString("dialog_node_position_y") + ": " + hoveredNode.y, TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                infoList.add(new NodeHoverTextList(getLocaleString("dialog_node_position_z") + ": " + hoveredNode.z, TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                if (!hoveredNode.isControlNode()) {
                    String flagType = MapNode.isSubprio(hoveredNode.flag) ? " (Secondary)" : " (Main)";
                    infoList.add(new NodeHoverTextList("Flag: " + hoveredNode.flag + flagType, TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                    if (hoveredNode.isNodeHidden()) infoList.add(new NodeHoverTextList("Hidden: " + hoveredNode.isNodeHidden(), TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                    infoList.add(new NodeHoverTextList("Connections", TYPE_HEADER, connectionFGColour, Color.ORANGE, true, 1.0f));
                    if (!hoveredNode.incoming.isEmpty()) {
                        int numIncoming = 0;
                        infoList.add(new NodeHoverTextList(hoveredNode.incoming.size() + " In ID:", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                        for (MapNode inNode: hoveredNode.incoming) {
                            String type = getConnection(inNode, hoveredNode).getDescription();
                            infoList.add(new NodeHoverTextList("  " + inNode.id + " (" + type + ")", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                            numIncoming++;
                            if (numIncoming > 5) {
                                infoList.add(new NodeHoverTextList(" + " + (hoveredNode.incoming.size() - 5) + " Others", TYPE_FOOTER, connectionFGColour, connectionBGColour, true, 0.75f));
                                break;
                            }
                        }
                    } else {
                        infoList.add(new NodeHoverTextList("   No Incoming", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                    }
                    infoList.add(new NodeHoverTextList("----------", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                    if (!hoveredNode.outgoing.isEmpty()) {
                        infoList.add(new NodeHoverTextList(hoveredNode.outgoing.size() + " Out ID:", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                        int numOutgoing = 0;
                        for (MapNode outNode: hoveredNode.outgoing) {
                            String type = getConnection(hoveredNode, outNode).getDescription();
                            infoList.add(new NodeHoverTextList("  " + outNode.id + " (" + type + ")", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));
                            numOutgoing++;
                            if (numOutgoing > 5) {
                                infoList.add(new NodeHoverTextList(" + " + (hoveredNode.outgoing.size() - 5) + " Others", TYPE_FOOTER, connectionFGColour, connectionBGColour, true, 0.75f));
                                break;
                            }
                        }

                    } else {
                        infoList.add(new NodeHoverTextList("   No Outgoing:", TYPE_FOOTER, connectionFGColour, connectionBGColour, false, 0.75f));

                    }
                    if (!hoveredNode.getHiddenConnectionsList().isEmpty()) {
                        Color hiddenBGColour = Color.CYAN;
                        Color hiddenFGColour = Color.BLACK;
                        infoList.add(new NodeHoverTextList("Hidden Connections", TYPE_HEADER, hiddenFGColour, hiddenBGColour, true, 1.0f));
                        for (MapNode hiddenNode : hoveredNode.getHiddenConnectionsList()) {
                            infoList.add(new NodeHoverTextList("  " + hiddenNode.id, TYPE_FOOTER, hiddenFGColour, hiddenBGColour, false, 0.75f));
                        }
                    }

                } else {
                    infoList.add(new NodeHoverTextList("Flag: Control Node", TYPE_FOOTER, nodeInfoFGColour, nodeInfoBGColour, false, 0.75f));
                }
            }

            if (!infoList.isEmpty() || !cardRows.isEmpty()) {
                // light card in the UI font: the node's card, then the overlap and debug sections,
                // muted headers, bold values, and a colour stripe for the sections whose header
                // colour carries a meaning
                ArrayList<HoverRow> rows = new ArrayList<>(cardRows);
                Color sectionAccent = null;
                for (NodeHoverTextList infoEntry : infoList) {
                    boolean header = infoEntry.type == TYPE_HEADER;
                    if (header) sectionAccent = Color.WHITE.equals(infoEntry.bgColour) ? null : infoEntry.bgColour;
                    rows.add(new HoverRow(header, sectionAccent, MapLabelRenderer.hoverSegments(infoEntry.text, header)));
                }
                Point2D screenPos = worldPosToScreenPos(hoveredNode.x, hoveredNode.z);
                Graphics2D gLabel = MapLabelRenderer.labelGraphics(g2);
                ArrayList<Rectangle2D> labels = new ArrayList<>();
                for (MarkerHit<MapNode> hit : NodeDrawThread.getMarkerHits()) {
                    if (hit.getLabel() != null) labels.add(hit.getLabel());
                }
                MapNode node = hoveredNode;
                MapLabelRenderer.HoverFigure figure = !cardRows.isEmpty() ? schema(() -> AutoDriveEditor.GUI.RenderThreads.HoverSchema.ringOf(node, networkNodesList), node, null) : null;
                MapLabelRenderer.drawHoverBox(gLabel, rows, figure, screenPos.getX(), screenPos.getY(), nodeSizeScaledHalf, getMapPanel().getWidth(), getMapPanel().getHeight(), labels);
                gLabel.dispose();
            }
        }
    }

    // the box of the hovered link, beside the pointer
    private void drawLinkInfo(Graphics2D g2, HoverHighlight.HoveredLink link) {
        java.util.List<HoverRow> rows = AutoDriveEditor.GUI.Labels.HoverCards.linkRows(link.a, link.b, AutoDriveEditor.Locale.LocaleManager::getLocaleString);
        Graphics2D gLabel = MapLabelRenderer.labelGraphics(g2);
        ArrayList<Rectangle2D> labels = new ArrayList<>();
        for (MarkerHit<MapNode> hit : NodeDrawThread.getMarkerHits()) {
            if (hit.getLabel() != null) labels.add(hit.getLabel());
        }
        MapLabelRenderer.HoverFigure figure = schema(() -> AutoDriveEditor.GUI.RenderThreads.HoverSchema.ringOf(link, networkNodesList), null, link);
        MapLabelRenderer.drawHoverBox(gLabel, rows, figure, hoverPointerX, hoverPointerY, LINK_BOX_CLEARANCE, getWidth(), getHeight(), labels);
        gLabel.dispose();
    }

    // the Detailed tooltips' drawing of the hovered node or link with its neighbours; none in Simple
    private static MapLabelRenderer.HoverFigure schema(java.util.function.Supplier<java.util.Set<MapNode>> ringOf, MapNode node, HoverHighlight.HoveredLink link) {
        if (!AutoDriveEditor.GUI.Labels.MapTooltips.current().detailed()) return null;
        java.util.Set<MapNode> ring = ringOf.get();
        return new MapLabelRenderer.HoverFigure(AutoDriveEditor.GUI.RenderThreads.HoverSchema.MIN_WIDTH, AutoDriveEditor.GUI.RenderThreads.HoverSchema::heightFor,
                (g, w, h) -> AutoDriveEditor.GUI.RenderThreads.HoverSchema.paint(g, w, h, ring, node, link));
    }

    // half the room kept clear around the pointer for the link box, like a node's half size
    private static final double LINK_BOX_CLEARANCE = 8;

    private void getResizedMap(Graphics2D g2) throws RasterFormatException {
        if (pdaImage != null) {

            // the panel size may have changed since the last move (window resize)
            clampView();
            // past the map edge: a neutral ground around the image
            g2.setColor(OUTSIDE_MAP);
            g2.fillRect(0, 0, getWidth(), getHeight());

            // Calculate the new draw offset
            double offsetX = relativeCentreX * pdaImage.getWidth() - (this.getWidth() / zoomLevel) / 2;
            double offsetY = relativeCentreY * pdaImage.getHeight() - (this.getHeight() / zoomLevel) / 2;

            // draws only the visible part at high zoom, see MapBackground
            MapBackground.draw(g2, mapPanelImage, zoomLevel, offsetX, offsetY, this.getWidth(), this.getHeight());
        }
    }

    /** Keeps the view within a third of the panel past the map edges, or the extended view (see ViewExtent). */
    private static void clampView() {
        relativeCentreX = ViewExtent.clampCentreX(relativeCentreX, getMapPanel().getWidth(), zoomLevel, pdaImage.getWidth());
        relativeCentreY = ViewExtent.clampCentreY(relativeCentreY, getMapPanel().getHeight(), zoomLevel, pdaImage.getHeight());
    }

    public static void moveMapBy(int diffX, int diffY) {
        if (roadMap != null && pdaImage != null) {
            // Move the relative centre values by the amount specified
            relativeCentreX -= diffX / (zoomLevel * pdaImage.getWidth());
            relativeCentreY -= diffY / (zoomLevel * pdaImage.getHeight());
            clampView();
            widgetManager.updateAllWidgets();
            getMapPanel().repaint();
        }
    }

    public void setNewZoomLevel(int direction) {
        setNewZoomLevel(direction, getWidth() / 2, getHeight() / 2);
    }

    // the screen point the current zoom keeps fixed
    private int zoomAnchorX, zoomAnchorY;

    /** Zoom by wheel steps, keeping the map point under (anchorX, anchorY) where it is on screen. */
    public void setNewZoomLevel(int direction, int anchorX, int anchorY) {
        zoomAnchorX = anchorX;
        zoomAnchorY = anchorY;
        // a fast wheel adds up: each step starts from the pending target, not from the zoom on screen
        double newZoomLevel = getNewZoomLevel(smoothZoom.targetOr(zoomLevel), direction);
        if (bDebugLogZoomScale) LOG.info("## setNewZoomLevel() ## Applying new zoomLevel - Old = {} , New = {}",zoomLevel, newZoomLevel);
        smoothZoom.zoomTo(zoomLevel, newZoomLevel, System.currentTimeMillis());
        if (zoomTimer == null) {
            zoomTimer = new Timer(15, e -> animateZoom());
            zoomTimer.start();
        }
    }

    private final SmoothZoom smoothZoom = new SmoothZoom();

    private void applyZoomAtAnchor(double newZoomLevel) {
        if (pdaImage != null) {
            double[] centre = ZoomAnchor.centreAfterZoom(relativeCentreX, relativeCentreY, zoomLevel, newZoomLevel,
                    zoomAnchorX, zoomAnchorY, getWidth(), getHeight(), pdaImage.getWidth(), pdaImage.getHeight());
            relativeCentreX = centre[0];
            relativeCentreY = centre[1];
        }
        zoomLevel = newZoomLevel;
    }

    private double getNewZoomLevel(double fromZoomLevel, int direction) {
        double newZoomLevel = fromZoomLevel;
        float scaleFactor = (float) Math.pow(1.6, Math.abs(direction));
        if (direction < 0) {
            // Zoom in
            newZoomLevel *= scaleFactor;
        } else if (direction > 0) {
            // Zoom out
            newZoomLevel /= scaleFactor;
        }

        // Calculate the minimum zoom level required to fit the entire image
        // within the mapPanel and make sure we always pick the highest
        double minZoomToFit = ViewExtent.minZoom(getWidth(), getHeight(), pdaImage.getWidth(), pdaImage.getHeight());

        // Enforce minimum and maximum zoom levels
        newZoomLevel = Math.min(Math.max(newZoomLevel, minZoomToFit), maxZoomLevel);
        return newZoomLevel;
    }

    private void animateZoom() {
        applyZoomAtAnchor(smoothZoom.valueAt(System.currentTimeMillis()));
        if (!smoothZoom.isRunning()) {
            zoomTimer.stop();
            zoomTimer = null;
        }
        updateNodeScaling();
        widgetManager.updateAllWidgets();
        repaint();
    }

    public static MapNode getNodeAtWorldPosition(double worldPosX, double worldPosZ) {
        MapNode selected = null;

        if (roadMap != null) {
            // make sure we prioritize returning control nodes over regular nodes
            for (MapNode mapNode : networkNodesList) {
                if (worldPosX < mapNode.x + nodeSizeWorld && worldPosX > mapNode.x - nodeSizeWorld && worldPosZ < mapNode.z + nodeSizeWorld && worldPosZ > mapNode.z - nodeSizeWorld) {
                    selected = mapNode;
                    break;
                }
            }

            if (rotation != null && Objects.equals(buttonManager.getCurrentButtonID(),"RotateButton")) {
                MapNode rotateControlNode = rotation.getControlNode();
                if (worldPosX < rotateControlNode.x + nodeSizeWorld && worldPosX > rotateControlNode.x - nodeSizeWorld && worldPosZ < rotateControlNode.z + nodeSizeWorld && worldPosZ > rotateControlNode.z - nodeSizeWorld) {
                    return rotation.getControlNode();
                }
            }
        }
        return selected;
    }

    public static MapNode getNodeAtScreenPosition(int mousePosX, int mousePosY) {
        MapNode selected = null;
        Point2D outPos;

        if (roadMap != null) {
            // make sure we prioritize returning control nodes over regular nodes
            for (MapNode mapNode : networkNodesList) {
                outPos = worldPosToScreenPos(mapNode.x, mapNode.z);
                if (mousePosX < outPos.getX() + nodeSizeScaledHalf && mousePosX > outPos.getX() - nodeSizeScaledHalf && mousePosY < outPos.getY() + nodeSizeScaledHalf && mousePosY > outPos.getY() - nodeSizeScaledHalf) {
                    // TODO Fix node visibility check
                    /*if (mapNode.isNodeVisible())*/
                    selected = mapNode;
                    break;
                }
            }

            if (curveManager.isCurvePreviewCreated()) {
                MapNode node = curveManager.getControlNodeAt(mousePosX, mousePosY);
                if (node != null) {
                    return node;
                }
            }
        }
        return selected;
    }

    public static double getYValueFromHeightMap(double worldX, double worldZ) {
        MapImage.awaitHeightMap();
        if (heightMapImage != null) {
            int x = worldToHeightMapPixel(worldX, (double) pdaImage.getWidth() * mapScale, heightMapImage.getWidth());
            int y = worldToHeightMapPixel(worldZ, (double) pdaImage.getHeight() * mapScale, heightMapImage.getHeight());
            if (bDebugLogHeightMapInfo) LOG.info("heightmap pixel = {} , {}", x, y);

            BigDecimal bd;
            if (heightmapType == HeightmapFormat.USHORT_GREY && heightMapImage16bit != null) {
                // getRGB() would reduce the 16-bit sample to 8 bits, read the raster instead
                int raw = heightMapImage16bit.getRaster().getSample(x, y, 0);
                bd = new BigDecimal(Double.toString(raw / 65535.0 * heightMapHeightScale));
            } else {
                Color color = new Color(heightMapImage.getRGB(x, y));
                bd = new BigDecimal(Double.toString((float)((color.getRed()<<8) + color.getGreen()) / 256));
            }
            bd = bd.setScale(3, RoundingMode.HALF_UP);
            return bd.doubleValue() / heightMapScale;
        }
        return -1;
    }

    // The heightmap holds one sample per grid point from edge to edge of the map, so a
    // 2049 px heightmap covers a 2048 m map and sample i sits at world (i - 1024) metres.
    public static int worldToHeightMapPixel(double worldPos, double mapSize, int imageSize) {
        int pixel = (int) Math.round((worldPos + (mapSize / 2)) * (imageSize - 1) / mapSize);
        return Math.max(0, Math.min(imageSize - 1, pixel));
    }

     public static Point2D screenPosToWorldPos(int screenX, int screenY) {
        double worldPosX = 0;
        double worldPosY = 0;
        if (pdaImage != null) {
             double topLeftX = (relativeCentreX * pdaImage.getWidth()) - ((getMapPanel().getWidth() / zoomLevel)/2);
             double topLeftY = (relativeCentreY * pdaImage.getHeight()) - ((getMapPanel().getHeight() / zoomLevel)/2);

             double diffScaledX = (double)screenX / zoomLevel;
             double diffScaledY = (double)screenY / zoomLevel;

             int centerPointOffsetX = (pdaImage.getWidth() / 2) * mapScale;
             int centerPointOffsetY = (pdaImage.getHeight() / 2) * mapScale;

             worldPosX = limitDoubleToDecimalPlaces(((topLeftX + diffScaledX) * mapScale) - centerPointOffsetX, 3, RoundingMode.HALF_UP);
             worldPosY = limitDoubleToDecimalPlaces(((topLeftY + diffScaledY) * mapScale) - centerPointOffsetY, 3, RoundingMode.HALF_UP);
         }
         return new Point2D.Double(worldPosX, worldPosY);
    }

    public static Point worldPosToScreenPos(Point2D worldPos) {
        return worldPosToScreenPos(worldPos.getX(), worldPos.getY());
    }

    /**
     * The screen position of a world position without rounding to whole pixels, for geometry
     * drawn over long distances (a line's direction) where rounding would tilt it.
     */
    public static Point2D worldPosToScreenPos2D(Point2D world) {
        int centerPointOffset = 1024 * mapScale;
        double scaledX = ((world.getX() + centerPointOffset) / mapScale) * zoomLevel;
        double scaledY = ((world.getY() + centerPointOffset) / mapScale) * zoomLevel;
        int topLeftX = (int) (relativeCentreX * (pdaImage.getWidth() * zoomLevel)) - (getMapPanel().getWidth() / 2);
        int topLeftY = (int) (relativeCentreY * (pdaImage.getHeight() * zoomLevel)) - (getMapPanel().getHeight() / 2);
        return new Point2D.Double(scaledX - topLeftX, scaledY - topLeftY);
    }

    public static Point worldPosToScreenPos(double worldX, double worldZ) {

        int centerPointOffset = 1024 * mapScale;

        worldX += centerPointOffset;
        worldZ += centerPointOffset;

        int scaledX = (int) ((worldX/ mapScale) * zoomLevel);
        int scaledY = (int) ((worldZ/ mapScale) * zoomLevel);

        double centerXScaled = (relativeCentreX * (pdaImage.getWidth()*zoomLevel));
        double centerYScaled = (relativeCentreY * (pdaImage.getHeight()*zoomLevel));

        int topLeftX = (int)centerXScaled - (getMapPanel().getWidth() / 2);
        int topLeftY = (int)centerYScaled - (getMapPanel().getHeight() / 2);

        return new Point(scaledX - topLeftX, scaledY - topLeftY);
    }

    // TODO: Re-do this function completely
    //       Changes:-
    //       (1) Change the behaviour to examine the current connection and adjust
    //           the incoming/outgoing to accomplish the desired connection type
    //       WARNING:-
    //       EXTREME care needs to be taken, one missed mistake or edge case can cause
    //       this function to corrupt a config beyond repair!!.

    public static boolean createConnectionBetween(MapNode start, MapNode target, Connection.ConnectionType type) {

        if (start == target) {
            if (bDebugLogLinearlineInfo) {
                LOG.info("createConnectionBetween() - start and target cannot be the same");
                new Exception("createConnectionBetween() - start and target cannot be the same").printStackTrace();
            }
            return false;
        }
        if (!networkNodesList.contains(start) || !networkNodesList.contains(target)) {
            LOG.info("createConnectionBetween() - One or more nodes are not part of the networkNodesList");
            LOG.info("createConnectionBetween() - start: {} , target: {}", start, target);
            return false;
        }

        if (!start.outgoing.contains(target)) {
            start.outgoing.add(target);

            if (type == Connection.ConnectionType.REGULAR || type == Connection.ConnectionType.CROSSED_REGULAR || type == Connection.ConnectionType.SUBPRIO) {
                if (!target.incoming.contains(start)) {
                    target.incoming.add(start);
                }
            } else if (type == Connection.ConnectionType.REVERSE || type == Connection.ConnectionType.CROSSED_REVERSE) {
                start.incoming.remove(target);
                target.incoming.remove(start);
                target.outgoing.remove(start);
            } else if (type == Connection.ConnectionType.DUAL) {
                if (!target.incoming.contains(start)) {
                    target.incoming.add(start);
                }
                if (!target.outgoing.contains(start)) {
                    target.outgoing.add(start);
                }
                if (!start.incoming.contains(target)) {
                    start.incoming.add(target);
                }
            }
        } else {
            if (type == Connection.ConnectionType.REGULAR || type == Connection.ConnectionType.CROSSED_REGULAR || type == Connection.ConnectionType.SUBPRIO) {
                start.outgoing.remove(target);
                target.incoming.remove(start);
            } else if (type == Connection.ConnectionType.REVERSE || type == Connection.ConnectionType.CROSSED_REVERSE) {
                start.outgoing.remove(target);
                start.incoming.remove(target);
                target.outgoing.remove(start);
                target.incoming.remove(start);

            } else if (type == Connection.ConnectionType.DUAL) {
                start.outgoing.remove(target);
                start.incoming.remove(target);
                target.incoming.remove(start);
                target.outgoing.remove(start);
            }
        }
        return true;
    }


    //
    // Mouse movement and drag detection
    //

    public void mouseMoved(int mousePosX, int mousePosY) {
        if (pdaImage != null) {
            if (bDebugShowHeightMapInfo) {
                if (heightMapImage != null) {
                    Point2D point = screenPosToWorldPos(mousePosX, mousePosY);

                    double x = worldToHeightMapPixel(point.getX(), (double) pdaImage.getWidth() * mapScale, heightMapImage.getWidth());
                    double y = worldToHeightMapPixel(point.getY(), (double) pdaImage.getHeight() * mapScale, heightMapImage.getHeight());

                    float hValue;

                    if (heightmapType == HeightmapFormat.USHORT_GREY) {
                        hValue = heightMapPixelData[(int) (y * heightMapImage16bit.getWidth() + x)] & 0xFFFF; // Convert to unsigned 16-bit value;
                        heightMapProfileGroup.reset();
                        heightMapProfileGroup.addText("Image Type", "16bit Grey");
                        heightMapProfileGroup.addText("Image Size", String.valueOf((heightMapImage16bit.getWidth() - 1)));
                        heightMapProfileGroup.addText("Value Red", "N/A");
                        heightMapProfileGroup.addText("Value Green", "N/A");

                    } else {
                        Color color = new Color(heightMapImage.getRGB((int)x, (int)y));
                        hValue = (float)((color.getRed()<<8) + color.getGreen());
                        heightMapProfileGroup.addText("Image Type", "8bit RGB");
                        heightMapProfileGroup.addText("Image Size", String.valueOf((heightMapImage.getWidth() - 1)));
                        heightMapProfileGroup.addText("Value Red", String.valueOf(color.getRed()));
                        heightMapProfileGroup.addText("Value Green", String.valueOf(color.getGreen()));
                    }
                    heightMapProfileGroup.addText("Position X", String.valueOf((int)x));
                    heightMapProfileGroup.addText("Position Y", String.valueOf((int)y));
                    heightMapProfileGroup.addText("Raw Value", String.valueOf((int)hValue));
                    heightMapProfileGroup.addText("Calculated Y", String.valueOf(getYValueFromHeightMap(point.getX(), point.getY())));
                    getMapPanel().repaint();
                }
            }

            // the node the current tool takes as under the pointer: its link never wins over it
            ButtonManager.ButtonInterface tool = buttonManager == null ? null : buttonManager.getCurrentButton();
            MapNode cursorPosNode = tool != null ? tool.hoverNodeAt(mousePosX, mousePosY) : getNodeAtScreenPosition(mousePosX, mousePosY);
            Point2D world = screenPosToWorldPos(mousePosX, mousePosY);
            HoverHighlight.HoveredLink cursorLink = HoverHighlight.linkUnderPointer(cursorPosNode, roadMap != null ? networkNodesList : null, world.getX(), world.getY());
            if (cursorPosNode != hoveredNode || !Objects.equals(cursorLink, hoveredLink)) {
                // the link box stays where the link was first hovered: no repaint for each move along it
                hoverPointerX = mousePosX;
                hoverPointerY = mousePosY;
                hoveredNode = cursorPosNode;
                hoveredLink = cursorLink;
                this.repaint();
            }
            if (tooltipDwell != null) tooltipDwell.hover(cursorPosNode != null ? cursorPosNode : cursorLink);
        }
    }

    public void mouseDragged(int mousePosX, int mousePosY) {
        if (isDraggingMap) {
            moveMapBy(mousePosX - prevMousePosX, mousePosY - prevMousePosY);
        } else {
            if (buttonManager != null) {
                ButtonManager.ButtonInterface button = buttonManager.getCurrentButton();
                if (button != null && button.usePanelEdgeScrolling()) {
                    if (mousePosX >= this.getWidth() && mousePosX > prevMousePosX) moveMapBy(- 10, 0);
                    if (mousePosX <= 0 && mousePosX < prevMousePosX) moveMapBy(10, 0);
                    if (mousePosY >= this.getHeight() && mousePosY > prevMousePosY) moveMapBy(0, -10);
                    if (mousePosY <= 0 && mousePosY < prevMousePosY) moveMapBy( 0, 10);
                }
            }
        }
    }

    //
    // Mouse button click/pressed/released states (the pan button drags the map)
    //
    public void mouseButtonPressed(MouseEvent e) {
        if (MouseGestures.MouseButton.fromAwt(e.getButton()) == currentPanButton()) {
            isDraggingMap = true;
            panDragButton = e.getButton();
        }
    }

    // the pan button can change during a drag (a tool picked by a click), so the drag ends with the button that started it
    public void mouseButtonReleased(MouseEvent e) {
        if (e.getButton() == panDragButton) {
            isDraggingMap = false;
            panDragButton = MouseEvent.NOBUTTON;
        }
    }

    public void mouseButtonClicked(MouseEvent e) {
        // a click on a destination pin or its name label edits the marker when no tool is active;
        // a click on a node keeps its usual meaning, even where the pin overlaps it
        // (in game-controls mode the Select tool stands for "no tool")
        boolean noTool = ButtonManager.currentButton == null
                || ButtonManager.currentButton.buttonInterface instanceof MultiSelectButton;
        if (e.getButton() != MouseEvent.BUTTON1 || e.getClickCount() != 1 || !noTool) return;
        if (getNodeAtScreenPosition(e.getX(), e.getY()) != null) return;
        MapNode marker = MapLabelLayout.markerAt(NodeDrawThread.getMarkerHits(), e.getX(), e.getY());
        if (marker != null && marker.hasMapMarker()) EditMarkerButton.editMarker(marker);
    }

    public static void updateNodeScaling() {
        if (pdaImage != null) {
            // odd, and capped so nodes stop growing when zoomed far in
            nodeSizeScaled = NodeScreenSize.nodeSize(nodeSize, zoomLevel);
            nodeSizeScaledHalf = nodeSizeScaled * 0.5f;
            nodeSizeScaledQuarter = nodeSizeScaled * 0.25f;
            curveHandleSize = CurveHandleDisplay.handleSize(nodeSizeScaled);

            Point2D nodeLeftEdge = screenPosToWorldPos((int) (100 - nodeSizeScaledQuarter), 0);
            Point2D nodeRightEdge = screenPosToWorldPos((int) (100 + nodeSizeScaledQuarter), 0);
            nodeSizeWorld = (float) (nodeRightEdge.getX() - nodeLeftEdge.getX());

            // updateWidget the cached node image for the render thread
            updateCachedNodeImages();
        }
    }

    public static void updateCachedNodeImages() {
        Graphics2D g;

        if (nodeSizeScaled > 0) {
            if (getSVGIcon((NODE_ICON)) != null) {

                // Create the regular node image

                FlatSVGIcon nodeNormal = getSVGIcon(NODE_ICON);
                addColourFilter(nodeNormal, new Color(128, 128, 128), colourNodeRegular);

                regularNodeImage = getSVGBufferImage(nodeNormal, (int) nodeSizeScaled, (int) nodeSizeScaled, null);

                // Create the subprio node image
                FlatSVGIcon nodeSubprio = getSVGIcon(NODE_ICON);
                addColourFilter(nodeSubprio, new Color(128, 128, 128), colourNodeSubprio);
                subprioNodeImage = getSVGBufferImage(nodeSubprio, (int) nodeSizeScaled, (int) nodeSizeScaled, null);

                // Create the junction (right-of-way centre) node image
                FlatSVGIcon nodeJunction = getSVGIcon(NODE_ICON);
                addColourFilter(nodeJunction, new Color(128, 128, 128), colourNodeJunction);
                junctionNodeImage = getSVGBufferImage(nodeJunction, (int) nodeSizeScaled, (int) nodeSizeScaled, null);

                selectedNodeOverlayImage = SelectionHighlight.createRingImage(nodeSizeScaled, colourNodeSelected);
                neighbourNodeOverlayImage = SelectionHighlight.createRingImage(nodeSizeScaled, colourNodeSelected, HoverHighlight.neighbourRingStroke(nodeSizeScaled));

                //
                // the curve handles: the control point colour when idle, the accent under the mouse,
                // both ringed by a dark edge so they read on light map areas
                //
                Color accent = UIManager.getColor("Component.accentColor");
                Color activeFill = CurveHandleDisplay.pointFill(true, colourNodeControl, accent);
                controlNodeImage = handleImage(CONTROL_NODE_ICON, colourNodeControl);
                controlNodeActiveImage = handleImage(CONTROL_NODE_ICON, activeFill);
                rotationNodeImage = handleImage(ROTATE_NODE_ICON, colourNodeControl);
                rotationNodeActiveImage = handleImage(ROTATE_NODE_ICON, activeFill);
                radiusNodeImage = handleImage(RADIUS_NODE_ICON, colourNodeControl);
                radiusNodeActiveImage = handleImage(RADIUS_NODE_ICON, activeFill);


            } else {
                // The node SVG file didn't load for some reason, fall back to using the previous version way of creating the node images
                regularNodeImage = getNewBufferImage((int) nodeSizeScaled, (int) nodeSizeScaled, Transparency.BITMASK);
                g = (Graphics2D) regularNodeImage.getGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setColor(colourNodeRegular);
                //g.drawImage(image, 0, 0, (int) nodeSizeScaled, (int) nodeSizeScaled, null);
                g.fillArc(0, 0, (int) nodeSizeScaled, (int) nodeSizeScaled, 0, 360);
                g.dispose();

                subprioNodeImage = getNewBufferImage((int) nodeSizeScaled, (int) nodeSizeScaled, Transparency.BITMASK);
                g = (Graphics2D) subprioNodeImage.getGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setColor(colourNodeSubprio);
                //g.drawImage(image, 0, 0, (int) nodeSizeScaled, (int) nodeSizeScaled, null);
                g.fillArc(0, 0, (int) nodeSizeScaled, (int) nodeSizeScaled, 0, 360);
                g.dispose();

                junctionNodeImage = getNewBufferImage((int) nodeSizeScaled, (int) nodeSizeScaled, Transparency.BITMASK);
                g = (Graphics2D) junctionNodeImage.getGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(colourNodeJunction);
                g.fillArc(0, 0, (int) nodeSizeScaled, (int) nodeSizeScaled, 0, 360);
                g.dispose();

                selectedNodeOverlayImage = SelectionHighlight.createRingImage(nodeSizeScaled, colourNodeSelected);
                neighbourNodeOverlayImage = SelectionHighlight.createRingImage(nodeSizeScaled, colourNodeSelected, HoverHighlight.neighbourRingStroke(nodeSizeScaled));
            }
        }
    }

    /** A curve handle icon in the given fill (its centre dot darker), with its dark edge. */
    private static BufferedImage handleImage(String iconName, Color fill) {
        FlatSVGIcon icon = getSVGIcon(iconName);
        Map<Color, Color> filters = new HashMap<>();
        filters.put(new Color(128,128,128), fill);
        filters.put(new Color(64,64,64), ColourUtils.darken(fill, 50));
        icon.setColorFilter(new FlatSVGIcon.ColorFilter().addAll(filters));
        return CurveHandleDisplay.outlined(getSVGBufferImage(icon, curveHandleSize, curveHandleSize, null));
    }

    private static final Color OUTSIDE_MAP = new Color(0x5a5e63);

    /**
     * Brings the nodes on screen, even beyond the map edge: centres the view on them and zooms
     * so that they all fit (a group smaller than about 40 m keeps the zoom).
     */
    public void showNodes(java.util.List<MapNode> nodes) {
        if (nodes.isEmpty() || pdaImage == null) return;
        double x1 = Double.MAX_VALUE, y1 = Double.MAX_VALUE, x2 = -Double.MAX_VALUE, y2 = -Double.MAX_VALUE;
        for (MapNode n : nodes) {
            double rx = worldToRelative(n.x, pdaImage.getWidth()), ry = worldToRelative(n.z, pdaImage.getHeight());
            if (!Double.isFinite(rx) || !Double.isFinite(ry)) continue;
            ViewExtent.include(rx, ry);
            x1 = Math.min(x1, rx); y1 = Math.min(y1, ry); x2 = Math.max(x2, rx); y2 = Math.max(y2, ry);
        }
        if (x1 > x2) return;
        smoothZoom.stop();
        if (zoomTimer != null) { zoomTimer.stop(); zoomTimer = null; }
        zoomLevel = ViewExtent.fitZoomOrKeep(x1, y1, x2, y2, zoomLevel, getWidth(), getHeight(), pdaImage.getWidth(), pdaImage.getHeight(), maxZoomLevel);
        relativeCentreX = ViewExtent.clampCentreX((x1 + x2) / 2, getWidth(), zoomLevel, pdaImage.getWidth());
        relativeCentreY = ViewExtent.clampCentreY((y1 + y2) / 2, getHeight(), zoomLevel, pdaImage.getHeight());
        updateNodeScaling();
        widgetManager.updateAllWidgets();
        repaint();
    }

    /** World X or Z (metres) to map-image relative units, as worldPosToScreenPos() places it. */
    static double worldToRelative(double world, int imageSize) {
        return (world / mapScale + imageSize / 2.0) / imageSize;
    }

    public void centreNodeInMapPanel(MapNode node) {
        Point2D target = worldPosToScreenPos(node.x, node.z);
        double x = (this.getWidth() >> 1) - target.getX();
        double y = (this.getHeight() >> 1) - target.getY();
        moveMapBy((int) x, (int) y);
        widgetManager.updateAllWidgets();
        getMapPanel().repaint();
    }

    public static void forceMapImageRedraw() {
        if (pdaImage != null) {
            int widthScaled = (int) (getMapPanel().getWidth() / zoomLevel);
            int heightScaled = (int) (getMapPanel().getHeight() / zoomLevel);
            if (widthScaled < 0 || widthScaled> pdaImage.getWidth() || heightScaled < 0 || heightScaled > pdaImage.getHeight()) {
                zoomLevel = Math.max((float) getMapPanel().getWidth()/pdaImage.getWidth(),(float) getMapPanel().getHeight()/pdaImage.getHeight());
            }
            updateNodeScaling();
            widgetManager.updateAllWidgets();
            getMapPanel().repaint();
        }
    }

    public static void checkIfConfigIsStaleAndConfirmSave() {
        if (stale) {
            int response = JOptionPane.showConfirmDialog(editor, getLocaleString("dialog_exit_unsaved"), getLocaleString("AutoDrive"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (response == JOptionPane.YES_OPTION) {
                if (configType == CONFIG_SAVEGAME) {
                    saveGameConfig(null, false, false);
                } else if (configType == CONFIG_ROUTEMANAGER) {
                    saveRouteManagerXML(null, false, false);
                }
                setStale(false);
            }
        }
    }

    //
    // getters
    //

    public static boolean isStale() { return stale; }
    public MapNode getHoveredNode() { return hoveredNode; }
    // Getters for the MapPanel Icons
    public static BufferedImage getParkingImage() { return parkingImage; }
    public static BufferedImage getMarkerImage() { return markerImage; }

    //
    // setters
    //

   public void setRoadMap(RoadMap roadMap) {
       MapPanel.roadMap = roadMap;
       ViewExtent.reset();
       StartPage.setConfigLoaded(roadMap != null);
       ViewState.setConfigLoaded(roadMap != null);
   }

   public void setMapScale(int newMapScale) { MapPanel.mapScale = newMapScale; }

   public static void setStale(boolean newStaleState) {
        if (stale != newStaleState) {
            stale = newStaleState;
            // no window in the headless tests
            if (editor != null) editor.setTitle(createWindowTitleString());
        }
        if (configType == CONFIG_SAVEGAME) {
            menu_SaveConfig.setEnabled(stale);
        } else if (configType == CONFIG_ROUTEMANAGER) {
            menu_SaveRoutesXML.setEnabled(stale);
        }
   }
    public void setHoveredNode(MapNode hoveredNode) { this.hoveredNode = hoveredNode; }


    /**
     * Hold all the information required to display the hover text for a node.
     */
    static class NodeHoverTextList {

        public static final int TYPE_HEADER = 0;
        public static final int TYPE_FOOTER = 1;
        final String text;
        final int type;
        final Color fgColour;
        final Color bgColour;
        final boolean centreText;
        final float transparency;

        public NodeHoverTextList(String text, int type, Color fgColour, Color bgColour, boolean centreText, float transparency) {
            this.text = text;
            this.type = type;
            this.fgColour = fgColour;
            this.bgColour = bgColour;
            this.centreText = centreText;
            this.transparency = transparency;
        }
    }
}
