package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.KeyboardShortcut
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys
import com.intellij.openapi.actionSystem.Toggleable
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.keymap.ex.KeymapManagerEx
import com.intellij.openapi.ui.InputValidator
import com.intellij.openapi.ui.TestDialog
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.openapi.ui.TestInputDialog
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.treeStructure.Tree
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.domain.GroupsState
import dev.yendrrek.staginggroups.domain.SelectedPath
import dev.yendrrek.staginggroups.git.ChangedPaths
import dev.yendrrek.staginggroups.git.FakeStagingArea
import dev.yendrrek.staginggroups.state.StagingGroupsListener
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import dev.yendrrek.staginggroups.vcs.StagingGroupNode
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import javax.swing.KeyStroke
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

/**
 * The **Staging Group** menu acting on a selection in the staging area, and on files and folders
 * selected elsewhere, such as in the Project view.
 */
class StagingGroupActionsTest : BasePlatformTestCase() {

    private val foo = "/project/src/Foo.kt"
    private val bar = "/project/src/Bar.kt"

    private val store get() = StagingGroupsStore.getInstance(project)

    private lateinit var stagingArea: FakeStagingArea

    override fun setUp() {
        super.setUp()
        stagingArea = FakeStagingArea.install(project, testRootDisposable)
        // The light project is shared by every test class: start from two empty groups.
        store.update {
            val withA = GroupsCommands.create(GroupsState(), "Feature A", "a")
            GroupsCommands.create(withA, "auth_flow", "r")
        }
    }

    override fun tearDown() {
        try {
            TestDialogManager.setTestInputDialog(TestInputDialog.DEFAULT)
            TestDialogManager.setTestDialog(TestDialog.DEFAULT)
            store.update { GroupsState() }
        } finally {
            super.tearDown()
        }
    }

    fun `test menu is hidden without a selection and shown with one`() {
        val menu = action("StagingGroups.Assign")

        assertFalse(updated(menu, selecting()).presentation.isVisible)
        assertTrue(updated(menu, selecting(foo)).presentation.isVisible)
    }

    fun `test while the changelists show instead of the staging area, every staging group action hides`() {
        store.update { GroupsCommands.assign(it, listOf(foo), "a") }
        val onFile = selecting(foo)
        val onGroupNode = onGroupNodes("a")
        stagingArea.shown = false

        for (id in listOf("StagingGroups.Assign", "StagingGroups.ShowMenu", "StagingGroups.Assign.NewGroup", "StagingGroups.Remove", "StagingGroups.RemoveUnchanged", "StagingGroups.NewGroup")) {
            assertFalse(id, updated(action(id), onFile).presentation.isVisible)
        }
        assertFalse(updated(assignAction("a"), onFile).presentation.isVisible)
        assertFalse(updated(action("StagingGroups.RenameGroup"), onGroupNode).presentation.isVisible)
        assertFalse(updated(action("StagingGroups.DeleteGroup"), onGroupNode).presentation.isVisible)
    }

    fun `test a file selected outside the staging area, such as in the Project view, hides the menu while the changelists show`() {
        val root = createTempDirectory("staging-groups-test")
        try {
            val path = root.resolve("Foo.kt").also { it.writeText("") }
            val file = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)!!
            val event = TestActionEvent.createTestEvent(
                SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, project)
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, arrayOf(file))
                    .build(),
            )
            val menu = action("StagingGroups.Assign")
            assertTrue(updated(menu, event).presentation.isVisible)

            stagingArea.shown = false

            assertFalse(updated(menu, event).presentation.isVisible)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    fun `test menu lists every group by its literal name, then New, Remove, Remove Unchanged and Manage`() {
        val menu = action("StagingGroups.Assign") as StagingGroupMenu
        val choices = action("StagingGroups.Assign.Choices") as StagingGroupChoices
        val event = selecting(foo)

        val names = choices.getChildren(event).map { updated(it, event).presentation.text }

        assertEquals(listOf("Feature A", "auth_flow"), names)
        assertEquals(
            listOf("StagingGroups.Assign.Choices", null, "StagingGroups.Assign.NewGroup", "StagingGroups.Remove", null, "StagingGroups.RemoveUnchanged", "StagingGroups.Manage"),
            menu.getChildren(event).map { ActionManager.getInstance().getId(it) },
        )
    }

    fun `test menu says there are no staging groups, disabled, until one exists`() {
        store.update { GroupsState() }
        val choices = action("StagingGroups.Assign.Choices") as StagingGroupChoices
        val event = selecting(foo)

        val entries = choices.getChildren(event).map { updated(it, event).presentation }

        assertEquals(listOf("No Staging Groups"), entries.map { it.text })
        assertTrue(entries.single().isVisible)
        assertFalse(entries.single().isEnabled)
    }

    fun `test the menu's shortcut action is enabled only with a selection`() {
        val showMenu = action("StagingGroups.ShowMenu")

        assertFalse(updated(showMenu, selecting()).presentation.isEnabledAndVisible)
        assertTrue(updated(showMenu, selecting(foo)).presentation.isEnabledAndVisible)
    }

    fun `test the menu's shortcut is Ctrl+Alt+Shift+F6, Cmd+Opt+Shift+F6 on macOS, and no bundled keymap binds it to anything else`() {
        val keymaps = KeymapManagerEx.getInstanceEx()
        for ((keymapName, keystroke) in listOf("\$default" to "control alt shift F6", "Mac OS X 10.5+" to "meta alt shift F6")) {
            val keymap = keymaps.getKeymap(keymapName) ?: error("no keymap $keymapName")
            assertEquals(keymapName, listOf(KeyboardShortcut(KeyStroke.getKeyStroke(keystroke), null)), keymap.getShortcuts("StagingGroups.ShowMenu").toList())
        }
        for (keymap in keymaps.allKeymaps) {
            val shortcuts = keymap.getShortcuts("StagingGroups.ShowMenu")
            assertTrue(keymap.name, shortcuts.isNotEmpty())
            shortcuts.forEach { assertEquals(keymap.name, listOf("StagingGroups.ShowMenu"), keymap.getActionIdList(it)) }
        }
    }

    fun `test the submenu's new staging group says it moves the selected files`() {
        assertEquals("Move to New Staging Group…", updated(action("StagingGroups.Assign.NewGroup"), selecting(foo)).presentation.text)
    }

    fun `test rename and delete staging group take the keys of renaming a changelist and of Delete`() {
        val keymap = KeymapManagerEx.getInstanceEx().getKeymap("\$default") ?: error("no default keymap")

        assertEquals(keymap.getShortcuts("ChangesView.Rename").toList(), keymap.getShortcuts("StagingGroups.RenameGroup").toList())
        assertEquals(keymap.getShortcuts("\$Delete").toList(), keymap.getShortcuts("StagingGroups.DeleteGroup").toList())
        assertTrue(keymap.getShortcuts("StagingGroups.RenameGroup").isNotEmpty())
        assertTrue(keymap.getShortcuts("StagingGroups.DeleteGroup").isNotEmpty())
    }

    fun `test rename and delete staging group come before the platform's actions on the same keys`() {
        val rename = action("StagingGroups.RenameGroup")
        val delete = action("StagingGroups.DeleteGroup")
        val platform = listOf(action("ChangesView.Rename"), action("\$Delete"))

        val promoted = StagingGroupActionPromoter().promote(platform + listOf(rename, delete), SimpleDataContext.getProjectContext(project))

        assertEquals(listOf(rename, delete), promoted)
    }

    fun `test assigning moves every selected file, counting a file listed twice once, and ticks the group`() {
        store.update { GroupsCommands.assign(it, listOf(bar), "r") }
        val featureA = assignAction("a")

        // A file both staged and unstaged appears twice in the staging tree's selection.
        featureA.actionPerformed(selecting(foo, bar, foo))

        assertEquals(mapOf(foo to "a", bar to "a"), store.state.assignments)
        assertTrue(Toggleable.isSelected(updated(featureA, selecting(foo, bar)).presentation))
        assertFalse(Toggleable.isSelected(updated(assignAction("r"), selecting(foo, bar)).presentation))
    }

    fun `test a group is ticked only when every selected file is in it`() {
        store.update { GroupsCommands.assign(it, listOf(foo), "a") }

        assertTrue(Toggleable.isSelected(updated(assignAction("a"), selecting(foo)).presentation))
        assertFalse(Toggleable.isSelected(updated(assignAction("a"), selecting(foo, bar)).presentation))
    }

    fun `test remove is enabled only when a selected file is in a group, and removes just those`() {
        val remove = action("StagingGroups.Remove")
        assertFalse(updated(remove, selecting(foo)).presentation.isEnabled)

        store.update { GroupsCommands.assign(it, listOf(foo, bar), "a") }
        assertTrue(updated(remove, selecting(foo)).presentation.isEnabled)

        remove.actionPerformed(selecting(foo))
        assertEquals(mapOf(bar to "a"), store.state.assignments)
    }

    fun `test new staging group from the submenu creates the group with the selected files in one change`() {
        var announced = 0
        project.messageBus.connect(testRootDisposable).subscribe(
            StagingGroupsListener.TOPIC,
            object : StagingGroupsListener {
                override fun groupsChanged() {
                    announced++
                }
            },
        )
        answerNameDialog("  Docs  ")

        action("StagingGroups.Assign.NewGroup").actionPerformed(selecting(foo, bar))

        val docs = store.snapshot().groups.last()
        assertEquals("Docs", docs.name)
        assertEquals(2, docs.order)
        assertEquals(setOf(foo, bar), store.snapshot().pathsIn(docs.id))
        assertEquals(1, announced)
    }

    fun `test new staging group outside the submenu always shows and creates an empty group, leaving selected files alone`() {
        val newGroup = action("StagingGroups.NewGroup")
        assertTrue(updated(newGroup, selecting()).presentation.isEnabledAndVisible)
        assertTrue(updated(newGroup, selecting(foo)).presentation.isEnabledAndVisible)
        answerNameDialog("Docs")

        newGroup.actionPerformed(selecting(foo))

        assertEquals(listOf("Feature A", "auth_flow", "Docs"), store.snapshot().groups.map { it.name })
        assertTrue(store.state.assignments.isEmpty())
    }

    fun `test cancelling new staging group changes nothing`() {
        answerNameDialog(null)

        action("StagingGroups.Assign.NewGroup").actionPerformed(selecting(foo))

        assertEquals(2, store.snapshot().groups.size)
        assertTrue(store.state.assignments.isEmpty())
    }

    fun `test name validator rejects blank and duplicate names, reporting only duplicates by their existing spelling`() {
        val validator = NameValidator { store.state }

        assertFalse(validator.checkInput("   "))
        assertNull(validator.getErrorText("   "))
        assertFalse(validator.checkInput(" feature a "))
        assertEquals("A staging group named 'Feature A' already exists", validator.getErrorText(" feature a "))
        assertTrue(validator.checkInput("Feature B"))
        assertNull(validator.getErrorText("Feature B"))
    }

    fun `test a folder selected outside the staging area stands for the changed files under it`() {
        val root = createTempDirectory("staging-groups-test")
        try {
            val folder = root.resolve("src").createDirectories()
            folder.resolve("Changed.kt").writeText("")
            folder.resolve("Unchanged.kt").writeText("")
            val folderFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(folder)!!
            val changed = "${folderFile.path}/Changed.kt"
            stagingArea.changed = ChangedPaths(setOf(changed, "${folderFile.path}gen/Elsewhere.kt"), emptySet(), isLoaded = true)
            val event = TestActionEvent.createTestEvent(
                SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, project)
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, arrayOf(folderFile))
                    .build(),
            )

            assignAction("a").actionPerformed(event)

            assertEquals(mapOf(changed to "a"), store.state.assignments)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    fun `test remove unchanged files keeps only files the staging area lists`() {
        val unchanged = "/project/src/Committed.kt"
        store.update { GroupsCommands.assign(GroupsCommands.assign(it, listOf(foo, unchanged), "a"), listOf(bar), "r") }
        stagingArea.changed = ChangedPaths(setOf(foo, bar, "/project/src/Ungrouped.kt"), emptySet(), isLoaded = true)
        val removeUnchanged = action("StagingGroups.RemoveUnchanged")
        assertTrue(updated(removeUnchanged, selecting(foo)).presentation.isEnabled)

        removeUnchanged.actionPerformed(selecting(foo))
        PlatformTestUtil.waitWithEventsDispatching("the unchanged file to leave its group", { unchanged !in store.state.assignments }, 10)

        assertEquals(mapOf(foo to "a", bar to "r"), store.state.assignments)
        assertEquals(listOf("Feature A", "auth_flow"), store.snapshot().groups.map { it.name })
        assertFalse(updated(removeUnchanged, selecting(foo)).presentation.isEnabled)
    }

    fun `test remove unchanged files is disabled and removes nothing until the staging area has loaded`() {
        store.update { GroupsCommands.assign(it, listOf(foo, bar), "a") }
        stagingArea.changed = ChangedPaths(emptySet(), emptySet(), isLoaded = false)
        val removeUnchanged = action("StagingGroups.RemoveUnchanged")

        assertFalse(updated(removeUnchanged, selecting(foo)).presentation.isEnabled)
        removeUnchanged.actionPerformed(selecting(foo))
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()

        assertEquals(mapOf(foo to "a", bar to "a"), store.state.assignments)
    }

    fun `test rename and delete show only on staging group nodes, and rename needs exactly one group`() {
        val rename = action("StagingGroups.RenameGroup")
        val delete = action("StagingGroups.DeleteGroup")

        assertFalse(updated(rename, selecting(foo)).presentation.isVisible)
        assertFalse(updated(delete, selecting(foo)).presentation.isVisible)
        assertTrue(updated(rename, onGroupNodes("a")).presentation.isEnabledAndVisible)
        assertEquals("Delete Staging Group", updated(delete, onGroupNodes("a")).presentation.text)

        // The same group under Staged and under Unstaged counts once.
        assertTrue(updated(rename, onGroupNodes("a", "a")).presentation.isEnabled)
        val twoGroups = onGroupNodes("a", "r")
        assertTrue(updated(rename, twoGroups).presentation.isVisible)
        assertFalse(updated(rename, twoGroups).presentation.isEnabled)
        assertEquals("Delete Staging Groups", updated(delete, twoGroups).presentation.text)
    }

    fun `test rename renames the selected group, keeping its files`() {
        store.update { GroupsCommands.assign(it, listOf(foo), "a") }
        answerNameDialog("  Feature B ")

        action("StagingGroups.RenameGroup").actionPerformed(onGroupNodes("a"))

        assertEquals(listOf("Feature B", "auth_flow"), store.snapshot().groups.map { it.name })
        assertEquals(mapOf(foo to "a"), store.state.assignments)
    }

    fun `test deleting an empty group asks nothing`() {
        // The default test dialog fails the test if shown.
        action("StagingGroups.DeleteGroup").actionPerformed(onGroupNodes("r"))

        assertEquals(listOf("Feature A"), store.snapshot().groups.map { it.name })
    }

    fun `test deleting a group holding files asks first, then leaves the files ungrouped`() {
        store.update { GroupsCommands.assign(GroupsCommands.assign(it, listOf(foo), "a"), listOf(bar), "r") }
        val delete = action("StagingGroups.DeleteGroup")

        TestDialogManager.setTestDialog(TestDialog.NO)
        delete.actionPerformed(onGroupNodes("a"))
        assertEquals(listOf("Feature A", "auth_flow"), store.snapshot().groups.map { it.name })

        TestDialogManager.setTestDialog(TestDialog.OK)
        delete.actionPerformed(onGroupNodes("a"))
        assertEquals(listOf("auth_flow"), store.snapshot().groups.map { it.name })
        assertEquals(0, store.snapshot().groups.single().order)
        assertEquals(mapOf(bar to "r"), store.state.assignments)
    }

    private fun action(id: String): AnAction = ActionManager.getInstance().getAction(id)

    /** An event from a changes tree with the nodes of the groups [groupIds] selected, a node per ID. */
    private fun onGroupNodes(vararg groupIds: String): AnActionEvent {
        val root = DefaultMutableTreeNode()
        val nodes = groupIds.map { id -> StagingGroupNode(store.snapshot().group(id)!!).also(root::add) }
        val tree = Tree(DefaultTreeModel(root))
        tree.selectionPaths = nodes.map { TreePath(arrayOf(root, it)) }.toTypedArray()
        return TestActionEvent.createTestEvent(
            SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, project)
                .add(PlatformCoreDataKeys.CONTEXT_COMPONENT, tree)
                .build(),
        )
    }

    private fun assignAction(groupId: String) = AssignToStagingGroupAction(groupId)

    /** An event from the staging area with [paths] selected. */
    private fun selecting(vararg paths: String): AnActionEvent {
        stagingArea.selection = paths.map { SelectedPath(it, isDirectory = false) }
        return TestActionEvent.createTestEvent(SimpleDataContext.getProjectContext(project))
    }

    private fun updated(action: AnAction, event: AnActionEvent): AnActionEvent {
        val fresh = TestActionEvent.createTestEvent(action, event.dataContext)
        action.update(fresh)
        return fresh
    }

    /** Answers the next input dialogs with [name], validated as the real dialog would; `null` cancels. */
    private fun answerNameDialog(name: String?) {
        TestDialogManager.setTestInputDialog(
            object : TestInputDialog {
                override fun show(message: String): String? = show(message, null)

                override fun show(message: String, validator: InputValidator?): String? =
                    name?.takeIf { validator == null || validator.canClose(it) }
            },
        )
    }
}
