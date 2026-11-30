package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.Keyboard
import com.intellij.remoterobot.utils.waitFor
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.awt.event.KeyEvent
import java.time.Duration

/**
 * With the staging area off, the Commit view shows changelists: staging groups stay out of sight and
 * come back unchanged when the staging area is switched on again.
 */
@ExtendWith(RemoteRobotExtension::class)
class ChangelistModeUiTest {

    @BeforeEach
    fun setUp(robot: RemoteRobot) {
        robot.resetFixtureRepo()
        robot.setStagingGroups(GROUPS)
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()
        // As a changelist tree grouped by staging group before the plugin kept to the staging area.
        robot.changesTree().runJs("component.getGroupingSupport().setGroupingKeys(java.util.Set.of('staging-groups'))", true)
    }

    @AfterEach
    fun tearDown(robot: RemoteRobot) {
        robot.setStagingAreaEnabled(false)
        robot.activateCommitToolWindow()
        robot.changesTree().runJs("component.getGroupingSupport().setGroupingKeys(java.util.Set.of('directory'))", true)
        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingTreeGrouping("directory", true)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `the changelists show no staging groups, and Group By offers none`(robot: RemoteRobot) {
        robot.waitForChangesRows(*PLAIN_ROWS)

        val entries = robot.viewOptionsEntries(screenshot = "changelist-view-options")

        assertTrue("Directory" in entries) { "no Directory in $entries" }
        assertFalse("Staging Groups" in entries) { "Group By offers Staging Groups in the changelists: $entries" }
    }

    @Test
    fun `no menu or shortcut offers staging groups`(robot: RemoteRobot) {
        robot.waitForChangesRows(*PLAIN_ROWS)
        val tree = robot.changesTree()
        tree.rightClickRow(tree.rowIndex("Foo.kt src"))
        val changelistItems = robot.contextMenuItems()
        robot.saveReviewScreenshot("changelist-menu")
        Keyboard(robot).escape()
        assertTrue("Move to Another Changelist…" in changelistItems) { "not the changelist menu: $changelistItems" }
        assertTrue(changelistItems.none { it in PLUGIN_ITEMS }) { "the changelist menu offers staging groups: $changelistItems" }

        tree.clickRow(tree.rowIndex("Foo.kt src"))
        Keyboard(robot).hotKey(KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_SHIFT, KeyEvent.VK_F6)
        val until = System.nanoTime() + Duration.ofSeconds(2).toNanos()
        while (System.nanoTime() < until) {
            assertFalse(robot.isStagingGroupPopupShowing()) { "the shortcut opened the Staging Group popup" }
        }

        val projectTree = robot.selectInProjectView("src/Foo.kt")
        projectTree.rightClickRow(projectTree.selectedRow())
        val projectItems = robot.contextMenuItems()
        Keyboard(robot).escape()
        assertTrue(projectItems.none { it in PLUGIN_ITEMS }) { "the Project view menu offers staging groups: $projectItems" }
    }

    @Test
    fun `switching the staging area back on shows the staging groups unchanged`(robot: RemoteRobot) {
        robot.waitForChangesRows(*PLAIN_ROWS)

        robot.setStagingAreaEnabled(true)
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("directory", false)
        robot.setStagingTreeGrouping("staging-groups", true)

        robot.waitForStagingRows(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "Feature A 1 file", "Qux.kt src", "Refactor 1 file", "Util.kt src/util",
            "Baz.kt src", "Fresh.kt src", "README.md ui-test-fixture",
        )
        assertEquals(mapOf("src/Foo.kt" to "Feature A", "src/Qux.kt" to "Feature A", "src/util/Util.kt" to "Refactor"), robot.stagingGroupAssignments())
    }

    private companion object {
        val GROUPS = linkedMapOf(
            "Feature A" to listOf("src/Foo.kt", "src/Qux.kt"),
            "Refactor" to listOf("src/util/Util.kt"),
        )

        val PLAIN_ROWS = arrayOf(
            "Changes 6 files", "Bar.kt src", "Baz.kt src", "Foo.kt src", "Qux.kt src", "README.md ui-test-fixture", "Util.kt src/util",
            "Unversioned Files 1 file", "Fresh.kt src",
        )

        /** Every top-level menu item the plugin adds. */
        val PLUGIN_ITEMS = setOf("Staging Group", "New Staging Group…", "Rename Staging Group…", "Delete Staging Group")
    }
}

/** Waits until the changelist tree, fully expanded, shows exactly [rows] as rendered, in that order. */
fun RemoteRobot.waitForChangesRows(vararg rows: String) {
    val expected = rows.toList()
    var actual = emptyList<String>()
    try {
        waitFor(Duration.ofSeconds(30), Duration.ofMillis(100), "the changelist tree to show $expected") {
            val tree = changesTree()
            tree.expandAll()
            actual = tree.collectRows()
            actual == expected
        }
    } catch (e: Exception) {
        throw AssertionError("expected rows $expected but the changelist tree showed $actual", e)
    }
}
