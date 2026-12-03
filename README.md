# Staging Groups

IntelliJ Platform plugin that sorts the changed files in the Git staging area into named staging
groups, such as "Feature A" or "Refactor", so you can stage, unstage, roll back and commit one piece
of work at a time.

## Before you start

| Requirement | Detail |
|---|---|
| IDE | Any IntelliJ-based IDE, version 2026.1 or later, with the bundled Git plugin enabled. |
| Staging area | Turn on **Enable staging area** in **Settings \| Version Control \| Git**. |

The staging area shows in the **Commit** tool window, or in the **Version Control** tool window,
depending on the IDE's layout. While the staging area is off and the Commit view shows changelists,
the plugin shows and offers nothing: no group nodes, menus or shortcut. Your groups are kept and
come back when you turn the staging area on again.

## See your groups

With **Group By | Staging Groups** ticked, each group is a node in the staging area tree:

```text
Staged  2 files
  Bar.kt
  Foo.kt
Unstaged  4 files
  Feature A  2 files
    Baz.kt
    Qux.kt
  Refactor  1 file
    Util.kt
  Fresh.kt
```

- A group node shows a folder icon, the group's name in bold and its file count. Hover over it to
  see the full name and count when the tool window is narrow.
- *Unstaged* lists every group, empty ones too, in the order set in the settings. Files in no group
  follow the groups.
- *Staged* lists its files plainly, as they already make the next commit. A staged file keeps its
  group and returns to it when you unstage it. Tick **Show staging groups under Staged** in the
  settings to show groups there too.
- Untracked and conflicted files in a group show under that group's node in their own section.
- Other groupings, such as **Directory** or **Repository**, nest inside each group.

**Group By | Staging Groups** is ticked by default. Untick it in the staging area's **Group By**
menu to see the files without groups; the IDE remembers the choice for the project. The option
appears only in the staging area, never in other changes trees.

## Assign files to a group

A file belongs to at most one group. Assigning it to a group moves it out of any other.

Open the **Staging Group** menu in one of these ways:

| Where | How |
|---|---|
| Staging area | Right-click the selected files and choose **Staging Group**. |
| Project view | Right-click the selected files or folders and choose **Staging Group**. |
| Editor tab | Right-click the tab and choose **Staging Group**. |
| Anywhere above, or in the editor | Press **Ctrl+Alt+Shift+F6** (**⌘⌥⇧F6** on macOS). The menu opens as a popup; type to filter it. |

What the menu acts on:

- **A file**: that file, including a deleted file listed in the staging area.
- **A folder** in the Project view: the changed files under it at that moment. Files added to the
  folder later are not assigned.
- **A node** in the staging area, such as a directory, section or group node: every file under it.
- **The file open in the editor**, with the shortcut.

You can assign a file that has no changes yet, from the Project view or an editor tab. It shows in
its group once you change it.

The **Staging Group** menu holds:

| Item | Does |
|---|---|
| A list of groups | Assigns the selection to that group. A group is ticked when every selected file is already in it. With no groups, the disabled item *No Staging Groups* shows instead. |
| **Move to New Staging Group…** | Asks for a name, then creates a group holding the selection. |
| **Remove from Staging Group** | Takes the selected files out of their groups. Enabled when any of them is in a group. |
| **Remove Unchanged Files from Staging Groups** | See [Keep groups tidy](#keep-groups-tidy). |
| **Manage Staging Groups…** | Opens **Settings \| Version Control \| Staging Groups**. |

## Create, rename, delete and reorder groups

| To | Do |
|---|---|
| Create an empty group | Right-click in the staging area and choose **New Staging Group…**. It creates an empty group whatever is selected. |
| Create a group with files in it | Choose **Staging Group \| Move to New Staging Group…** on the files. |
| Rename a group | Select its node and press **F2** or **Shift+F6**, the keys of **Edit Changelist…**, or right-click it and choose **Rename Staging Group…**. Select one group only. |
| Delete groups | Select their nodes and press **Delete** (**⌘⌫** on macOS), or right-click and choose **Delete Staging Group**. |
| Reorder groups | Use **Up** and **Down** in **Settings \| Version Control \| Staging Groups**. |

- Names are unique regardless of case, and surrounding spaces are trimmed. The name dialog reports a
  name already in use and keeps **OK** disabled while the name is blank or taken.
- Deleting a group never touches the files: they stay changed in the staging area, outside any
  group. Deleting a group that holds files asks for confirmation first; an empty group goes at once.
- On a group node, **F2**, **Shift+F6** and **Delete** act on the group. On any other row they keep
  their usual meaning.
- A right-click below the last row of the staging area clears the selection, so the context menu
  acts on nothing selected earlier. Use it to create a group without selecting anything.

## Stage, unstage, roll back and commit a group

Select a group node and use the staging area's usual actions: they act on every file in the group.
To commit one group, stage its node, then commit. With *Staged* shown plainly, a staged group's
files leave its node and return to it when unstaged.

## Keep groups tidy

### Renamed, moved and deleted files

| You | The group |
|---|---|
| Rename or move a file or folder in the IDE | Keeps the file at its new path. Until you commit, the old path's deletion stays in the group too. |
| Delete a file in the IDE | Keeps the file's deletion. |
| Rename a file with `git mv`, or any way that Git then lists as a rename | Gains the new path once the staging area lists the rename, unless the new path is already in a group. The old path keeps its group. Renames made while the changelists show are picked up when the staging area shows again. |

A file renamed outside the IDE that Git does not list as a rename shows as a deletion, which keeps
its group, and a new file in no group.

### Remove unchanged files

**Staging Group | Remove Unchanged Files from Staging Groups** takes every file the staging area no
longer lists out of its group, such as a file whose changes were committed or rolled back. It is
enabled only when a group holds such a file. This also removes files you assigned before changing
them.

### Clean up after each commit

Tick **Remove committed files from staging groups** in the settings. After each successful commit
from the staging area, every file the commit left without changes leaves its group. These keep
their group:

- A file the commit took only part of, such as one with unstaged changes as well.
- A file that had no changes before the commit, such as one assigned ahead of editing it.

A commit made while the changelists show changes no group.

## Settings

**Settings | Version Control | Staging Groups** is per project. Changes take effect on **OK** or
**Apply**.

| Setting | Default | Effect |
|---|---|---|
| **Remove committed files from staging groups** | Off | See [Clean up after each commit](#clean-up-after-each-commit). |
| **Show staging groups under Staged** | Off | Shows group nodes under *Staged* as well as *Unstaged*. |
| **Staging groups** table | | Lists every group in display order. Use **Add**, **Remove**, **Rename**, **Up** and **Down**, or double-click a group to rename it. Removing a group here asks no confirmation; its files become ungrouped on **Apply**. |

The note at the top links to **Settings | Version Control | Git**, where the staging area is turned
on.

## Keyboard shortcuts

| Keys | Where | Does |
|---|---|---|
| **Ctrl+Alt+Shift+F6** (**⌘⌥⇧F6** on macOS) | Staging area, Project view, editor | Opens the **Staging Group** menu for the selection or the open file. |
| **F2** or **Shift+F6** | Group node | Renames the group. |
| **Delete** (**⌘⌫** on macOS) | Group nodes | Deletes the groups. |

Change the first in **Settings | Keymap**, under **Plugins | Staging Groups | Assign to Staging
Group…**. Rename and delete follow the keys of **Edit Changelist…** and **Delete** in your keymap.

## Where groups are stored

Groups, assignments and settings belong to the project and are saved in its workspace file
(`.idea/workspace.xml`), which stays out of version control. They are not shared with other
people working on the repository. A project with several Git repositories has one set of groups
covering all of them.

## Limitations

### Files cannot be dragged onto a staging group

The platform owns drag and drop in the staging area, which accepts drops only on *Staged* and
*Unstaged*. The IntelliJ Platform offers no extension point to add a drop target to the tree, and
the tree holds a single drop handler that is private to the platform. Supporting drops on a group
would mean replacing that handler through undocumented internals, which any IDE update can break,
taking the platform's own drag-to-stage with it. Use **Ctrl+Alt+Shift+F6** instead: it works on the
same selection a drag would.

### Groups hide while nothing is unstaged

Staging all your changes hides the groups from *Unstaged*, empty ones included: the platform removes
the empty section, and the groups sit inside it. They stay saved in the settings and show again with
the next unstaged change. With **Show staging groups under Staged** ticked, groups holding staged
files still show under *Staged*.

### Re-enabling after a disable can need a restart

Disabling the plugin straight after using its context menu in the staging area can require an IDE
restart before the plugin can be enabled again.

## Licence

[MIT](LICENSE)
