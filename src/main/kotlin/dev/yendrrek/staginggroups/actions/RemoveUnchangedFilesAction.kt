package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ChangeListManager
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.git.StagingArea
import dev.yendrrek.staginggroups.state.StagingGroupsStore

/**
 * Takes every file the staging area no longer lists out of its staging group, such as a file whose
 * changes were committed or rolled back. Enabled when a group holds such a file.
 */
class RemoveUnchangedFilesAction : AnAction(), DumbAware {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.stagingAreaProject()
        e.presentation.isVisible = project != null
        if (project == null) return
        e.presentation.isEnabled = hasUnchangedFiles(project)
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        // After the pending refresh: a file changed a moment ago must not count as unchanged.
        ChangeListManager.getInstance(project).invokeAfterUpdate(true) {
            if (!project.isDisposed) removeUnchangedFiles(project)
        }
    }

    private fun hasUnchangedFiles(project: Project): Boolean {
        val assigned = StagingGroupsStore.getInstance(project).snapshot().state.assignments.keys
        if (assigned.isEmpty()) return false
        val changed = StagingArea.getInstance(project).loadedChangedPaths()?.paths ?: return false
        return assigned.any { it !in changed }
    }

    private fun removeUnchangedFiles(project: Project) {
        // Until the staging area has read every repository, any file could look unchanged.
        val changed = StagingArea.getInstance(project).loadedChangedPaths()?.paths ?: return
        StagingGroupsStore.getInstance(project).update { GroupsCommands.retain(it, changed) }
    }
}
