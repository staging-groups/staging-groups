package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.fixtures.CommonContainerFixture
import com.intellij.remoterobot.fixtures.ComponentFixture
import com.intellij.remoterobot.search.locators.byXpath
import com.intellij.remoterobot.utils.Keyboard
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
 * The staging tree's top-level staging group actions: **New Staging Group…**, and on a group node
 * **Rename Staging Group…** and **Delete Staging Group**.
 */
@ExtendWith(RemoteRobotExtension::class)
class StagingGroupActionsUiTest {

    @BeforeEach
    fun setUp(robot: RemoteRobot) {
        robot.resetFixtureRepo()
        robot.setStagingGroups(linkedMapOf("backend" to emptyList(), "Feature A" to listOf("src/Foo.kt", "src/Baz.kt", "src/Qux.kt")))
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("directory", false)
        robot.setStagingTreeGrouping("staging-groups", true)
        robot.waitForStagingRows(*INITIAL_ROWS)
    }

    @AfterEach
    fun tearDown(robot: RemoteRobot) {
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingTreeGrouping("directory", true)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `a right-click below the rows clears the selection, and New Staging Group there creates an empty group`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.clickRow(tree.rowIndex("Bar.kt src"))
        tree.rightClickBelowRows()

        val items = robot.contextMenuItems()
        assertEquals(0, tree.callJs<Int>("component.getSelectionCount()", true))
        assertTrue("New Staging Group…" in items) { "no New Staging Group… in $items" }
        assertFalse("Staging Group" in items) { "Staging Group submenu in $items" }
        robot.chooseFromContextMenu("New Staging Group…", screenshot = "new-staging-group-top-level")
        robot.find(ComponentFixture::class.java, byXpath("//div[@class='MyDialog' and @title='New Staging Group']//div[@class='JTextField']"), Duration.ofSeconds(10))
        Keyboard(robot).enterText("Docs")
        Keyboard(robot).enter()

        robot.waitForStagingRows(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "backend", "Feature A 2 files", "Baz.kt src", "Qux.kt src", "Docs",
            "Fresh.kt src", "README.md ui-test-fixture", "Util.kt src/util",
        )
        assertEquals(listOf("backend", "Feature A", "Docs"), robot.stagingGroupList())
        assertEquals(
            mapOf("src/Baz.kt" to "Feature A", "src/Foo.kt" to "Feature A", "src/Qux.kt" to "Feature A"),
            robot.stagingGroupAssignments(),
        )
    }

    @Test
    fun `on a file, New Staging Group creates an empty group and leaves the file where it is`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Baz.kt src", occurrence = 1))

        val items = robot.contextMenuItems()
        assertTrue("Staging Group" in items) { "no Staging Group submenu in $items" }
        robot.chooseFromContextMenu("New Staging Group…", screenshot = "file-menu")
        robot.find(ComponentFixture::class.java, byXpath("//div[@class='MyDialog' and @title='New Staging Group']//div[@class='JTextField']"), Duration.ofSeconds(10))
        Keyboard(robot).enterText("Docs")
        Keyboard(robot).enter()

        robot.waitForStagingRows(*ROWS_WITH_EMPTY_DOCS)
        assertEquals(listOf("backend", "Feature A", "Docs"), robot.stagingGroupList())
        assertEquals("Feature A", robot.stagingGroupAssignments()["src/Baz.kt"])
    }

    @Test
    fun `on a group node, New Staging Group creates an empty group and moves none of its files`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Feature A 2 files"))
        robot.chooseFromContextMenu("New Staging Group…")
        robot.find(ComponentFixture::class.java, byXpath("//div[@class='MyDialog' and @title='New Staging Group']//div[@class='JTextField']"), Duration.ofSeconds(10))
        Keyboard(robot).enterText("Docs")
        Keyboard(robot).enter()

        robot.waitForStagingRows(*ROWS_WITH_EMPTY_DOCS)
        assertEquals(
            mapOf("src/Baz.kt" to "Feature A", "src/Foo.kt" to "Feature A", "src/Qux.kt" to "Feature A"),
            robot.stagingGroupAssignments(),
        )
    }

    @Test
    fun `Shift+F6 on a group node renames the group`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.clickRow(tree.rowIndex("Feature A 2 files"))
        Keyboard(robot).hotKey(KeyEvent.VK_SHIFT, KeyEvent.VK_F6)
        val dialog = robot.find(CommonContainerFixture::class.java, byXpath("//div[@class='MyDialog' and @title='Rename Staging Group']"), Duration.ofSeconds(10))
        Keyboard(robot).selectAll()
        Keyboard(robot).enterText("Feature B")
        dialog.button("OK").click()

        robot.waitForStagingRows(*INITIAL_ROWS.map { if (it == "Feature A 2 files") "Feature B 2 files" else it }.toTypedArray())
        assertEquals(listOf("backend", "Feature B"), robot.stagingGroupList())
    }

    @Test
    fun `Delete on a group node deletes the group, keeping its files on disk`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.clickRow(tree.rowIndex("Feature A 2 files"))
        Keyboard(robot).key(KeyEvent.VK_DELETE)
        val dialog = robot.find(CommonContainerFixture::class.java, byXpath("//div[@title='Delete Staging Group']"), Duration.ofSeconds(10))
        dialog.button("Delete").click()

        robot.waitForStagingRows(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "backend", "Baz.kt src", "Fresh.kt src", "Qux.kt src", "README.md ui-test-fixture", "Util.kt src/util",
        )
        assertEquals(listOf("backend"), robot.stagingGroupList())
        assertTrue(fixtureRepo.resolve("src/Baz.kt").exists() && fixtureRepo.resolve("src/Qux.kt").exists()) { "Delete removed the group's files" }
    }

    @Test
    fun `deleting an empty group from its node removes it at once`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("backend"))
        robot.chooseFromContextMenu("Delete Staging Group", screenshot = "empty-group-node-menu")

        robot.waitForStagingRows(*INITIAL_ROWS.filter { it != "backend" }.toTypedArray())
        assertEquals(listOf("Feature A"), robot.stagingGroupList())
    }

    @Test
    fun `deleting a group holding files asks first, then leaves its files ungrouped`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Feature A 2 files"))
        robot.chooseFromContextMenu("Delete Staging Group")
        val dialog = robot.find(CommonContainerFixture::class.java, byXpath("//div[@title='Delete Staging Group']"), Duration.ofSeconds(10))
        robot.saveReviewScreenshot("delete-staging-group-dialog")
        dialog.button("Delete").click()

        robot.waitForStagingRows(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "backend", "Baz.kt src", "Fresh.kt src", "Qux.kt src", "README.md ui-test-fixture", "Util.kt src/util",
        )
        assertEquals(listOf("backend"), robot.stagingGroupList())
        assertEquals(emptyMap<String, String>(), robot.stagingGroupAssignments())
    }

    @Test
    fun `renaming a group from its node keeps its files`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Feature A 2 files"))
        robot.chooseFromContextMenu("Rename Staging Group…", screenshot = "group-node-menu")
        val dialog = robot.find(CommonContainerFixture::class.java, byXpath("//div[@class='MyDialog' and @title='Rename Staging Group']"), Duration.ofSeconds(10))
        Keyboard(robot).selectAll()
        Keyboard(robot).enterText("Feature B")
        dialog.button("OK").click()

        robot.waitForStagingRows(*INITIAL_ROWS.map { if (it == "Feature A 2 files") "Feature B 2 files" else it }.toTypedArray())
        assertEquals(listOf("backend", "Feature B"), robot.stagingGroupList())
    }

    private companion object {
        val INITIAL_ROWS = arrayOf(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "backend", "Feature A 2 files", "Baz.kt src", "Qux.kt src",
            "Fresh.kt src", "README.md ui-test-fixture", "Util.kt src/util",
        )

        /** [INITIAL_ROWS] with a new empty group "Docs", shown after the other groups. */
        val ROWS_WITH_EMPTY_DOCS = arrayOf(
            "Staged 3 files", "Bar.kt src", "Baz.kt src", "Foo.kt src",
            "Unstaged 5 files", "backend", "Feature A 2 files", "Baz.kt src", "Qux.kt src", "Docs",
            "Fresh.kt src", "README.md ui-test-fixture", "Util.kt src/util",
        )
    }
}
