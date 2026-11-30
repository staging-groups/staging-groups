package dev.yendrrek.staginggroups.ui

import com.intellij.ide.DataManager
import com.intellij.openapi.options.BoundSearchableConfigurable
import com.intellij.openapi.options.ex.Settings
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.HyperlinkEventAction
import com.intellij.ui.dsl.builder.panel
import dev.yendrrek.staginggroups.StagingGroupsBundle
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.settings.SettingsState
import dev.yendrrek.staginggroups.settings.StagingGroupsSettings
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import java.awt.Component
import javax.swing.JLabel
import javax.swing.event.HyperlinkEvent

/**
 * **Settings | Version Control | Staging Groups**: clean-up after a commit, groups under *Staged*, and
 * every staging group. A note links to the Git page, where the staging area is switched on.
 */
class StagingGroupsConfigurable(project: Project) :
    BoundSearchableConfigurable(StagingGroupsBundle.message("configurable.display.name"), "", ID) {

    private val settings = StagingGroupsSettings.getInstance(project)
    private val store = StagingGroupsStore.getInstance(project)

    internal val groupsTable = StagingGroupsTable()
    internal lateinit var removeCommittedFiles: JBCheckBox
    internal lateinit var showGroupsUnderStaged: JBCheckBox

    override fun createPanel(): DialogPanel = panel {
        row(NO_LABEL) {
            comment(StagingGroupsBundle.message("settings.staging.area.comment"), action = OpenGitSettings)
        }
        row(NO_LABEL) {
            removeCommittedFiles = checkBox(StagingGroupsBundle.message("settings.remove.committed.files"))
                .comment(StagingGroupsBundle.message("settings.remove.committed.files.comment"))
                .component
        }
        row(NO_LABEL) {
            showGroupsUnderStaged = checkBox(StagingGroupsBundle.message("settings.show.groups.under.staged"))
                .comment(StagingGroupsBundle.message("settings.show.groups.under.staged.comment"))
                .component
        }
        group(StagingGroupsBundle.message("settings.groups.title"), true) {
            row(NO_LABEL) {
                cell(groupsTable.component).align(Align.FILL)
            }.resizableRow()
        }.resizableRow()

        onReset {
            removeCommittedFiles.isSelected = settings.snapshot().autoCleanup
            showGroupsUnderStaged.isSelected = settings.snapshot().showGroupsUnderStaged
            groupsTable.reset(store.snapshot().groups)
        }
        onIsModified { editedSettings() != settings.snapshot() || groupsTable.groups() != store.snapshot().groups }
        onApply {
            val groups = groupsTable.groups()
            store.update { GroupsCommands.replaceGroups(it, groups) }
            val edited = editedSettings()
            settings.update { edited }
        }
    }

    /** No help page exists for it. */
    override fun getHelpTopic(): String? = null

    private fun editedSettings(): SettingsState =
        settings.snapshot().copy(autoCleanup = removeCommittedFiles.isSelected, showGroupsUnderStaged = showGroupsUnderStaged.isSelected)

    /** Selects the Git page in the open Settings dialog. */
    private object OpenGitSettings : HyperlinkEventAction {
        override fun hyperlinkActivated(e: HyperlinkEvent) {
            val source = e.source as? Component ?: return
            val settings = Settings.KEY.getData(DataManager.getInstance().getDataContext(source)) ?: return
            settings.find(GIT_CONFIGURABLE_ID)?.let(settings::select)
        }
    }

    companion object {
        const val ID = "dev.yendrrek.staginggroups.settings"

        /** The ID of **Settings | Version Control | Git**. */
        private const val GIT_CONFIGURABLE_ID = "vcs.Git"

        private val NO_LABEL: JLabel? = null
    }
}
