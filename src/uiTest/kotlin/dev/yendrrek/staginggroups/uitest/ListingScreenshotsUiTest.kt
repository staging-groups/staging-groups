package dev.yendrrek.staginggroups.uitest

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.utils.Keyboard
import com.intellij.remoterobot.utils.waitFor
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.time.Duration
import javax.imageio.ImageIO

/**
 * Captures the Marketplace listing screenshots into `build/reports/ui-test/listing/`, from a small
 * shop project with staging groups, in the default light and dark themes. Runs only from
 * `./gradlew listingScreenshots`.
 */
@ExtendWith(RemoteRobotExtension::class)
class ListingScreenshotsUiTest {

    private val enabled = System.getProperty("staginggroups.listingScreenshots") == "true"
    private var previousEditorScheme: String? = null
    private var previousTheme: String? = null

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
        previousTheme?.let { robot.setTheme(it) }
        previousEditorScheme?.let { robot.setEditorScheme(it) }
        robot.setStagingTreeGrouping("staging-groups", false)
        robot.setStagingTreeGrouping("directory", true)
        robot.setStagingGroups(emptyMap())
        robot.resetFixtureRepo()
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["light", "dark"])
    fun `staging groups in the staging area`(theme: String, robot: RemoteRobot) {
        robot.useTheme(theme)
        robot.saveListingScreenshot(listingName("1-staging-groups", theme))
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["light", "dark"])
    fun `the Staging Group menu`(theme: String, robot: RemoteRobot) {
        robot.useTheme(theme)
        val tree = robot.stagingTree()
        tree.rightClickRow(tree.rowIndex("Order.kt $SHOP/checkout"))
        robot.showingComponent("//div[@class='ActionMenu' and @text='Staging Group']").click()
        robot.showingComponent(
            "//div[@class='ActionMenuItem' and @text='Payment retries']",
            "component.getParent().getInvoker() instanceof javax.swing.JMenu" +
                " && String(component.getParent().getInvoker().getText()) == 'Staging Group'",
        )
        robot.saveListingScreenshot(listingName("2-staging-group-menu", theme))
    }

    /** The light screenshots keep their published names; the dark ones end in `-dark`. */
    private fun listingName(name: String, theme: String) = if (theme == "dark") "$name-dark" else name

    /** Switches to the IDE's default light or dark theme with its editor scheme. */
    private fun RemoteRobot.useTheme(theme: String) {
        previousTheme = setTheme(theme)
        setEditorScheme(null)
        waitForEditorHighlighting()
        hideAnalysisStatus()
    }

    /**
     * Waits for indexing and the open editor's highlighting to finish: until then the editor shows a
     * loading spinner, an "OFF" highlighting badge, or code without its colours.
     */
    private fun RemoteRobot.waitForEditorHighlighting() {
        waitFor(Duration.ofMinutes(2), Duration.ofMillis(500), "indexing and editor highlighting to finish") {
            callJs(
                """
                importClass(com.intellij.openapi.project.ProjectManager)
                importClass(com.intellij.openapi.project.DumbService)
                importClass(com.intellij.openapi.fileEditor.FileEditorManager)
                importClass(com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerEx)
                var project = ProjectManager.getInstance().getOpenProjects()[0]
                var editors = FileEditorManager.getInstance(project).getSelectedEditors()
                var done = !DumbService.isDumb(project) && editors.length > 0
                for (var i = 0; done && i < editors.length; i++) {
                    done = DaemonCodeAnalyzerEx.isHighlightingCompleted(editors[i], project)
                }
                done
                """,
                true,
            )
        }
    }

    /**
     * Sets the IDE theme to the default light or dark one, or to the theme with id [theme] otherwise,
     * and returns the id of the theme it replaced.
     */
    private fun RemoteRobot.setTheme(theme: String): String = callJs(
        """
        importClass(com.intellij.ide.ui.LafManager)
        var manager = LafManager.getInstance()
        var previous = String(manager.getCurrentUIThemeLookAndFeel().getId())
        var requested = '$theme'
        var laf = requested == 'light' ? manager.getDefaultLightLaf()
            : requested == 'dark' ? manager.getDefaultDarkLaf()
            : manager.findLaf(requested)
        if (String(laf.getId()) != previous) {
            manager.setCurrentLookAndFeel(laf, false)
            manager.updateUI()
        }
        previous
        """,
        true,
    )

    /**
     * Hides the open editor's code analysis status. The fixture has no module, so analysis is off for
     * its files and the status reads "OFF".
     */
    private fun RemoteRobot.hideAnalysisStatus() {
        runJs(
            """
            importClass(com.intellij.openapi.project.ProjectManager)
            importClass(com.intellij.openapi.fileEditor.FileEditorManager)
            var project = ProjectManager.getInstance().getOpenProjects()[0]
            FileEditorManager.getInstance(project).getSelectedTextEditor().getMarkupModel().setTrafficLightIconVisible(false)
            """,
            true,
        )
        waitFor(Duration.ofSeconds(10), Duration.ofMillis(200), "the code analysis status to hide") {
            callJs(
                """
                function showing(c) {
                    if (!c.isShowing()) return false
                    if (String(c.getClass().getName()).indexOf('TrafficLightButton') >= 0) return true
                    if (c instanceof java.awt.Container) {
                        var children = c.getComponents()
                        for (var i = 0; i < children.length; i++) if (showing(children[i])) return true
                    }
                    return false
                }
                var windows = java.awt.Window.getWindows()
                var found = false
                for (var i = 0; !found && i < windows.length; i++) found = showing(windows[i])
                !found
                """,
                true,
            )
        }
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
