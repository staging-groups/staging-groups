package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ui.ChangesListView
import com.intellij.openapi.vcs.changes.ui.ChangesTree
import com.intellij.openapi.wm.ToolWindowId
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.util.ui.UIUtil

/**
 * The Commit view's changes trees, where the plugin adds its menu: the changelist tree, and a VCS's
 * own view in its place, such as the Git staging area.
 */
internal object CommitViewTrees {

    /** The changelist tree's view ID. Saved in the plugin's settings: never change it. */
    const val CHANGELISTS_ID = "changelists"

    /** The tool windows the changelist tree can show in, depending on the commit mode. */
    private val TOOL_WINDOW_IDS = listOf(ToolWindowId.COMMIT, ToolWindowId.VCS)

    /** Whether the tool window [toolWindowId] can hold a Commit view tree. */
    fun canShowIn(toolWindowId: String): Boolean = toolWindowId in TOOL_WINDOW_IDS

    /** The ID of [tree]'s view, or `null` for a changes tree elsewhere, such as in a dialog. */
    fun viewId(tree: ChangesTree): String? =
        if (tree is ChangesListView) CHANGELISTS_ID else VcsChangesView.EP_NAME.extensionList.firstOrNull { it.isViewTree(tree) }?.id

    /** Every Commit view tree of [project] built so far, mapped to its view ID. Call on the EDT. */
    fun find(project: Project): Map<ChangesTree, String> {
        val toolWindows = ToolWindowManager.getInstance(project)
        val trees = LinkedHashMap<ChangesTree, String>()
        for (toolWindowId in TOOL_WINDOW_IDS) {
            val contents = toolWindows.getToolWindow(toolWindowId)?.contentManagerIfCreated?.contents ?: continue
            for (content in contents) {
                UIUtil.uiTraverser(content.component).filter(ChangesTree::class.java).forEach { tree ->
                    viewId(tree)?.let { trees[tree] = it }
                }
            }
        }
        return trees
    }
}
