package dev.yendrrek.staginggroups.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys
import dev.yendrrek.staginggroups.domain.StagingGroup
import dev.yendrrek.staginggroups.state.StagingGroupsStore
import dev.yendrrek.staginggroups.vcs.StagingGroupNode
import javax.swing.JTree

/**
 * The staging groups whose nodes are selected in the changes tree the event comes from, each once
 * and in display order, as they are now. Empty outside a changes tree, or while the staging area is
 * not shown.
 *
 * Reads the tree's selection, so call it on the EDT. Changes trees publish no data key for a
 * selected group node.
 */
internal fun AnActionEvent.selectedStagingGroups(): List<StagingGroup> {
    val project = stagingAreaProject() ?: return emptyList()
    val tree = getData(PlatformCoreDataKeys.CONTEXT_COMPONENT) as? JTree ?: return emptyList()
    val ids = tree.selectionPaths.orEmpty().mapNotNullTo(HashSet()) { (it.lastPathComponent as? StagingGroupNode)?.group?.id }
    if (ids.isEmpty()) return emptyList()
    // A group may have been renamed or deleted since the tree was built.
    return StagingGroupsStore.getInstance(project).snapshot().groups.filter { it.id in ids }
}
