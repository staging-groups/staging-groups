package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.git.Rename
import dev.yendrrek.staginggroups.git.StagingArea
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps files in their staging groups through renames made outside the IDE, such as `git mv`: when
 * the staging area starts listing a file as renamed from a grouped path, the new path joins that
 * group, unless it is in a group already. The old path keeps its group.
 *
 * Only a rename the staging area starts listing counts, so a new path taken out of its group stays
 * out for as long as the staging area lists that rename. Renames listed when the project opens count
 * as new, and so does a rename made while the changelists show, once the staging area shows again.
 */
@Service(Service.Level.PROJECT)
class RenameFollower(private val project: Project, scope: CoroutineScope) : Disposable {

    // Conflated: a burst of updates is read once, after the last. One reader, so reads keep their order.
    private val updates = Channel<Unit>(Channel.CONFLATED)

    /** The renames listed at the last read; read and written by the reader only. */
    private var listed: Set<Rename> = emptySet()

    private val started = AtomicBoolean()

    init {
        scope.launch {
            for (update in updates) follow()
        }
    }

    /** Starts following the staging area, and reads it once. Starting twice does nothing. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        StagingArea.getInstance(project).addChangeListener(Runnable(::changesUpdated), this)
        changesUpdated()
    }

    /** Reads the staging area again, off the calling thread. */
    fun changesUpdated() {
        updates.trySend(Unit)
    }

    private fun follow() {
        if (project.isDisposed) return
        val renames = StagingArea.getInstance(project).loadedChangedPaths()?.renames ?: return
        val appeared = renames - listed
        listed = renames
        if (appeared.isEmpty()) return
        StagingGroupsStore.getInstance(project).update { state ->
            appeared.fold(state) { followed, rename -> GroupsCommands.followRename(followed, rename.oldPath, rename.newPath) }
        }
    }

    override fun dispose() = Unit

    companion object {
        fun getInstance(project: Project): RenameFollower = project.service()
    }
}
