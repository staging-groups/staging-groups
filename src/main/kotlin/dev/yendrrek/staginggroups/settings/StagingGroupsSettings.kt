package dev.yendrrek.staginggroups.settings

import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.StoragePathMacros
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.util.xmlb.annotations.OptionTag
import dev.yendrrek.staginggroups.state.StagingGroupsListener

/**
 * Persisted Staging Groups settings. [autoCleanup] is **Remove committed files from staging groups**,
 * [showGroupsUnderStaged] is **Show staging groups under Staged**. [groupByStagingGroups] is the user's
 * last choice of **Group By | Staging Groups** in the staging area, on until they untick it.
 *
 * Persisted: never rename this class or its properties, or change their XML names. The annotations
 * are what make the platform's serialiser store these final fields.
 */
data class SettingsState(
    @field:OptionTag("autoCleanup") @JvmField val autoCleanup: Boolean = false,
    @field:OptionTag("showGroupsUnderStaged") @JvmField val showGroupsUnderStaged: Boolean = false,
    @field:OptionTag("groupByStagingGroups") @JvmField val groupByStagingGroups: Boolean = true,
)

/**
 * A project's Staging Groups settings. A change to how the trees show the groups is announced on
 * [StagingGroupsListener.TOPIC], so they rebuild.
 */
@Service(Service.Level.PROJECT)
@State(name = "StagingGroupsSettings", storages = [Storage(StoragePathMacros.WORKSPACE_FILE)])
class StagingGroupsSettings(private val project: Project) : SerializablePersistentStateComponent<SettingsState>(SettingsState()) {

    /** The current settings; cheap to call often and from any thread. */
    fun snapshot(): SettingsState = state

    /** Applies [change] atomically. */
    fun update(change: (SettingsState) -> SettingsState) {
        var before: SettingsState? = null
        val after = updateState { current -> change(current).also { before = current } }
        if (before?.showGroupsUnderStaged != after.showGroupsUnderStaged && !project.isDisposed) {
            project.messageBus.syncPublisher(StagingGroupsListener.TOPIC).groupsChanged()
        }
    }

    companion object {
        fun getInstance(project: Project): StagingGroupsSettings = project.service()
    }
}
