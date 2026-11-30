package dev.yendrrek.staginggroups.vcs

import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.vcs.changes.ui.ChangesTree
import dev.yendrrek.staginggroups.git.StagingTrees
import java.awt.AWTEvent
import java.awt.event.MouseEvent
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities

/**
 * Clears the staging area tree's selection when it is right-clicked below its last row, as file
 * managers do, so the context menu acts on what is under the pointer rather than on rows selected
 * earlier. Sees the press before the tree and its menu do.
 */
@Service(Service.Level.APP)
class EmptySpaceRightClick : Disposable {

    private val started = AtomicBoolean()

    fun start() {
        if (!started.compareAndSet(false, true)) return
        IdeEventQueue.getInstance().addPreprocessor(IdeEventQueue.EventDispatcher(::preprocess), this)
    }

    /** Never consumes the event. */
    private fun preprocess(event: AWTEvent): Boolean {
        if (event !is MouseEvent || event.id != MouseEvent.MOUSE_PRESSED) return false
        if (!event.isPopupTrigger && !SwingUtilities.isRightMouseButton(event)) return false
        // Queued mouse events come from the window; the tree is the component under the pointer.
        val source = event.component ?: return false
        val tree = SwingUtilities.getDeepestComponentAt(source, event.x, event.y) as? ChangesTree ?: return false
        if (!StagingTrees.isStagingTree(tree)) return false
        val y = SwingUtilities.convertPoint(source, event.point, tree).y
        if (isBelowLastRow(tree, y)) tree.clearSelection()
        return false
    }

    private fun isBelowLastRow(tree: ChangesTree, y: Int): Boolean {
        val lastRow = tree.rowCount - 1
        if (lastRow < 0) return true
        val bounds = tree.getRowBounds(lastRow) ?: return false
        return y >= bounds.y + bounds.height
    }

    override fun dispose() {}

    companion object {
        fun getInstance(): EmptySpaceRightClick = service()
    }
}
