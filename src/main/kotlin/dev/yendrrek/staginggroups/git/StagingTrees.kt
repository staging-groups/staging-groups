package dev.yendrrek.staginggroups.git

import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ui.ChangesTree
import com.intellij.openapi.wm.ToolWindowId
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.util.ui.UIUtil
import git4idea.index.ui.GitStageTree

/** The staging area's trees, where the plugin shows its groups and adds its menu. */
internal object StagingTrees {

    /** Names the staging area's tree in the plugin's saved settings: never change it. */
    const val VIEW_ID = "git-staging-area"

    /** The tool windows the staging area can show in, depending on the IDE's layout. */
    private val TOOL_WINDOW_IDS = listOf(ToolWindowId.COMMIT, ToolWindowId.VCS)

    /** Whether the tool window [toolWindowId] can hold the staging area. */
    fun canShowIn(toolWindowId: String): Boolean = toolWindowId in TOOL_WINDOW_IDS

    /** Whether [tree] is the staging area's tree, not a changes tree elsewhere. */
    fun isStagingTree(tree: ChangesTree): Boolean = tree is GitStageTree

    /** Every staging area tree of [project] built so far. Call on the EDT. */
    fun find(project: Project): List<ChangesTree> {
        val toolWindows = ToolWindowManager.getInstance(project)
        val trees = ArrayList<ChangesTree>()
        for (toolWindowId in TOOL_WINDOW_IDS) {
            val contents = toolWindows.getToolWindow(toolWindowId)?.contentManagerIfCreated?.contents ?: continue
            for (content in contents) {
                UIUtil.uiTraverser(content.component).filter(ChangesTree::class.java).filter(::isStagingTree).forEach { trees += it }
            }
        }
        return trees
    }
}
