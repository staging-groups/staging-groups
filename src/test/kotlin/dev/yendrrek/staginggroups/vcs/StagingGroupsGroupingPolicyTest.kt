package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.openapi.vcs.changes.ui.ChangeListRemoteState
import com.intellij.openapi.vcs.changes.ui.ChangesBrowserChangeListNode
import com.intellij.openapi.vcs.changes.ui.ChangesBrowserNode
import com.intellij.openapi.vcs.changes.ui.ChangesGroupingPolicyFactory
import com.intellij.openapi.vcs.changes.ui.ChangesGroupingSupport
import com.intellij.openapi.vcs.changes.ui.TreeModelBuilder
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.vcsUtil.VcsUtil
import dev.yendrrek.staginggroups.domain.GroupsCommands
import dev.yendrrek.staginggroups.domain.GroupsState
import dev.yendrrek.staginggroups.settings.SettingsState
import dev.yendrrek.staginggroups.settings.StagingGroupsSettings
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import git4idea.index.ui.NodeKind

/** The policy builds the expected tree through the platform's own grouping machinery. */
class StagingGroupsGroupingPolicyTest : BasePlatformTestCase() {

    override fun setUp() {
        super.setUp()
        // The light project is shared by every test class: start from empty state.
        StagingGroupsStore.getInstance(project).update { _ ->
            GroupsState()
                .let { GroupsCommands.create(it, "Refactor", id = "r") }
                .let { GroupsCommands.create(it, "Feature A", id = "a") }
                .let { GroupsCommands.assign(it, listOf("/p/src/Foo.kt", "/p/src/util/Bar.kt"), "a") }
                .let { GroupsCommands.assign(it, listOf("/p/src/util/Util.kt"), "r") }
        }
        StagingGroupsSettings.getInstance(project).update { SettingsState() }
    }

    override fun tearDown() {
        try {
            StagingGroupsSettings.getInstance(project).update { SettingsState() }
        } finally {
            super.tearDown()
        }
    }

    private val files = arrayOf("/p/src/Foo.kt", "/p/src/util/Bar.kt", "/p/src/util/Util.kt", "/p/README.md", "/p/src/Other.kt")

    fun `test groups come first in their own order and ungrouped files follow`() {
        assertEquals(
            """
            Unstaged
              Refactor
                /p/src/util/Util.kt
              Feature A
                /p/src/util/Bar.kt
                /p/src/Foo.kt
              /p/src/Other.kt
              /p/README.md
            """.trimIndent(),
            render(sectionTree(NodeKind.UNSTAGED, *files)),
        )
    }

    fun `test directory grouping nests inside each group`() {
        assertEquals(
            """
            Unstaged
              Refactor
                /p/src/util
                  Util.kt
              Feature A
                /p/src
                  util
                    Bar.kt
                  Foo.kt
              /p
                src
                  Other.kt
                README.md
            """.trimIndent(),
            render(sectionTree(NodeKind.UNSTAGED, *files, keys = arrayOf(StagingGroupsGroupingPolicy.KEY, ChangesGroupingSupport.DIRECTORY_GROUPING))),
        )
    }

    fun `test group nodes are typed, ordered and not counted as files`() {
        val section = sectionTree(NodeKind.UNSTAGED, *files).firstChild()
        val groupNodes = section.iterateNodeChildren().filter(StagingGroupNode::class.java).toList()

        assertEquals(listOf("Refactor", "Feature A"), groupNodes.map { it.group.name })
        assertFalse(groupNodes.first().isMeaningfulNode)
        assertEquals(5, section.fileCount)
    }

    fun `test Unstaged shows a group with no files there`() {
        StagingGroupsStore.getInstance(project).update { GroupsCommands.create(it, "Docs", id = "d") }

        assertEquals(
            """
            Unstaged
              Refactor
                /p/src/util/Util.kt
              Feature A
              Docs
              /p/README.md
            """.trimIndent(),
            render(sectionTree(NodeKind.UNSTAGED, "/p/src/util/Util.kt", "/p/README.md")),
        )
    }

    fun `test other sections show only groups with files`() {
        StagingGroupsStore.getInstance(project).update { GroupsCommands.create(it, "Docs", id = "d") }

        assertEquals(
            """
            Untracked
              Refactor
                /p/src/util/Util.kt
              /p/README.md
            """.trimIndent(),
            render(sectionTree(NodeKind.UNTRACKED, "/p/src/util/Util.kt", "/p/README.md")),
        )
    }

    fun `test Staged shows no groups`() {
        assertEquals(
            """
            Staged
              /p/README.md
              /p/src/util/Util.kt
            """.trimIndent(),
            render(sectionTree(NodeKind.STAGED, "/p/src/util/Util.kt", "/p/README.md")),
        )
    }

    fun `test Staged shows groups with files when the setting is on`() {
        StagingGroupsSettings.getInstance(project).update { it.copy(showGroupsUnderStaged = true) }

        assertEquals(
            """
            Staged
              Refactor
                /p/src/util/Util.kt
              /p/README.md
            """.trimIndent(),
            render(sectionTree(NodeKind.STAGED, "/p/src/util/Util.kt", "/p/README.md")),
        )
    }

    fun `test a changes tree outside the staging area shows no groups`() {
        val paths = files.map { VcsUtil.getFilePath(it, false) }
        val plain = TreeModelBuilder.buildFromFilePaths(project, grouping(StagingGroupsGroupingPolicy.KEY), paths).root as ChangesBrowserNode<*>
        assertEquals(files.sorted(), plain.iterateNodeChildren().map { it.text() }.toList().sorted())

        val active = ChangeListManager.getInstance(project).defaultChangeList
        val changelist = ChangesBrowserChangeListNode(project, active, ChangeListRemoteState())
        val builder = TreeModelBuilder(project, grouping(StagingGroupsGroupingPolicy.KEY))
        builder.insertSubtreeRoot(changelist)
        builder.setFilePaths(listOf(VcsUtil.getFilePath("/p/src/Foo.kt", false)), changelist)
        builder.build()
        assertEquals(listOf("/p/src/Foo.kt"), changelist.iterateNodeChildren().map { it.text() }.toList())
    }

    fun `test the toggle action uses the policy's key`() {
        assertEquals(StagingGroupsGroupingPolicy.KEY, ToggleStagingGroupsGroupingAction().groupingKey)
        assertNotNull(ChangesGroupingSupport.findFactory(StagingGroupsGroupingPolicy.KEY))
    }

    fun `test the toggle action hides in a changes tree outside the staging area`() {
        val action = ToggleStagingGroupsGroupingAction()
        val event = TestActionEvent.createTestEvent(
            action,
            SimpleDataContext.builder()
                .add(ChangesGroupingSupport.KEY, ChangesGroupingSupport(project, this, false))
                .build(),
        )

        action.update(event)

        assertFalse(event.presentation.isVisible)
    }

    private fun grouping(vararg keys: String): ChangesGroupingPolicyFactory {
        val support = ChangesGroupingSupport(project, this, false)
        support.setGroupingKeys(keys.toSet())
        return support.grouping
    }

    /** The tree of [paths] under one staging area section of [kind], grouped by [keys]. */
    private fun sectionTree(
        kind: NodeKind,
        vararg paths: String,
        keys: Array<String> = arrayOf(StagingGroupsGroupingPolicy.KEY),
    ): ChangesBrowserNode<*> {
        val builder = TreeModelBuilder(project, grouping(*keys))
        val section = SectionNode(kind)
        builder.insertSubtreeRoot(section)
        builder.setFilePaths(paths.map { VcsUtil.getFilePath(it, false) }, section)
        return builder.build().root as ChangesBrowserNode<*>
    }

    private fun ChangesBrowserNode<*>.firstChild(): ChangesBrowserNode<*> = getChildAt(0) as ChangesBrowserNode<*>

    private fun render(root: ChangesBrowserNode<*>): String = buildString {
        fun walk(node: ChangesBrowserNode<*>, depth: Int) {
            node.iterateNodeChildren().forEach { child ->
                appendLine("  ".repeat(depth) + child.text())
                walk(child, depth + 1)
            }
        }
        walk(root, 0)
    }.trimEnd()

    /** The node's text with `/` separators: a path node renders the system's own, `\` on Windows. */
    private fun ChangesBrowserNode<*>.text(): String = FileUtil.toSystemIndependentName(textPresentation)

    /** A staging area section, such as *Unstaged*, as the staging area's tree builds it: its kind is its user object. */
    private class SectionNode(private val kind: NodeKind) : ChangesBrowserNode<NodeKind>(kind) {
        override fun getTextPresentation(): String = kind.name.lowercase().replaceFirstChar(Char::uppercase)
    }
}
