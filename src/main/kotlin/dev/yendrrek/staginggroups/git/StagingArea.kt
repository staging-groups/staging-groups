package dev.yendrrek.staginggroups.git

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import dev.yendrrek.staginggroups.domain.SelectedPath

/**
 * A project's Git staging area, where staging groups live. While the Commit tool window shows
 * changelists instead, the plugin offers nothing and leaves the groups as they are.
 */
interface StagingArea {

    /**
     * Whether the Commit tool window shows the staging area: **Enable staging area** is on in
     * **Settings | Version Control | Git**, and the IDE can use it.
     */
    fun isShown(): Boolean

    /** The files the staging area lists, or `null` while it is not [shown][isShown]. */
    fun changedPaths(): ChangedPaths?

    /** Like [changedPaths], or `null` until the staging area has read every repository once. */
    fun loadedChangedPaths(): ChangedPaths? = changedPaths()?.takeIf { it.isLoaded }

    /**
     * Calls [listener], on any thread, each time what the staging area lists may have changed, until
     * [parentDisposable] is disposed.
     */
    fun addChangeListener(listener: Runnable, parentDisposable: Disposable)

    /**
     * The files and folders selected in the staging area's tree, including those under selected
     * nodes, or `null` when [dataContext] does not come from that tree.
     */
    fun selectedPaths(dataContext: DataContext): List<SelectedPath>?

    companion object {
        fun getInstance(project: Project): StagingArea = project.service()
    }
}

/**
 * The [paths] of every file the staging area lists, and the [renames] among them. [isLoaded] is
 * `false` until it has read every repository once; until then, [paths] can miss changed files.
 */
data class ChangedPaths(val paths: Set<String>, val renames: Set<Rename>, val isLoaded: Boolean)

/** A file Git lists at [newPath] as renamed or moved from [oldPath]. */
data class Rename(val oldPath: String, val newPath: String)
