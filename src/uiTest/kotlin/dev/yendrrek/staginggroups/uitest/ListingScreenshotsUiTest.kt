package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.Keyboard
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.io.File
import javax.imageio.ImageIO

/**
 * Captures the Marketplace listing screenshots into `build/reports/ui-test/listing/`, from a small
 * shop project with staging groups. Runs only from `./gradlew listingScreenshots`.
 */
@ExtendWith(RemoteRobotExtension::class)
class ListingScreenshotsUiTest {

    private val enabled = System.getProperty("staginggroups.listingScreenshots") == "true"
    private var previousEditorScheme: String? = null

    @BeforeEach
    fun setUp(robot: RemoteRobot) {
        assumeTrue(enabled, "run from ./gradlew listingScreenshots")
        ProcessBuilder("bash", "src/uiTest/fixture/create-listing-changes.sh", fixtureRepo.path)
            .inheritIO().start().waitFor().let { check(it == 0) { "create-listing-changes.sh exited with $it" } }
        robot.refreshVcs()
        robot.setStagingGroups(
            linkedMapOf(
                "Checkout validation" to listOf("$SHOP/checkout/OrderValidator.kt", "$SHOP/checkout/CheckoutService.kt"),
                "Payment retries" to listOf("$SHOP/payment/PaymentGateway.kt", "$SHOP/payment/CardPayments.kt"),
            ),
        )
        robot.activateCommitToolWindow()
        robot.setStagingTreeGrouping("directory", false)
        robot.setStagingTreeGrouping("staging-groups", true)
        robot.waitForStagingRows(
            "Staged 1 file", "ProductSearch.kt $SHOP/catalogue",
            "Unstaged 5 files",
            "Checkout validation 2 files", "CheckoutService.kt $SHOP/checkout", "OrderValidator.kt $SHOP/checkout",
            "Payment retries 2 files", "CardPayments.kt $SHOP/payment", "PaymentGateway.kt $SHOP/payment",
            "Order.kt $SHOP/checkout",
        )
        // An earlier test's selection would show highlighted.
        robot.stagingTree().runJs("component.clearSelection()", true)
        // The sandbox may keep a dark editor scheme under the light theme.
        previousEditorScheme = robot.setEditorScheme(null)
        robot.closeAllEditors()
        robot.openInEditor("$SHOP/checkout/OrderValidator.kt")
    }

    @AfterEach
    fun tearDown(robot: RemoteRobot) {
        // Runs after a skip too.
        if (!enabled) return
        repeat(3) { Keyboard(robot).escape() }
        robot.closeAllEditors()
        previousEditorScheme?.let { robot.setEditorScheme(it) }
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingTreeGrouping("directory", true)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @Test
    fun `staging groups in the staging area`(robot: RemoteRobot) {
        robot.saveListingScreenshot("1-staging-groups")
    }

    @Test
    fun `the Staging Group menu`(robot: RemoteRobot) {
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Order.kt $SHOP/checkout"))
        robot.showingComponent("//div[@class='ActionMenu' and @text='Staging Group']").click()
        robot.showingComponent(
            "//div[@class='ActionMenuItem' and @text='Payment retries']",
            "component.getParent().getInvoker() instanceof javax.swing.JMenu" +
                " && String(component.getParent().getInvoker().getText()) == 'Staging Group'",
        )
        robot.saveListingScreenshot("2-staging-group-menu")
    }

    /**
     * Sets the editor colour scheme to [name], or to the one matching the current theme when null, and
     * returns the name of the scheme it replaced.
     */
    private fun RemoteRobot.setEditorScheme(name: String?): String = callJs(
        """
        importClass(com.intellij.openapi.editor.colors.EditorColorsManager)
        var manager = EditorColorsManager.getInstance()
        var previous = String(manager.getGlobalScheme().getName())
        var requested = ${if (name == null) "null" else "'$name'"}
        manager.setGlobalScheme(requested == null ? manager.getSchemeForCurrentUITheme() : manager.getScheme(requested))
        previous
        """,
        true,
    )

    /**
     * Saves the IDE frame without its main toolbar and status bar, which show the fixture's name and
     * the sandbox's licence prompt.
     */
    private fun RemoteRobot.saveListingScreenshot(name: String) {
        saveReviewScreenshot("listing-$name")
        val review = File("build/reports/ui-test/review/listing-$name.png")
        val image = ImageIO.read(review)
        val cropped = image.getSubimage(0, MAIN_TOOLBAR_HEIGHT, image.width, image.height - MAIN_TOOLBAR_HEIGHT - STATUS_BAR_HEIGHT)
        File("build/reports/ui-test/listing").apply { mkdirs() }.resolve("$name.png").let { ImageIO.write(cropped, "png", it) }
        review.delete()
    }

    private companion object {
        const val SHOP = "src/main/kotlin/shop"
        const val MAIN_TOOLBAR_HEIGHT = 42
        const val STATUS_BAR_HEIGHT = 30
    }
}
