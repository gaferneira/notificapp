package dev.gaferneira.notificapp.e2e

import android.app.Instrumentation
import android.content.Intent
import androidx.annotation.StringRes
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import dev.gaferneira.notificapp.R

/** Drives Notificapp's real UI (via accessibility text resolved from string resources) for the E2E flows. */
internal class NotificappRobot(
    private val instrumentation: Instrumentation,
    private val device: UiDevice,
    private val ui: E2eUi,
) {

    /**
     * Launches Notificapp on a fresh task and gets it to the main tabs, from whatever state it is in:
     * completes onboarding (get started, notification access already granted by shell provisioning) and the
     * first-run app picker when they show.
     */
    fun launch() {
        val intent = Intent().setClassName(QaFixture.APP_PACKAGE, "${QaFixture.APP_PACKAGE}.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        instrumentation.context.startActivity(intent)
        ui.poll("Notificapp to reach its main tabs", ONBOARDING_TIMEOUT_MS) {
            when {
                ui.has(By.text(ui.str(R.string.nav_home))) && ui.has(By.text(ui.str(R.string.settings_title))) -> true
                ui.has(ui.text(R.string.onboarding_get_started)) -> {
                    ui.find(ui.text(R.string.onboarding_get_started))?.click()
                    false
                }
                ui.has(ui.text(R.string.app_selection_search_hint)) -> {
                    selectFixtureInPicker()
                    false
                }
                else -> false
            }
        }
    }

    /** Makes sure "Notificapp QA Fixture" is a monitored app, choosing it in the real app picker. Idempotent. */
    fun ensureFixtureMonitored() {
        openTab(R.string.settings_title)
        val manageApps = ui.waitForAny(
            "the monitored-apps row in Settings",
            ui.text(R.string.settings_apps_manage_hint),
            ui.text(R.string.settings_apps_select_hint),
        )
        val hint = if (manageApps == 0) R.string.settings_apps_manage_hint else R.string.settings_apps_select_hint
        ui.click(ui.text(hint), "monitored-apps row")
        selectFixtureInPicker()
        ui.require(ui.text(R.string.settings_apps_manage_hint), "Settings showing the monitored apps after saving")
    }

    private fun selectFixtureInPicker() {
        val search = ui.require(By.clazz("android.widget.EditText"), "app picker search field")
        search.text = FIXTURE_SEARCH
        ui.require(By.text(QaFixture.FIXTURE_LABEL), "fixture in the app picker")
        if (!fixtureRowChecked()) {
            ui.retryOnStale { fixtureRow().click() }
            ui.poll("the fixture row to be selected") { fixtureRowChecked() }
        }
        val confirm = ui.waitForAny(
            "the picker's Save/Continue button",
            By.text(ui.numberPattern(R.string.app_selection_save_count)),
            ui.text(R.string.app_selection_continue),
        )
        val button = if (confirm == 0) By.text(ui.numberPattern(R.string.app_selection_save_count)) else ui.text(R.string.app_selection_continue)
        ui.click(button, "picker Save/Continue")
        ui.waitGone(By.text(QaFixture.FIXTURE_LABEL), "the app picker")
    }

    /** The selectable picker row containing the fixture's label (re-resolved: the list recomposes while filtering). */
    private fun fixtureRow(): UiObject2 = ui.retryOnStale {
        val centre = ui.require(By.text(QaFixture.FIXTURE_LABEL), "fixture in the app picker").visibleCenter
        device.findObjects(By.checkable(true)).firstOrNull { it.visibleBounds.contains(centre.x, centre.y) }
            ?: throw AssertionError("No selectable row around '${QaFixture.FIXTURE_LABEL}'")
    }

    private fun fixtureRowChecked(): Boolean = ui.retryOnStale { fixtureRow().isChecked }

    fun openTab(@StringRes label: Int) {
        ui.bottomMost(ui.text(label), "bottom tab '${ui.str(label)}'").click()
        device.waitForIdle()
    }

    /** Insights tab, then the "Captured" tile: the Inbox. */
    fun openInbox() {
        openTab(R.string.insights_title)
        ui.click(ui.text(R.string.insights_tile_captured), "Captured tile")
        ui.require(ui.text(R.string.inbox_title), "Inbox screen")
    }

    /** Insights tab, then the "Values extracted" tile: the Data tab. */
    fun openDataBrowser() {
        openTab(R.string.insights_title)
        ui.click(ui.text(R.string.insights_tile_values_extracted), "Values extracted tile")
        ui.require(ui.text(R.string.data_title), "Extracted data screen")
    }

    /** From the Inbox, waits for the captured notification carrying [marker] and opens its detail screen. */
    fun openNotificationDetail(marker: String) {
        ui.click(By.textContains(marker), "Inbox entry for $marker", E2eUi.CAPTURE_TIMEOUT_MS)
        ui.waitForAny(
            "the notification detail screen",
            ui.text(R.string.notification_detail_matched_rules_title),
            ui.text(R.string.notification_detail_empty_title),
        )
    }

    /**
     * Taps "Create rule". The extended FAB used once rules matched does not expose its label to accessibility
     * services, so it is located by geometry (bottom-right, FAB-sized); the empty state's button is a plain text match.
     */
    private fun clickCreateRule() {
        ui.poll("the 'Create rule' button") {
            val byText = device.findObject(ui.text(R.string.notification_detail_create_rule))
            val target = byText ?: device.findObjects(By.clickable(true)).firstOrNull(::looksLikeFab)
            target?.click()
            target != null
        }
    }

    private fun looksLikeFab(candidate: UiObject2): Boolean {
        val bounds = candidate.visibleBounds
        return bounds.right >= device.displayWidth - FAB_EDGE_MARGIN_PX &&
            bounds.top >= device.displayHeight * FAB_MIN_TOP_FRACTION &&
            bounds.width() in FAB_WIDTH_RANGE_PX &&
            bounds.height() <= FAB_MAX_HEIGHT_PX
    }

    /** Opens the editor from a notification detail screen and sets the rule [name]. */
    fun startRuleFromNotification(name: String) {
        clickCreateRule()
        ui.require(ui.text(R.string.rule_editor_field_name), "rule name field")
        ui.editTexts().first().text = name
    }

    /** Adds the action [labelRes] from the editor's action picker; the config sheet (if any) is left to the caller. */
    fun pickAction(@StringRes labelRes: Int) {
        ui.clickUntil(
            target = { ui.scrollTo(ui.text(R.string.rule_editor_add_action), "Add action") },
            expected = ui.text(labelRes),
            description = "the action picker",
        )
        ui.click(ui.text(labelRes), "action '${ui.str(labelRes)}' in the picker")
    }

    /** "Extract data" action using suggested fields (smart amount) (a currency-typed value carrying code and amount) plus a merchant between "at " and ". Ref". */
    fun addExtractionAction() {
        pickAction(R.string.action_type_save_data_label)
        ui.click(ui.text(R.string.extract_data_suggest_fields), "Suggest fields")
        ui.require(ui.text(R.string.field_summary_smart_amount), "suggested smart-amount field")
        addTextField("Merchant", "at ", ". Ref")
        ui.click(ui.text(R.string.rule_editor_action_add_action), "confirm Extract data action")
    }

    private fun addTextField(name: String, startAnchor: String, endAnchor: String) {
        ui.click(ui.text(R.string.extract_data_add_field), "Add field")
        ui.require(ui.text(R.string.add_field_title), "Add Field sheet")
        // The name field sits above "Extract from"; the two anchors are the last two fields once scrolled into view.
        ui.fieldAbove(ui.text(R.string.add_field_source), "the field name input").text = name
        ui.scrollTo(ui.text(R.string.config_match_case), "the anchor fields")
        val (startField, endField) = ui.editTexts().takeLast(2)
        startField.text = startAnchor
        endField.text = endAnchor
        // Save only takes effect once the live preview has settled, so retry the tap until the sheet closes.
        ui.clickUntil(
            target = { ui.require(ui.text(R.string.add_field_save), "Save in the Add Field sheet") },
            expected = ui.text(R.string.extract_data_add_field),
            description = "the Extract data sheet after saving field $name",
        )
        ui.require(By.text(name), "field '$name' in the Extract data sheet")
    }

    /** Saves the rule and waits for the editor to close. */
    fun saveRule() {
        ui.click(ui.text(R.string.rule_editor_action_save), "Save rule")
        ui.waitGone(ui.text(R.string.rule_editor_field_name), "the rule editor")
    }

    /**
     * Deletes, through the Rules screen and the rule details menu, every rule whose name starts with
     * [RULE_NAME_PREFIX] (rules these tests created). Other rules are never touched. Returns how many were deleted.
     */
    fun deleteTestRules(): Int {
        var deleted = 0
        openTab(R.string.rules_title)
        ui.require(By.clazz("android.widget.EditText"), "rules list with its search field")
        while (true) {
            val rule = ui.scrollToOrNull(By.textStartsWith(RULE_NAME_PREFIX)) ?: break
            val name = rule.text
            rule.click()
            ui.require(By.desc(ui.str(R.string.rule_details_more_options)), "rule details screen")
            ui.click(By.desc(ui.str(R.string.rule_details_more_options)), "rule details menu")
            ui.click(ui.text(R.string.rule_details_delete), "Delete in the rule menu")
            ui.require(ui.text(R.string.rule_details_delete_title), "the delete confirmation")
            ui.bottomMost(ui.text(R.string.rule_details_delete), "Delete in the confirmation dialog").click()
            ui.waitGone(ui.text(R.string.rule_details_delete_title), "the delete confirmation")
            ui.require(By.clazz("android.widget.EditText"), "rules list after deleting")
            ui.waitGone(By.text(name), "deleted rule '$name' in the rules list")
            deleted++
        }
        return deleted
    }

    companion object {
        private const val ONBOARDING_TIMEOUT_MS = 60_000L
        private const val FAB_EDGE_MARGIN_PX = 100
        private const val FAB_MIN_TOP_FRACTION = 0.8
        private val FAB_WIDTH_RANGE_PX = 250..600
        private const val FAB_MAX_HEIGHT_PX = 250
        const val RULE_NAME_PREFIX = "QA E2E"
        private const val FIXTURE_SEARCH = "Notificapp QA"
    }
}
