package dev.yendrrek.staginggroups.vcs

import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ui.BaseChangesGroupingPolicy
import com.intellij.openapi.vcs.changes.ui.ChangesBrowserNode
import com.intellij.openapi.vcs.changes.ui.ChangesGroupingPolicyFactory
import com.intellij.openapi.vcs.changes.ui.StaticFilePath
import dev.yendrrek.staginggroups.domain.StagingGroup
import dev.yendrrek.staginggroups.settings.StagingGroupsSettings
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import git4idea.index.ui.NodeKind
import java.util.Collections
import java.util.IdentityHashMap
import javax.swing.tree.DefaultTreeModel

/**
 * Puts each assigned file in the staging area under its staging group's node, above any repository,
 * module or directory grouping. *Unstaged*, where new work lands, lists every group, so a group with
 * no files there still shows. *Staged* shows no groups unless **Show staging groups under Staged** is
 * on: its files already make the next commit. Any other changes tree, such as the changelists, shows
 * no groups.
 *
 * The platform creates one policy per section of each tree build, possibly off the EDT, so it reads
 * one snapshot of the groups and settings taken when it is created.
 */
class StagingGroupsGroupingPolicy(project: Project, private val model: DefaultTreeModel) : BaseChangesGroupingPolicy() {

    private val groups = StagingGroupsStore.getInstance(project).snapshot()

    private val showGroupsUnderStaged = StagingGroupsSettings.getInstance(project).snapshot().showGroupsUnderStaged

    /** The group nodes under each parent node, by group ID. */
    private val groupNodes = IdentityHashMap<ChangesBrowserNode<*>, MutableMap<String, StagingGroupNode>>()

    /** The Unstaged sections already given a node for every group. */
    private val checkedSections = Collections.newSetFromMap(IdentityHashMap<ChangesBrowserNode<*>, Boolean>())

    override fun getParentNodeFor(
        nodePath: StaticFilePath,
        node: ChangesBrowserNode<*>,
        subtreeRoot: ChangesBrowserNode<*>,
    ): ChangesBrowserNode<*>? {
        val nextParent = nextPolicy?.getParentNodeFor(nodePath, node, subtreeRoot)
        // The staging area's tree groups its files under a node per kind, such as Unstaged.
        val section = subtreeRoot.userObject as? NodeKind ?: return nextParent
        if (section == NodeKind.STAGED && !showGroupsUnderStaged) return nextParent
        val parent = nextParent ?: subtreeRoot
        if (parent === subtreeRoot && section == NodeKind.UNSTAGED && checkedSections.add(subtreeRoot)) {
            groups.groups.forEach { groupNode(it, parent) }
        }
        val group = groups.groupFor(nodePath.filePath.path) ?: return nextParent
        return groupNode(group, parent)
    }

    private fun groupNode(group: StagingGroup, parent: ChangesBrowserNode<*>): StagingGroupNode =
        groupNodes.getOrPut(parent, ::HashMap).getOrPut(group.id) {
            StagingGroupNode(group).also { groupNode ->
                groupNode.markAsHelperNode()
                model.insertNodeInto(groupNode, parent, parent.childCount)
                // Directory grouping below starts afresh in each group.
                markCachingRoot(groupNode)
            }
        }

    class Factory : ChangesGroupingPolicyFactory() {
        override fun createGroupingPolicy(project: Project, model: DefaultTreeModel) =
            StagingGroupsGroupingPolicy(project, model)
    }

    companion object {
        /** The key of this grouping in `changesGroupingPolicy` and in each view's saved grouping keys. */
        const val KEY = "staging-groups"
    }
}
