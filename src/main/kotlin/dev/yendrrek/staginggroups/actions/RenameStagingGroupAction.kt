package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.ui.Messages
import dev.yendrrek.staginggroups.StagingGroupsBundle
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.state.StagingGroupsStore

/**
 * Asks for a new name for the staging group selected in a changes tree. Shown while group nodes are
 * selected; enabled when they are all one group.
 */
class RenameStagingGroupAction : AnAction(), DumbAware {

    /** The EDT, to read the tree's selection. */
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        val groups = e.selectedStagingGroups()
        e.presentation.isVisible = groups.isNotEmpty()
        e.presentation.isEnabled = groups.size == 1
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val group = e.selectedStagingGroups().singleOrNull() ?: return
        val store = StagingGroupsStore.getInstance(project)
        val name = Messages.showInputDialog(
            project,
            StagingGroupsBundle.message("dialog.group.name"),
            StagingGroupsBundle.message("dialog.rename.group.title"),
            null,
            group.name,
            NameValidator(group.id) { store.state },
        ) ?: return
        store.update { state ->
            // Another change may have deleted the group, or taken the name, while the dialog was open.
            when {
                state.groups.none { it.id == group.id } -> state
                GroupsCommands.nameProblem(state, name, group.id) != null -> state
                else -> GroupsCommands.rename(state, group.id, name)
            }
        }
    }
}
