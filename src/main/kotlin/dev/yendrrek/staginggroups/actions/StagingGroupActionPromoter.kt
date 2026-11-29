package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionPromoter
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.DataContext

/**
 * Puts [RenameStagingGroupAction] and [DeleteStagingGroupAction] ahead of the platform's actions
 * that share their keys, so that on a staging group node Shift+F6 renames the group, not the
 * enclosing changelist, and Delete deletes the group, not its files. Both are enabled only on group
 * nodes, so everywhere else the key reaches the platform's action as before.
 */
class StagingGroupActionPromoter : ActionPromoter {

    override fun promote(actions: List<AnAction>, context: DataContext): List<AnAction> =
        actions.filter { it is RenameStagingGroupAction || it is DeleteStagingGroupAction }
}
