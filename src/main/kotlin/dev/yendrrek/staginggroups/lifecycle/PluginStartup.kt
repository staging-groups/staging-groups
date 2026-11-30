package dev.yendrrek.staginggroups.lifecycle

import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import dev.yendrrek.staginggroups.vcs.DefaultGrouping
import dev.yendrrek.staginggroups.vcs.EmptySpaceRightClick
import dev.yendrrek.staginggroups.vcs.RenameFollower

/**
 * Starts the plugin's watchers in an opened project. [DynamicUnloadListener] starts them in the open
 * projects when the plugin loads without a restart. Starting twice does nothing.
 */
class PluginStartup : ProjectActivity {

    override suspend fun execute(project: Project) {
        start(project)
    }

    companion object {
        fun start(project: Project) {
            EmptySpaceRightClick.getInstance().start()
            DefaultGrouping.getInstance(project).start()
            RenameFollower.getInstance(project).start()
        }
    }
}
