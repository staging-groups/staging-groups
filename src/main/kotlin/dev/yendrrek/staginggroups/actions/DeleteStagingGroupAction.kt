package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.MessageDialogBuilder
import com.intellij.openapi.ui.Messages
import dev.yendrrek.staginggroups.StagingGroupsBundle
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.domain.StagingGroup
import dev.yendrrek.staginggroups.state.StagingGroupsStore

/**
 * Deletes the staging groups selected in a changes tree. Their files stay changed and become
 * ungrouped. Asks first when any of the groups holds a file.
 */
class DeleteStagingGroupAction : AnAction(), DumbAware {

    /** The EDT, to read the tree's selection. */
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        val groups = e.selectedStagingGroups()
        e.presentation.isEnabledAndVisible = groups.isNotEmpty()
        e.presentation.text = if (groups.size > 1) StagingGroupsBundle.message("action.delete.groups.text") else templateText
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val groups = e.selectedStagingGroups()
        if (groups.isEmpty()) return
        val store = StagingGroupsStore.getInstance(project)
        val ids = groups.mapTo(HashSet()) { it.id }
        if (store.state.assignments.values.any { it in ids } && !confirm(project, groups)) return
        store.update { state ->
            // Another change may have deleted a group while the dialog was open.
            state.groups.filter { it.id in ids }.fold(state) { result, group -> GroupsCommands.delete(result, group.id) }
        }
    }

    private fun confirm(project: Project, groups: List<StagingGroup>): Boolean {
        val message = if (groups.size == 1) {
            StagingGroupsBundle.message("dialog.delete.group.message", groups.single().name)
        } else {
            StagingGroupsBundle.message("dialog.delete.groups.message", groups.size)
        }
        return MessageDialogBuilder.yesNo(StagingGroupsBundle.message("dialog.delete.group.title", groups.size), message)
            .yesText(StagingGroupsBundle.message("dialog.delete.group.confirm"))
            .noText(Messages.getCancelButton())
            .ask(project)
    }
}
