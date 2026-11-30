package dev.yendrrek.staginggroups.git

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.project.Project
import com.intellij.vcs.commit.CommitModeManager
import dev.yendrrek.staginggroups.domain.SelectedPath
import git4idea.index.GitStageTracker
import git4idea.index.GitStageTrackerListener
import git4idea.index.ui.GitStageDataKeys

/** [StagingArea] read from Git's staging area tracker: staged, unstaged, untracked and conflicted files. */
class GitStagingArea(private val project: Project) : StagingArea {

    // The changelists show unless the commit mode hides them, and only the staging area's mode does.
    override fun isShown(): Boolean = CommitModeManager.getInstance(project).getCurrentCommitMode().isLocalChangesTabHidden

    override fun changedPaths(): ChangedPaths? {
        if (!isShown()) return null
        // One read of the immutable state, so the paths and whether they are complete agree.
        val roots = GitStageTracker.getInstance(project).state.rootStates.values
        val statuses = roots.flatMap { root -> root.statuses.values.filterNot { it.isIgnored() } }
        val paths = statuses.mapTo(HashSet()) { it.path.path }
        // A staged rename, such as one made with `git mv`, is one status at the new path.
        val renames = statuses.mapNotNullTo(HashSet()) { status ->
            status.origPath?.path?.takeIf { it != status.path.path }?.let { Rename(it, status.path.path) }
        }
        return ChangedPaths(paths, renames, isLoaded = roots.all { it.initialized })
    }

    override fun addChangeListener(listener: Runnable, parentDisposable: Disposable) {
        val stageListener = object : GitStageTrackerListener {
            override fun update() = listener.run()
        }
        GitStageTracker.getInstance(project).addListener(stageListener, parentDisposable)
    }

    override fun selectedPaths(dataContext: DataContext): List<SelectedPath>? =
        dataContext.getData(GitStageDataKeys.GIT_FILE_STATUS_NODES)?.map { SelectedPath(it.filePath.path, it.filePath.isDirectory) }
}
