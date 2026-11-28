package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ex.ToolWindowManagerListener
import com.intellij.vcs.commit.CommitModeManager
import dev.yendrrek.staginggroups.settings.StagingGroupsSettings
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ticks **Group By | Staging Groups** in each Commit view tree of a project the first time the tree
 * shows, once per view: unticked afterwards, it stays off. Without groups it changes nothing in the
 * tree, and off by default the staging groups seem not to work.
 *
 * The platform has no default for a grouping, nor an event for a new changes tree. Checks the trees
 * when the Commit tool window shows, and when the commit mode switches between the staging area and
 * the changelists, which replaces the tree.
 */
@Service(Service.Level.PROJECT)
class DefaultGrouping(private val project: Project) : Disposable {

    private val started = AtomicBoolean()

    /** Starts watching for the commit mode to switch, and checks the trees built so far. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        CommitModeManager.subscribeOnCommitModeChange(project.messageBus.connect(this), CommitModeManager.CommitModeListener { schedule() })
        schedule()
    }

    /** Checks the trees once pending UI updates, such as a tree replaced on a mode switch, are done. */
    fun schedule() {
        ApplicationManager.getApplication().invokeLater(::apply, project.disposed)
    }

    private fun apply() {
        val settings = StagingGroupsSettings.getInstance(project)
        for ((tree, viewId) in CommitViewTrees.find(project)) {
            if (viewId in settings.snapshot().defaultGroupingApplied) continue
            val grouping = tree.groupingSupport
            if (!grouping.isAvailable(StagingGroupsGroupingPolicy.KEY)) continue
            grouping.set(StagingGroupsGroupingPolicy.KEY, true)
            settings.update { it.copy(defaultGroupingApplied = it.defaultGroupingApplied + viewId) }
        }
    }

    override fun dispose() {}

    /** Checks the trees each time a tool window that can hold them shows. */
    class ToolWindowTrigger(private val project: Project) : ToolWindowManagerListener {
        override fun toolWindowShown(toolWindow: ToolWindow) {
            if (CommitViewTrees.canShowIn(toolWindow.id)) getInstance(project).schedule()
        }
    }

    companion object {
        fun getInstance(project: Project): DefaultGrouping = project.service()
    }
}
