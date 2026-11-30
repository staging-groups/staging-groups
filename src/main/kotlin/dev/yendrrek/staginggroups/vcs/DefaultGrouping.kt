package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ex.ToolWindowManagerListener
import com.intellij.vcs.commit.CommitModeManager
import dev.yendrrek.staginggroups.git.StagingTrees
import dev.yendrrek.staginggroups.settings.StagingGroupsSettings
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ticks **Group By | Staging Groups** in the staging area unless the user unticked it there
 * ([SettingsState.groupByStagingGroups][dev.yendrrek.staginggroups.settings.SettingsState.groupByStagingGroups]).
 * Without groups it changes nothing in the tree, and off by default the staging groups seem not to
 * work.
 *
 * The platform keeps a tree's grouping only while the plugin is loaded: a tree built without the
 * plugin drops it, and unloading the plugin takes it off. The platform has no default for a grouping,
 * nor an event for a new changes tree. Checks the trees when the plugin starts in a project, when the
 * Commit tool window shows, and when the commit mode switches to the staging area, which builds its
 * tree.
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
        if (!StagingGroupsSettings.getInstance(project).snapshot().groupByStagingGroups) return
        for (tree in StagingTrees.find(project)) {
            val grouping = tree.groupingSupport
            if (grouping.isAvailable(StagingGroupsGroupingPolicy.KEY) && !grouping.get(StagingGroupsGroupingPolicy.KEY)) {
                grouping.set(StagingGroupsGroupingPolicy.KEY, true)
            }
        }
    }

    override fun dispose() {}

    /** Checks the trees each time a tool window that can hold them shows. */
    class ToolWindowTrigger(private val project: Project) : ToolWindowManagerListener {
        override fun toolWindowShown(toolWindow: ToolWindow) {
            if (StagingTrees.canShowIn(toolWindow.id)) getInstance(project).schedule()
        }
    }

    companion object {
        fun getInstance(project: Project): DefaultGrouping = project.service()
    }
}
