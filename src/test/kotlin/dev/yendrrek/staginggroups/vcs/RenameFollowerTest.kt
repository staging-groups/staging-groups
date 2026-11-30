package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.replaceService
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.domain.GroupsState
import dev.yendrrek.staginggroups.git.ChangedPaths
import dev.yendrrek.staginggroups.git.FakeStagingArea
import dev.yendrrek.staginggroups.git.Rename
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** [RenameFollower] against a fake staging area whose renames the test sets. */
class RenameFollowerTest : BasePlatformTestCase() {

    private val readme = Rename("/p/README.md", "/p/NOTES.md")
    private val util = Rename("/p/Util.kt", "/p/Helpers.kt")

    private val store get() = StagingGroupsStore.getInstance(project)
    private lateinit var stagingArea: FakeStagingArea
    private lateinit var scope: CoroutineScope
    private lateinit var follower: RenameFollower

    override fun setUp() {
        super.setUp()
        stagingArea = FakeStagingArea.install(project, testRootDisposable)
        // The light project is shared by every test class: start from one group and a new follower.
        store.update {
            val group = GroupsCommands.create(GroupsState(), "Refactor", "r")
            GroupsCommands.assign(group, listOf(readme.oldPath, util.oldPath), "r")
        }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        follower = RenameFollower(project, scope)
        project.replaceService(RenameFollower::class.java, follower, testRootDisposable)
    }

    override fun tearDown() {
        try {
            scope.cancel()
            Disposer.dispose(follower)
            store.update { GroupsState() }
        } finally {
            super.tearDown()
        }
    }

    fun `test a rename the staging area starts listing puts the new path in the old path's group`() {
        follower.start()

        list(readme)

        waitForAssignments(readme.oldPath, util.oldPath, readme.newPath)
    }

    fun `test a new path taken out of its group stays out while the staging area lists the rename`() {
        follower.start()
        list(readme)
        waitForAssignments(readme.oldPath, util.oldPath, readme.newPath)
        store.update { GroupsCommands.unassign(it, listOf(readme.newPath)) }

        list(readme, util)

        waitForAssignments(readme.oldPath, util.oldPath, util.newPath)
    }

    fun `test starting reads the renames already listed`() {
        list(readme, notify = false)

        follower.start()

        waitForAssignments(readme.oldPath, util.oldPath, readme.newPath)
    }

    fun `test a rename made while the changelists show is followed once the staging area shows again`() {
        follower.start()
        stagingArea.shown = false
        list(readme)
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        assertEquals(setOf(readme.oldPath, util.oldPath), store.state.assignments.keys)

        stagingArea.shown = true
        follower.changesUpdated()

        waitForAssignments(readme.oldPath, util.oldPath, readme.newPath)
    }

    /** Makes the staging area list [renames] and, if [notify], tells the follower. */
    private fun list(vararg renames: Rename, notify: Boolean = true) {
        stagingArea.list(ChangedPaths(renames.mapTo(HashSet()) { it.newPath }, renames.toSet(), isLoaded = true), notify)
    }

    private fun waitForAssignments(vararg paths: String) {
        val expected = paths.toSet()
        PlatformTestUtil.waitWithEventsDispatching(
            { "the assignments to become $expected, not ${store.state.assignments.keys}" },
            { store.state.assignments.keys == expected },
            10,
        )
    }
}
