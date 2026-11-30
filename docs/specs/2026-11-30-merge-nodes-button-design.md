# Merge nodes button — design

Date: 2026-11-30. Branch `feat/merge-nodes-button`.

## Problem
Joining nodes by hand meant deleting one and redrawing its links. The only merge was the
overlap merge of the Checks panel, which needs nodes closer than the overlap distance.

## Decisions
- A « Merge » button in the Nodes group of the toolbar, between Rotate and Delete (edit the
  nodes, then delete them). It is an action, not a tool: it acts on the selection and leaves
  the current tool on.
- The node kept is the only destination (map marker) among the selected nodes, else the first
  selected; it keeps its position. Two destinations or more are refused with a message, so no
  destination is lost.
- Links of the other nodes move to the kept node; links between merged nodes and duplicates
  disappear (`OverlapMerge`, so one undo step that restores nodes, links and ids). The kept
  selection is cleared afterwards (undo and redo still select what they change).
- Greyed with fewer than 2 selected nodes. Shortcut Shift + M (free; M is Move).
- Help guide (what, steps, game-controls steps), Shortcuts view (Nodes group), short label.

## Acceptance criteria
- AC1 2+ selected nodes merge into one, by the rules above (unit tests on `SelectionMerge`).
- AC2 The button is greyed with 0 or 1 selected node and follows every selection change.
- AC3 One undo step restores the nodes, their links and their ids.
- AC4 Two selected destinations: nothing changes, a message says why.

## Out of scope
- Moving the kept node to the average position.
- An upstream port: it builds on the fork's OverlapMerge, toolbar groups and help guides.
