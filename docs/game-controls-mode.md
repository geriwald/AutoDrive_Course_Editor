# Game controls mode

With game controls on, the editor answers the mouse the way AutoDrive's in-game editor does (extended editor mode). You click on the map with modifier keys and do not have to pick a toolbar tool first.

The mode is on by default. Turn it off in the settings window (the gear button of the action bar): **Editor** tab, **Mouse Controls** box, **Game Controls** checkbox. The setting is stored in `EditorConfig.xml` as `<GameControls>`.

A toolbar tool always wins. While a tool is selected, the map behaves as before. Deselect the tool (click it again) to get the game gestures back.

The **Move nodes** tool and its shortcut are gone from the toolbar while the mode is on, because a right drag on a node already moves it. Turning the checkbox off brings the tool back at once.

## Mouse buttons

In this mode the right button moves things and the left button pans the map, as long as no tool is selected:

| Button | Starts on | No tool selected | Select tool | Other tools |
|---|---|---|---|---|
| Left drag | anywhere (no Shift) | Pan the map | Rectangle (or freeform) selection from empty ground | As without game controls: area selection from empty ground for the tools that select, otherwise nothing |
| Left Shift + left drag | empty ground | Area selection; the Select tool opens with the result | Area selection (any click in Select toggles) | As without game controls |
| Left Shift + left drag | a node | Pan the map | Toggle the node, then nothing | As without game controls |
| Right drag | a node | Move the node, or the whole selection when the node is selected | Same | As without game controls (pan) |
| Right drag | a Bézier or arc control point | Move the control point | Same | Same |
| Right drag | empty ground | Nothing | Pan the map | Pan the map |
| Middle drag | a node | Move the node, like in the game | Same | As without game controls |
| Right click (no movement) | anywhere | Cancel the pending node; left Ctrl / left Alt: edit / delete a destination | Clear the selection | The tool's right click |

A press counts as a click when the mouse moves less than 3 pixels before the release, so a right click keeps its meaning.

With **Pan the map with the middle button** checked (Settings, **Editor** tab), the middle button pans in every case, a left drag from empty ground draws the area selection of the tools that select (as without game controls; with no tool it does nothing, except with left Shift held, which selects as above), and a right drag on a node or a control point still moves it. With the box unchecked (the default), the left button pans while no tool is selected; a selected tool keeps the right-button pan, because its left drag selects, rotates or drags a widget.

A tool selected in the toolbar keeps its upstream behaviour, with two exceptions: a right drag on a node moves it while the Select tool is active, and Bézier and arc control points move with the right button only (the left button no longer grabs them). The move widget (arrows, rotation and radius handles) is not shown on control points in this mode, because the right drag replaces it.

The gestures come from FS25_AutoDrive 3.0.1.4: `scripts/Hud.lua` (`AutoDriveHud:mouseEvent()` and the `mouseEvent*` steps it calls), `scripts/Manager/GraphManager.lua` (connection and section rules) and `scripts/Hud/HudButton.lua`. The code is in `src/main/java/AutoDriveEditor/GameControls/`.

## Keys

The game tells left and right keys apart and uses only four of them: **left Shift**, **left Ctrl**, **left Alt** and **right Shift**. Right Ctrl, right Alt and AltGr do nothing, as in the game. A modifier counts only when it is the exact set listed in the table; for example, left Shift + left Ctrl is not a left Shift gesture.

"Node" below means a node under the mouse pointer. "Selected" is the game's selected node, shown in the editor with a white ring and a dashed line to the mouse pointer.

## Gesture table

| Game gesture | Game action | Editor action in game controls mode |
|---|---|---|
| Left click on a node, nothing selected | Select the node | Same |
| Left click on a second node | Toggle a one-way connection from the selected node, then unselect | Same (one undo step) |
| Left click on the selected node | Unselect | Same |
| Left Ctrl + left Alt + left click on a second node | Toggle a two-way connection | Same |
| Right Shift + left click on a second node | Toggle a reverse connection | Same |
| Left Shift + left click on a node, nothing selected | Toggle the node between normal and secondary | **Changed:** switch to the Select tool and select the node |
| Left Shift + left click on a second node | (no action) | **Changed:** cancel the pending connection, switch to the Select tool and select both nodes. Further left Shift + clicks in the Select tool add or remove nodes, like any click there |
| Left Alt + left click on a node, nothing selected | Delete the node | Same |
| Left Ctrl + left click on empty ground | Create a node there and select it, so the next one chains from it | Same; the new node takes its height from the heightmap |
| (not in game) Left Ctrl + left click on a connection, within 6 pixels and not on a node | (editor addition) | Insert the node on the connection, at the click projected onto it. The connection is cut in two of the same type (one-way keeps its direction, two-way stays two-way, reverse stays reverse). The height is interpolated between the two end nodes. When chaining, the new node is also connected from the previous one, unless that one is an end of the cut connection. One undo step restores the original connection |
| Left Ctrl + left click on a node, nothing selected | Mark the node as the start of a chain | Same |
| Left Ctrl + left click on empty ground, after a chain start or a node created that way | Create a node connected from the previous one (one-way) | Same (node and connection are one undo step) |
| ... with left Shift added | ... the new node is secondary | Same |
| ... with left Alt added | ... the connection is two-way | Same |
| ... with right Shift added | ... the connection is reverse; secondary and two-way are ignored | Same |
| Left click with no modifier, after creating nodes | End the chain (unselect) | Same |
| (not in game) Left click with no modifier on empty ground, with a node selected | (the game keeps the selection) | Unselect the node |
| (not in game) Right click with no modifier and no movement, on a node or not, with a node selected | (no editor action in the game) | Unselect the node |
| (not in game) **Esc**, with a node selected | (no editor action in the game) | Unselect the node |
| Select a junction node, then left Ctrl + left click on the next node of a section | Cycle the direction of the whole section, up to the next junction: one-way, backward, two-way | Same |
| Select a junction node, then left Shift + left click on the next node of a section | Toggle secondary on the inner nodes of the section | **Replaced** by the left Shift selection above. Use the **Swap priority** tool for secondary |
| Select a junction node, then left Shift + left Ctrl + left Alt + left click on the next node | Delete the inner nodes of the section, and its last node if it is a dead end | Same |
| Right or middle button drag on a node | Move the node; the height follows the terrain | Same with the right button. The middle button pans instead when it is the pan button. Node snapping applies; left Alt places the node freely |
| ... with left Shift held while dragging | Move the node and keep its height | Same. Left Shift and left Alt may already be held when the button goes down |
| (not in game) Right button drag on a node of the editor selection | (the game has no multiple selection) | Move the whole selection with it, as one undo step. Also works while the Select tool is active |
| (not in game) Right button drag on a Bézier or arc control point | (the game has no curve tool) | Move the control point, even while a curve tool is selected. A right click on the point keeps its usual meaning. The mouse pointer turns into a move cursor over a control point |
| (not in game) Left button drag | (no editor action in the game) | Pan the map while no tool is selected. A left drag no longer moves a node or a control point in this mode. Outside game controls mode, a left drag on a control point still moves it |
| (not in game) Left Shift + left button drag from empty ground, no tool selected | (no editor action in the game) | Draw the area selection (rectangle or freeform, as set on the Select tool) and open the Select tool with the result. Left Shift + click selects the same way; a left Shift drag that starts on a node still pans, so the two never clash. Moving with the height kept is left Shift + right drag |
| (not in game) Left Ctrl + right click on a node | (destinations are made with the HUD **Create Target** button, on the waypoint closest to the vehicle) | Create a destination on the node, or edit it if it has one. Opens the editor's destination dialog |
| (not in game) Left Alt + right click on a node | (HUD **Remove Waypoint** button, right click: remove the destination of the closest waypoint) | Delete the destination of the node |

While a node is selected, the info panel shows a hint ("Click another node to connect (... left Shift: select both) - Esc or right click to cancel"). Esc, a right click and a click on empty ground all cancel the selection and any chain without changing the network. Esc is ignored while a text field or another window has the focus. A right click only cancels when the pointer did not move: a right drag moves a node (or does nothing on empty ground) and never cancels.

Every change is one step in the editor's undo history.

## Node spacing wheel (not a game gesture)

**Ctrl + mouse wheel** while a line tool (one-way, two-way, reverse, secondary) has its start node picked changes the spacing of the nodes inserted along the line, live. With a Bezier or arc curve being edited, it changes the curve's node count instead. The plain wheel still zooms, and the game gestures above use Ctrl only on clicks, so the two do not clash. These tools are toolbar tools, so they take priority over the game gestures anyway.

## Gestures with no editor equivalent

| Game gesture | Why it is not mapped |
|---|---|
| Left Alt + mouse wheel with a node selected, then left Alt + left click | The game grows a selection circle around the selected node and deletes every waypoint in it. The editor uses the wheel to zoom, and its own area selection (the Select tool, left drag from empty space, then Delete) does the same job. |
| Curved connection preview between the selected and the hovered node (`createSplineInterpolationBetween`) | The game bends the new connection along a spline computed from the neighbouring waypoints. The editor connects with a straight line; its Bézier and arc tools make curves. |
| Record button: left click (one-way), right click (two-way), left Shift + click (secondary), left Ctrl + click (two lanes), left Ctrl + left Shift + click (secondary lanes) | Recording drops waypoints behind a driving vehicle. The editor has no vehicle. |
| Park button **P**: left Ctrl + right click sets the park destination, left Alt + right click deletes it | Park destinations belong to vehicles and tools. The editor shows them but does not edit them. |
| HUD **Create Target** left click / right click (create, edit destination) | Mapped onto left Ctrl / left Alt + right click on a node, see above. |
| HUD **Remove Waypoint** left click (delete the closest waypoint) | Same result as left Alt + left click on a node. |
| Keyboard shortcuts of the game editor (toggle connection to the selected neighbour, next/previous neighbour, create/edit/remove target) | They act on the waypoint closest to the vehicle and on a "selected neighbour" picked with the keyboard. The editor has no vehicle position; the mouse gestures cover the same actions. |
| Colour assignment mode (`colorAssignmentMode` setting) | Debug feature of the game, not part of the route network. |
| Grid snapping | The game has no grid. Game gestures place nodes exactly under the pointer even when grid snapping is on; the **New Node** tool still snaps. |
