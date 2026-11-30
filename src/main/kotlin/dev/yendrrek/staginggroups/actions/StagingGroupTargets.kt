package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.project.Project
import dev.yendrrek.staginggroups.domain.AssignTargets
import dev.yendrrek.staginggroups.domain.SelectedPath
import dev.yendrrek.staginggroups.git.StagingArea

/**
 * The event's project while the Commit tool window shows the staging area, or `null`: the Staging
 * Group actions act only then.
 */
internal fun AnActionEvent.stagingAreaProject(): Project? =
    project?.takeUnless { it.isDefault }?.takeIf { StagingArea.getInstance(it).isShown() }

/**
 * The files the Staging Group actions act on: the selected files, with each selected folder replaced
 * by the changed files under it. Empty without a selection, or while the staging area is not shown.
 */
internal fun AnActionEvent.stagingGroupTargets(): List<String> {
    val project = stagingAreaProject() ?: return emptyList()
    val stagingArea = StagingArea.getInstance(project)
    val selection = stagingArea.selectedPaths(dataContext) ?: selectedFiles()
    if (selection.isEmpty()) return emptyList()
    return AssignTargets.resolve(selection) { stagingArea.changedPaths()?.paths.orEmpty() }
}

/**
 * The selected virtual files, as the Project view and editor tabs give them. The staging area's tree
 * lists deleted files too, which have no virtual file, so its selection is read from its own data.
 */
private fun AnActionEvent.selectedFiles(): List<SelectedPath> {
    val files = getData(CommonDataKeys.VIRTUAL_FILE_ARRAY) ?: getData(CommonDataKeys.VIRTUAL_FILE)?.let { arrayOf(it) } ?: return emptyList()
    return files.filter { it.isInLocalFileSystem }.map { SelectedPath(it.path, it.isDirectory) }
}
