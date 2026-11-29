<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Staging Groups Changelog

## [Unreleased]

### Added

- Staging groups: named groups for changed files, in the Git staging area and in the Commit view's
  changelists.
- **Group By | Staging Groups** shows each group as a node under *Unstaged*, and *Staged* as one
  list: staged files already make the next commit, and keep their group for when they are
  unstaged. The setting **Show staging groups under Staged** shows the groups there too. Stage,
  unstage or roll back a whole group from its node. It is ticked the first time the staging area
  and the changelists show in a project; unticked, it stays off. *Unstaged*, or the active
  changelist, lists every group, empty ones too.
- **Staging Group** context menu in the Commit view, the staging area, the Project view and editor
  tabs: assign files to a group, move them to a new group, take files out of their group. A folder
  stands for the changed files under it.
- **Ctrl+Alt+Shift+F6** (**⌘⌥⇧F6** on macOS) opens the **Staging Group** menu as a popup for the
  selected files, or the file open in the editor.
- **New Staging Group…** in the Commit view and staging area context menus creates an empty group,
  whatever is selected. **Rename Staging Group…** and **Delete Staging Group** show there on a
  group node, and take its keys: **F2** or **Shift+F6** renames the group and **Delete** deletes it,
  where the platform would rename the enclosing changelist or delete the group's files. Deleting a
  group leaves its files changed and ungrouped.
- A right-click below the last row of the Commit view or the staging area clears the selection, so
  the context menu acts on nothing there, as in file managers.
- **Settings | Version Control | Staging Groups**: rename, reorder and delete groups.
- Files keep their group when renamed, moved or deleted in the IDE, or renamed with `git mv`.
- **Remove Unchanged Files from Staging Groups**, and the optional setting **Remove committed files
  from staging groups**.
