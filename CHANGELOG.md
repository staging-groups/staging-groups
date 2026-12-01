<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Staging Groups Changelog

## Unreleased

## 0.1.0 - 2026-12-01

### Added

- Staging groups: named groups for changed files in the Git staging area. With the staging area
  off, the Commit view's changelists show no staging groups and the plugin offers nothing; the
  groups are kept for when the staging area is on again.
- **Group By | Staging Groups** shows each group as a node under *Unstaged*, and *Staged* as one
  list: staged files already make the next commit, and keep their group for when they are
  unstaged. The setting **Show staging groups under Staged** shows the groups there too. Stage,
  unstage or roll back a whole group from its node. It is ticked by default, also after the plugin
  is installed or enabled without a restart; unticked, it stays off. *Unstaged* lists every group,
  empty ones too.
- **Staging Group** context menu in the staging area, the Project view and editor tabs: assign files to a group, move them to a new group, take files out of their group. A folder
  stands for the changed files under it.
- **Ctrl+Alt+Shift+F6** (**⌘⌥⇧F6** on macOS) opens the **Staging Group** menu as a popup for the
  selected files, or the file open in the editor.
- **New Staging Group…** in the staging area context menu creates an empty group, whatever is
  selected. **Rename Staging Group…** and **Delete Staging Group** show there on a
  group node, and take its keys: **F2** or **Shift+F6** renames the group, and **Delete** deletes
  the group rather than its files. Deleting a group leaves its files changed and ungrouped.
- A right-click below the last row of the staging area clears the selection, so the context menu
  acts on nothing there, as in file managers.
- **Settings | Version Control | Staging Groups**: rename, reorder and delete groups.
- Files keep their group when renamed, moved or deleted in the IDE, or renamed with `git mv`.
- **Remove Unchanged Files from Staging Groups**, and the optional setting **Remove committed files
  from staging groups**.
