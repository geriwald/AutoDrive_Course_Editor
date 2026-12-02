package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.util.*;
import java.util.function.Consumer;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogUndoRedoMenu.bDebugLogUndoRedoInfo;
import static AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.menu_Redo;
import static AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu.menu_Undo;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Manages a Queue of Changables to perform undo and/or redo operations. Clients can add implementations of the Changeable
 * class to this class, and it will manage undo/redo as a Queue.
 *
 * @author Greg Cope
 *
 */

public class ChangeManager {

    // Interface to implement a Changeable type of action - either undo or redo.
    // @author Greg COpe

    public interface Changeable {
        // Undoes an action
        void undo();

        // Redoes an action
        void redo();

        /**
         * Nodes this change moved, created, removed, restored or otherwise modified; for a change of
         * links, both end nodes of each link. After an undo, the ones still in the network become the
         * selection, so the user sees what came back or changed. Every undo step must report them
         * (ChangeablesReportNodesTest); the checks also use them to know what to re-run.
         */
        default Collection<MapNode> getChangedNodes() { return Collections.emptyList(); }

        /**
         * Nodes connected to the changed ones but not changed themselves, such as the node a new node
         * was linked from. They are selected only when none of the changed nodes exist after the
         * undo (an undone add), so the user still sees where the change was.
         */
        default Collection<MapNode> getNeighbourNodes() { return Collections.emptyList(); }
    }

    // told of every change added, undone or redone (null when the history is cleared), after the menus
    private static final List<Consumer<Changeable>> changeListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addChangeListener(Consumer<Changeable> listener) { changeListeners.add(listener); }

    public static void removeChangeListener(Consumer<Changeable> listener) { changeListeners.remove(listener); }

    private static void tell(Changeable changeable) {
        for (Consumer<Changeable> l : changeListeners) l.accept(changeable);
    }

    // replaced in tests, as the real selection drives the GUI
    static Consumer<List<MapNode>> selectNodes = MultiSelectManager::selectOnly;
    static java.util.function.Supplier<List<MapNode>> currentSelection = () -> MultiSelectManager.multiSelectList;

    //the current index node
    private Node currentIndex;
    //the parent node far left node.
    private final Node parentNode = new Node();
    // bumped on every add, undo, redo and clear, so caches of the network can tell it changed
    private long version;

    /**
     * Creates a new ChangeManager object which is initially empty.
     */
    public ChangeManager(){
        LOG.info("  Initializing ChangeManager");

    }

     // Creates a new ChangeManager which is a duplicate of the parameter in both contents and current index.

    public ChangeManager(ChangeManager manager){
        this();
        currentIndex = manager.currentIndex;
    }

     // Clears all Changables contained in this manager.

    @SuppressWarnings("unused")
    public void clear(){
        // drop the redo chain too: it held the previous config's changes
        parentNode.right = null;
        currentIndex = parentNode;
        version++;
        menu_Undo.setEnabled(false);
        menu_Redo.setEnabled(false);
        tell(null);
    }

     // Add a Changeable to manage.

    public void addChangeable(Changeable changeable){
        Node node = new Node(changeable);
        currentIndex.right = node;
        node.left = currentIndex;
        currentIndex = node;
        version++;
        if (bDebugLogUndoRedoInfo) LOG.info("## ChangeManager.addChangeable() ## Adding Changable for {} : {}", changeable.getClass().getSimpleName(), changeable);
        menu_Undo.setEnabled(true);
        tell(changeable);
    }

    /**
     * Takes back the last change when it is this one, as if it had never been made: it is undone
     * without selecting anything and dropped from the history. A gesture that grows into a bigger
     * one (a click that becomes a double-click) uses it so the whole gesture is one undo step.
     *
     * @return true when the change was the last one and is gone
     */
    public boolean withdraw(Changeable changeable) {
        if (changeable == null || currentIndex == parentNode || currentIndex.changeable != changeable) return false;
        changeable.undo();
        currentIndex = currentIndex.left;
        currentIndex.right = null;
        version++;
        menu_Undo.setEnabled(canUndo());
        menu_Redo.setEnabled(canRedo());
        tell(changeable);
        return true;
    }

     // Return if undo can be performed.

    public long getVersion() { return version; }

    public boolean canUndo() { return currentIndex != parentNode;}

     // Return if redo can be performed.

    public boolean canRedo() { return currentIndex.right != null;}

     // Undoes the Changeable at the current index.

    // tells why undo and redo must wait (links pending in the Link tool), or null when they may run
    private static java.util.function.Supplier<String> undoBlocker = () -> null;

    public static void setUndoBlocker(java.util.function.Supplier<String> blocker) { undoBlocker = blocker; }

    // more reasons to wait, each from its own owner (the resample preview)
    private static final List<java.util.function.Supplier<String>> moreBlockers = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addUndoBlocker(java.util.function.Supplier<String> blocker) { moreBlockers.add(blocker); }

    private static boolean blocked() {
        String why = undoBlocker.get();
        for (java.util.function.Supplier<String> more : moreBlockers) if (why == null) why = more.get();
        if (why == null) return false;
        // a message, not the tool's state: the text panel only
        AutoDriveEditor.GUI.TextPanel.showInTextArea(why, true, false);
        return true;
    }

    public void undo(){
        if (blocked()) return;
        //validate
        if (!canUndo() ){
            LOG.info("Reached Beginning of Undo History.");
            menu_Undo.setEnabled(false);
            return;
        }
        //suspend auto saving
        suspendAutoSaving();
        //undo
        if (currentIndex.changeable != null) {
            Changeable undone = currentIndex.changeable;
            undone.undo();
            selectAffectedNodes(undone);
            tell(undone);
        } else {
            LOG.info("Unable to Undo");
        }
        //set index
        moveLeft();
        // resume auto saving
        resumeAutoSaving();
    }

    /**
     * Moves the internal pointer of the backed linked list to the left.
     * @throws IllegalStateException If the left index is null.
     */

    private void moveLeft(){
        if ( currentIndex.left == null ){
            throw new IllegalStateException("Internal index set to null.");
        }
        currentIndex = currentIndex.left;
        version++;
        menu_Undo.setEnabled(canUndo());
        menu_Redo.setEnabled(canRedo());

    }

    /**
     * Moves the internal pointer of the backed linked list to the right.
     * @throws IllegalStateException If the right index is null.
     */

    private void moveRight(){
        if ( currentIndex.right == null ){
            throw new IllegalStateException("Internal index set to null.");
        }
        currentIndex = currentIndex.right;
        version++;
        menu_Undo.setEnabled(canUndo());
        menu_Redo.setEnabled(canRedo());
    }

    /**
     * Redoes the Changable at the current index.
     * @throws IllegalStateException if canRedo returns false.
     */

    public void redo(){
        if (blocked()) return;
        //validate
        if ( !canRedo() ){
            LOG.info("Reached End of Undo History.");
            menu_Redo.setEnabled(false);
            return;
        }
        // suspend auto saving
        suspendAutoSaving();
        //reset index
        moveRight();
        //redo
        if (currentIndex.changeable != null) {
            currentIndex.changeable.redo();
            // a redo leaves the selection as it was, less the nodes it removed
            dropRemovedNodesFromSelection();
            tell(currentIndex.changeable);
        } else {
            LOG.info("Unable to Redo");
        }
        // resume auto saving
        resumeAutoSaving();
    }

    // after an undo the nodes of the undone step are the selection (selection rule 3)
    private static void selectAffectedNodes(Changeable changeable) {
        Collection<MapNode> changed = changeable.getChangedNodes();
        Collection<MapNode> neighbours = changeable.getNeighbourNodes();
        if (changed.isEmpty() && neighbours.isEmpty()) {
            dropRemovedNodesFromSelection();
            return;
        }
        Set<MapNode> network = network();
        List<MapNode> selection = existing(changed, network);
        if (selection.isEmpty()) selection = existing(neighbours, network);
        selectNodes.accept(selection);
    }

    private static void dropRemovedNodesFromSelection() {
        List<MapNode> selected = currentSelection.get();
        if (selected.isEmpty()) return;
        List<MapNode> kept = existing(selected, network());
        if (kept.size() != selected.size()) selectNodes.accept(kept);
    }

    private static Set<MapNode> network() {
        return RoadMap.networkNodesList == null ? Collections.emptySet() : new HashSet<>(RoadMap.networkNodesList);
    }

    private static List<MapNode> existing(Collection<MapNode> nodes, Set<MapNode> network) {
        List<MapNode> result = new ArrayList<>();
        Set<MapNode> seen = new HashSet<>();
        for (MapNode node : nodes) {
            if (node != null && network.contains(node) && seen.add(node)) result.add(node);
        }
        return result;
    }

    /**
     * Inner class to implement a doubly linked list for our queue of changeables.
     * @author Greg Cope
     *
     */

    private static class Node {
        private Node left = null;
        private Node right = null;
        private final Changeable changeable;

        public Node(Changeable c){
            changeable = c;
        }

        public Node(){
            changeable = null;
        }
    }
}