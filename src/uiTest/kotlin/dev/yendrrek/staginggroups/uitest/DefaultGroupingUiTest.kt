package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.waitFor
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Duration

/** **Group By | Staging Groups** is ticked the first time each Commit view tree shows, and only then. */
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
        robot.setDefaultGroupingApplied("changelists", "git-staging-area")
        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `the staging area groups by staging group the first time it shows, and an untick stays`(robot: RemoteRobot) {
        robot.setDefaultGroupingApplied("changelists")
        robot.activateCommitToolWindow()
        waitFor(Duration.ofSeconds(10), Duration.ofMillis(100), "the staging tree to group by staging group") {
            "staging-groups" in robot.stagingTreeGroupingKeys()
        }
        robot.saveReviewScreenshot("default-grouping-staging-area")

        robot.setStagingTreeGrouping("staging-groups", false)
        robot.hideCommitToolWindow()
        robot.activateCommitToolWindow()

        assertStaysOff { robot.stagingTreeGroupingKeys() }
    }

    @Test
    fun `the changelist tree groups by staging group the first time it shows, and an untick stays`(robot: RemoteRobot) {
        robot.setDefaultGroupingApplied("git-staging-area")
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()
        waitFor(Duration.ofSeconds(10), Duration.ofMillis(100), "the changelist tree to group by staging group") {
            "staging-groups" in robot.changesTreeGroupingKeys()
        }

        robot.changesTree().runJs("component.getGroupingSupport().set('staging-groups', false)", true)
        robot.setStagingAreaEnabled(true)
        robot.stagingTree()
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()

        assertStaysOff { robot.changesTreeGroupingKeys() }
    }

    /** Checks for two seconds that the grouping keys [keys] reads never include Staging Groups. */
    private fun assertStaysOff(keys: () -> Set<String>) {
        val until = System.nanoTime() + Duration.ofSeconds(2).toNanos()
        while (System.nanoTime() < until) {
            assertFalse("staging-groups" in keys()) { "Staging Groups was ticked again" }
        }
    }
}
