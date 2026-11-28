package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.ui.popup.JBPopupFactory
import dev.yendrrek.staginggroups.StagingGroupsBundle

/**
 * Opens the **Staging Group** menu as a popup for the selected files, the keyboard's way to it. A
 * `<group>` cannot carry a shortcut of its own in `plugin.xml`, so this action holds it.
 */
class ShowStagingGroupMenuAction : AnAction(), DumbAware {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.stagingGroupTargets().isNotEmpty()
    }

    override fun actionPerformed(e: AnActionEvent) {
        val menu = ActionManager.getInstance().getAction(MENU_ID) as? ActionGroup ?: return
        // Disabled entries show, as in the context menu: No Staging Groups is one.
        JBPopupFactory.getInstance()
            .createActionGroupPopup(
                StagingGroupsBundle.message("group.StagingGroups.Assign.text"),
                menu,
                e.dataContext,
                JBPopupFactory.ActionSelectionAid.SPEEDSEARCH,
                true,
            )
            .showInBestPositionFor(e.dataContext)
    }

    private companion object {
        const val MENU_ID = "StagingGroups.Assign"
    }
}
