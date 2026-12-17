package com.example.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import java.util.Locale

@Immutable
data class AppStrings(
    val appName: String,
    val subtitle: String,
    val connectedNetwork: String,
    val notConnected: String,
    val locationOffWarning: String,
    val wifiOffWarning: String,
    val permissionsNeededTitle: String,
    val permFineLocation: String,
    val permWifiState: String,
    val permNetworkState: String,
    val permActivity: String,
    val grantPermissions: String,
    val startMapping: String,
    val history: String,
    val settings: String,
    val stopAndSave: String,
    val resetOrigin: String,
    val resetView: String,
    val durationLabel: String,
    val samplesLabel: String,
    val stepsLabel: String,
    val driftNote: String,
    val deleteAll: String,
    val deleteConfirmTitle: String,
    val deleteConfirmMsg: String,
    val deleteAllTitle: String,
    val deleteAllMsg: String,
    val cancel: String,
    val delete: String,
    val noSessionsYet: String,
    val noSessionsHint: String,
    val demoBadge: String,
    val avgLabel: String,
    val openPdf: String,
    val pdfViewerTitle: String,
    val pdfPageIndicatorFormat: String,
    val pdfUnavailable: String,
    val filterAll: String,
    val filterStrong: String,
    val filterOkay: String,
    val filterWeak: String,
    val exportTitle: String,
    val exportSubtitle: String,
    val exportPdf: String,
    val exportPng: String,
    val exportJpg: String,
    val exportSvg: String,
    val exportCsv: String,
    val exportSavedPrefix: String,
    val exportFailed: String,
    val appearanceTheme: String,
    val darkMode: String,
    val lightMode: String,
    val language: String,
    val accentColor: String,
    val accentBlue: String,
    val accentOrange: String,
    val accentGreen: String,
    val accentViolet: String,
    val heightCalibration: String,
    val stepLengthFormula: String,
    val offlineNotice: String,
    val gestureHint: String,
    val strongestLabel: String,
    val weakestLabel: String,
    val signalExcellent: String,
    val signalGood: String,
    val signalFair: String,
    val signalWeak: String
) {
    companion object {
        /**
         * Loads all UI text directly from res/values/strings.xml or res/values-fr/strings.xml
         * using a localized ConfigurationContext so switching English <-> French works live.
         */
        fun fromResources(context: Context, languageCode: String): AppStrings {
            val locale = if (languageCode == "fr") Locale.FRENCH else Locale.ENGLISH
            val config = Configuration(context.resources.configuration).apply {
                setLocale(locale)
            }
            val res = context.createConfigurationContext(config).resources
            return AppStrings(
                appName = res.getString(R.string.app_name),
                subtitle = res.getString(R.string.subtitle),
                connectedNetwork = res.getString(R.string.connected_network),
                notConnected = res.getString(R.string.not_connected),
                locationOffWarning = res.getString(R.string.location_off_warning),
                wifiOffWarning = res.getString(R.string.wifi_off_warning),
                permissionsNeededTitle = res.getString(R.string.permissions_needed_title),
                permFineLocation = res.getString(R.string.perm_fine_location),
                permWifiState = res.getString(R.string.perm_wifi_state),
                permNetworkState = res.getString(R.string.perm_network_state),
                permActivity = res.getString(R.string.perm_activity),
                grantPermissions = res.getString(R.string.grant_permissions),
                startMapping = res.getString(R.string.start_mapping),
                history = res.getString(R.string.history),
                settings = res.getString(R.string.settings),
                stopAndSave = res.getString(R.string.stop_mapping),
                resetOrigin = res.getString(R.string.reset_origin),
                resetView = res.getString(R.string.reset_view),
                durationLabel = res.getString(R.string.duration_label),
                samplesLabel = res.getString(R.string.samples_label),
                stepsLabel = res.getString(R.string.steps_label),
                driftNote = res.getString(R.string.drift_note),
                deleteAll = res.getString(R.string.delete_all),
                deleteConfirmTitle = res.getString(R.string.delete_confirm_title),
                deleteConfirmMsg = res.getString(R.string.delete_confirm_msg),
                deleteAllTitle = res.getString(R.string.delete_all_title),
                deleteAllMsg = res.getString(R.string.delete_all_msg),
                cancel = res.getString(R.string.cancel),
                delete = res.getString(R.string.delete),
                noSessionsYet = res.getString(R.string.no_sessions_yet),
                noSessionsHint = res.getString(R.string.no_sessions_hint),
                demoBadge = res.getString(R.string.demo_badge),
                avgLabel = res.getString(R.string.avg_label),
                openPdf = res.getString(R.string.open_pdf),
                pdfViewerTitle = res.getString(R.string.pdf_viewer_title),
                pdfPageIndicatorFormat = res.getString(R.string.pdf_page_indicator),
                pdfUnavailable = res.getString(R.string.pdf_unavailable),
                filterAll = res.getString(R.string.filter_all),
                filterStrong = res.getString(R.string.filter_strong),
                filterOkay = res.getString(R.string.filter_okay),
                filterWeak = res.getString(R.string.filter_weak),
                exportTitle = res.getString(R.string.export_title),
                exportSubtitle = res.getString(R.string.export_subtitle),
                exportPdf = res.getString(R.string.export_pdf),
                exportPng = res.getString(R.string.export_png),
                exportJpg = res.getString(R.string.export_jpg),
                exportSvg = res.getString(R.string.export_svg),
                exportCsv = res.getString(R.string.export_csv),
                exportSavedPrefix = res.getString(R.string.export_saved_prefix),
                exportFailed = res.getString(R.string.export_failed),
                appearanceTheme = res.getString(R.string.appearance_theme),
                darkMode = res.getString(R.string.dark_mode),
                lightMode = res.getString(R.string.light_mode),
                language = res.getString(R.string.language),
                accentColor = res.getString(R.string.accent_color),
                accentBlue = res.getString(R.string.accent_blue),
                accentOrange = res.getString(R.string.accent_orange),
                accentGreen = res.getString(R.string.accent_green),
                accentViolet = res.getString(R.string.accent_violet),
                heightCalibration = res.getString(R.string.height_calibration),
                stepLengthFormula = res.getString(R.string.step_length_formula),
                offlineNotice = res.getString(R.string.offline_notice),
                gestureHint = res.getString(R.string.gesture_hint),
                strongestLabel = res.getString(R.string.strongest_label),
                weakestLabel = res.getString(R.string.weakest_label),
                signalExcellent = res.getString(R.string.signal_excellent),
                signalGood = res.getString(R.string.signal_good),
                signalFair = res.getString(R.string.signal_fair),
                signalWeak = res.getString(R.string.signal_weak)
            )
        }
    }
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> {
    error("LocalAppStrings not provided")
}
