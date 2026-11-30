package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.waitFor
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Duration

/** Staging groups following a rename made outside the IDE, such as `git mv` in a terminal. */
@ExtendWith(RemoteRobotExtension::class)
class FollowGitRenamesUiTest {

    @BeforeEach
    fun setUp(robot: RemoteRobot) {
        robot.resetFixtureRepo()
        robot.setStagingGroups(
            linkedMapOf(
                "Feature A" to listOf("src/Foo.kt", "src/Qux.kt"),
                "Refactor" to listOf("src/util/Util.kt", "README.md"),
            ),
        )
        robot.activateCommitToolWindow()
    }

    @AfterEach
    fun tearDown(robot: RemoteRobot) {
        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingTreeGrouping("directory", true)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `a rename staged with git mv keeps the file in its staging group`(robot: RemoteRobot) {
        robot.setStagingTreeGrouping("directory", false)
        robot.setStagingTreeGrouping("staging-groups", true)

        robot.gitMoveInFixture("README.md", "NOTES.md")

        robot.waitForAssignments(
            "src/Foo.kt" to "Feature A", "src/Qux.kt" to "Feature A",
            "src/util/Util.kt" to "Refactor", "README.md" to "Refactor", "NOTES.md" to "Refactor",
        )
        robot.waitForStagingRows(
            "Staged 4 files", "Bar.kt src", "Baz.kt src", "Foo.kt src", "NOTES.md - renamed from README.md ui-test-fixture",
            "Unstaged 5 files", "Feature A 1 file", "Qux.kt src", "Refactor 2 files", "NOTES.md ui-test-fixture", "Util.kt src/util",
            "Baz.kt src", "Fresh.kt src",
        )
        robot.saveReviewScreenshot("git-mv-staging-area")
    }

    @Test
    fun `a rename made with git mv while the changelists show is followed once the staging area is back`(robot: RemoteRobot) {
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()
        val tree = robot.changesTree()

        robot.gitMoveInFixture("README.md", "NOTES.md")
        waitFor(Duration.ofSeconds(30), Duration.ofMillis(100), "the changelist to list the rename") {
            tree.expandAll()
            tree.collectRows().any { it.startsWith("NOTES.md") }
        }
        assertTrue("NOTES.md" !in robot.stagingGroupAssignments()) { "a staging group changed while the changelists showed" }

        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()

        robot.waitForAssignments(
            "src/Foo.kt" to "Feature A", "src/Qux.kt" to "Feature A",
            "src/util/Util.kt" to "Refactor", "README.md" to "Refactor", "NOTES.md" to "Refactor",
        )
    }
}
