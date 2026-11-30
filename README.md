# Staging Groups

IntelliJ Platform plugin that puts changed files into named staging groups, such as "Feature A" or
"Refactor", in the Git staging area.

Staging groups need the staging area: turn on **Enable staging area** in **Settings | Version
Control | Git**. While the Commit view shows changelists instead, staging groups are hidden and kept
as they are.

## Use

| To | Do |
|---|---|
| Assign files to a staging group | Select them in the staging area or the Project view, or open one in the editor, then press **Ctrl+Alt+Shift+F6** (**⌘⌥⇧F6** on macOS) and choose the group. The same choices are in the **Staging Group** context menu. |
| Show the groups | **Group By \| Staging Groups**, ticked by default. Each group is a node under *Unstaged*. |
| Stage, unstage or roll back a group | Select its node and use the usual action. |
| Create a group | Right-click in the staging area and choose **New Staging Group…** for an empty group, or **Staging Group \| Move to New Staging Group…** to move the selected files into it. |
| Rename or delete a group | Select its node and press the keys that rename a changelist, **F2** or **Shift+F6**, or **Delete** (**⌘⌫** on macOS). Or right-click it. Deleting a group leaves its files changed, outside any group. |
| Reorder groups, change clean-up after a commit | **Settings \| Version Control \| Staging Groups**. |

Change the shortcut in **Settings | Keymap**, under **Plugins | Staging Groups | Assign to Staging
Group…**.

## Limitations

### Files cannot be dragged onto a staging group

The platform owns drag and drop in the staging area, which accepts drops only on *Staged* and
*Unstaged*. The IntelliJ Platform offers no extension point to add a drop target to the tree, and the
tree holds a single drop handler that is private to the platform. Supporting drops on a group would mean replacing that handler through undocumented
internals, which any IDE update can break, taking the platform's own drag-to-stage with it. Use the
shortcut instead: it works on the same selection a drag would.

## Licence

[MIT](LICENSE)
