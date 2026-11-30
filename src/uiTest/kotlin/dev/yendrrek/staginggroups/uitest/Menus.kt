package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.fixtures.ComponentFixture
import com.intellij.remoterobot.fixtures.JTreeFixture
import com.intellij.remoterobot.search.locators.byXpath
import com.intellij.remoterobot.utils.Keyboard
import com.intellij.remoterobot.utils.waitFor
import java.awt.Point
import java.awt.event.KeyEvent
import java.time.Duration

/**
 * In the open context menu, opens the **Staging Group** submenu and clicks [item]. Saves a review
 * screenshot named [screenshot] while the submenu is open, when given.
 */
fun RemoteRobot.chooseFromStagingGroupMenu(item: String, screenshot: String? = null) {
    showingComponent("//div[@class='ActionMenu' and @text='Staging Group']").click()
    // Only the submenu's item: a top-level item can share its text, and menus keep hidden copies.
    val menuItem = showingComponent(
        "//div[@class='ActionMenuItem' and @text='$item']",
        "component.getParent().getInvoker() instanceof javax.swing.JMenu" +
            " && String(component.getParent().getInvoker().getText()) == 'Staging Group'",
    )
    if (screenshot != null) saveReviewScreenshot(screenshot)
    menuItem.click()
}

/**
 * Presses Ctrl+Alt+Shift+F6, the **Staging Group** popup's shortcut, and chooses [item] there by
 * typing it, as a list popup ignores the robot's clicks. Saves a review screenshot named
 * [screenshot] while the popup is open, when given.
 */
fun RemoteRobot.chooseFromStagingGroupPopup(item: String, screenshot: String? = null) {
    Keyboard(this).hotKey(KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_SHIFT, KeyEvent.VK_F6)
    showingComponent(STAGING_GROUP_POPUP_LIST)
    if (screenshot != null) saveReviewScreenshot(screenshot)
    Keyboard(this).enterText(item)
    Keyboard(this).enter()
    waitFor(Duration.ofSeconds(5), Duration.ofMillis(100), "the Staging Group popup to close") { !isStagingGroupPopupShowing() }
}

/** Whether the **Staging Group** popup is open. */
fun RemoteRobot.isStagingGroupPopupShowing(): Boolean =
    findAll(ComponentFixture::class.java, byXpath(STAGING_GROUP_POPUP_LIST)).any { it.callJs("component.isShowing()", true) }

/** The list of the open popup titled **Staging Group**. */
private const val STAGING_GROUP_POPUP_LIST =
    "//div[@class='HeavyWeightWindow' and .//div[@visible_text='Staging Group']]//div[@class='MyList']"

/**
 * In the open context menu, clicks the top-level [item]. Saves a review screenshot named
 * [screenshot] while the menu is open, when given.
 */
fun RemoteRobot.chooseFromContextMenu(item: String, screenshot: String? = null) {
    val menuItem = showingComponent("//div[@class='ActionMenuItem' and @text='$item']")
    if (screenshot != null) saveReviewScreenshot(screenshot)
    menuItem.click()
}

/** The texts of the open context menu's visible top-level items, in order, without its submenus'. */
fun RemoteRobot.contextMenuItems(): List<String> =
    showingComponent(
        "//div[@class='ActionMenuItem' or @class='ActionMenu']",
        "!(component.getParent().getInvoker() instanceof javax.swing.JMenu)",
    ).callJs<String>(
        """
        var items = component.getParent().getComponents()
        var texts = []
        for (var i = 0; i < items.length; i++) {
            if (items[i].isVisible() && items[i] instanceof javax.swing.AbstractButton) texts.push('' + items[i].getText())
        }
        '' + texts.join('\n')
        """,
        true,
    ).lines()

/**
 * A component matching [xpath] that is on screen and for which the JavaScript [condition] on
 * `component` holds. Menus hold more than one component per item, some hidden, so a plain find is
 * ambiguous.
 */
internal fun RemoteRobot.showingComponent(xpath: String, condition: String = "true"): ComponentFixture {
    var showing: ComponentFixture? = null
    var states = emptyList<Boolean>()
    try {
        waitFor(Duration.ofSeconds(10), Duration.ofMillis(100), "a showing component at $xpath") {
            val found = findAll(ComponentFixture::class.java, byXpath(xpath))
            states = found.map { it.callJs("component.isShowing() && ($condition)", true) }
            showing = found.filterIndexed { index, _ -> states[index] }.firstOrNull()
            showing != null
        }
    } catch (e: Exception) {
        throw AssertionError("no showing component at $xpath; found ${states.size}, showing: $states", e)
    }
    return showing!!
}

/** The index of the [occurrence]th row rendered exactly as [text]. */
fun JTreeFixture.rowIndex(text: String, occurrence: Int = 0): Int =
    collectRows().withIndex().filter { it.value == text }.map { it.index }.getOrNull(occurrence)
        ?: error("no row '$text' (occurrence $occurrence) in ${collectRows()}")

/** Right-clicks the empty space below the last row, which leaves the selection as it is. */
fun JTreeFixture.rightClickBelowRows() {
    val lastRowBottom = callJs<Int>("component.getRowBounds(component.getRowCount() - 1).y", true) +
        callJs<Int>("component.getRowBounds(component.getRowCount() - 1).height", true)
    val y = lastRowBottom + 20
    check(y < callJs<Int>("component.getHeight()", true)) { "no empty space below the last row" }
    rightClick(Point(80, y))
}

/** Selects the rows rendered as [texts] (each its first occurrence) with Ctrl+click, as a user would. */
fun JTreeFixture.selectRows(robot: RemoteRobot, vararg texts: String) {
    clickRow(rowIndex(texts.first()))
    Keyboard(robot).pressing(KeyEvent.VK_CONTROL) {
        texts.drop(1).forEach { clickRow(rowIndex(it)) }
    }
}
