package dev.yendrrek.staginggroups.git

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.project.Project
import com.intellij.testFramework.replaceService
import dev.yendrrek.staginggroups.domain.SelectedPath

/**
 * A [StagingArea] whose state the test sets. [changed] is what it lists while [shown]; [selection] is
 * what its tree has selected, or `null` for an event from elsewhere.
 */
class FakeStagingArea : StagingArea {

    @Volatile
    var shown = true

    @Volatile
    var changed = ChangedPaths(emptySet(), emptySet(), isLoaded = true)

    @Volatile
    var selection: List<SelectedPath>? = null

    private val listeners = mutableListOf<Runnable>()

    /** Sets what the staging area lists and, if [notify], tells the listeners, as Git does after an update. */
    fun list(changed: ChangedPaths, notify: Boolean = true) {
        this.changed = changed
        if (notify) listeners.forEach(Runnable::run)
    }

    override fun isShown(): Boolean = shown

    override fun changedPaths(): ChangedPaths? = changed.takeIf { shown }

    override fun addChangeListener(listener: Runnable, parentDisposable: Disposable) {
        listeners += listener
    }

    override fun selectedPaths(dataContext: DataContext): List<SelectedPath>? = selection.takeIf { shown }

    companion object {
        /** Replaces [project]'s staging area with a new fake until [parentDisposable] is disposed. */
        fun install(project: Project, parentDisposable: Disposable): FakeStagingArea =
            FakeStagingArea().also { project.replaceService(StagingArea::class.java, it, parentDisposable) }
    }
}
