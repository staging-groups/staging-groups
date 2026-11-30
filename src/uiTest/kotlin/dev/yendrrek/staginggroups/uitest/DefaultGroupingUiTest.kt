package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.waitFor
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Duration

/** **Group By | Staging Groups** is ticked in the staging area until the user unticks it. */
@ExtendWith(RemoteRobotExtension::class)
class DefaultGroupingUiTest {

    @BeforeEach
    fun setUp(robot: RemoteRobot) {
        robot.resetFixtureRepo()
        robot.setStagingGroups(linkedMapOf("Feature A" to listOf("src/Foo.kt")))
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.hideCommitToolWindow()
    }

    @AfterEach
    fun tearDown(robot: RemoteRobot) {
        robot.setGroupByStagingGroups(false)
        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `the staging area groups by staging group when it shows, and an untick stays`(robot: RemoteRobot) {
        robot.setGroupByStagingGroups(true)
        robot.activateCommitToolWindow()
        waitForStagingGroupsGrouping(robot)
        robot.saveReviewScreenshot("default-grouping-staging-area")

        robot.chooseGroupBy("Staging Groups")
        robot.hideCommitToolWindow()
        robot.activateCommitToolWindow()

        assertStaysOff { robot.stagingTreeGroupingKeys() }
    }

    @Test
    fun `the changelists are never grouped by staging group, and the staging area is once switched on`(robot: RemoteRobot) {
        robot.setGroupByStagingGroups(true)
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()
        robot.changesTree()

        assertStaysOff { robot.changesTreeGroupingKeys() }

        robot.setStagingAreaEnabled(true)
        waitForStagingGroupsGrouping(robot)
    }

    private fun waitForStagingGroupsGrouping(robot: RemoteRobot) {
        waitFor(Duration.ofSeconds(10), Duration.ofMillis(100), "the staging tree to group by staging group") {
            "staging-groups" in robot.stagingTreeGroupingKeys()
        }
    }

    /** Checks for two seconds that the grouping keys [keys] reads never include Staging Groups. */
    private fun assertStaysOff(keys: () -> Set<String>) {
        val until = System.nanoTime() + Duration.ofSeconds(2).toNanos()
        while (System.nanoTime() < until) {
            assertFalse("staging-groups" in keys()) { "Staging Groups was ticked again" }
        }
    }
}
