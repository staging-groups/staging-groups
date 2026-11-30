package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.vcs.changes.actions.SetChangesGroupingAction
import git4idea.index.ui.GitStageDataKeys

/**
 * **Group By | Staging Groups** in the staging area. Hidden in every other changes tree, such as the
 * changelists, which never show staging groups.
 */
class ToggleStagingGroupsGroupingAction : SetChangesGroupingAction() {
    override val groupingKey: String get() = StagingGroupsGroupingPolicy.KEY

    override fun update(e: AnActionEvent) {
        super.update(e)
        if (e.getData(GitStageDataKeys.GIT_STAGE_TREE) == null) e.presentation.isEnabledAndVisible = false
    }
}
