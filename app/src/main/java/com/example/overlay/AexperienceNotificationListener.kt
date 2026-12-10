package com.example.overlay

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.example.viewmodel.ClockActionLabel
import com.example.viewmodel.ClockActivityType
import com.example.viewmodel.ClockEntry
import com.example.viewmodel.LiveSystemActivityItem
import com.example.viewmodel.LiveSystemActivityKind
import com.example.viewmodel.NavigationNotchState
import com.example.viewmodel.NavigationTurnDirection
import com.example.viewmodel.NotchNotificationItem
import com.example.viewmodel.NotchNotificationKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Captures system notifications, inline RemoteInput reply actions, calls, texts,
 * downloads/screen recordings/hotspot sessions, and Google Clock timers/stopwatches
 * into the Dynamic Notch.
 */
class AexperienceNotificationListener : NotificationListenerService() {

    companion object {
        @Volatile
        private var activeInstance: AexperienceNotificationListener? = null

        private const val SNOOZE_DURATION_MS = 3_600_000L

        private val CLOCK_PACKAGES = setOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.coloros.alarmclock",
            "com.asus.deskclock",
        )

        private val LOCATION_PACKAGES = setOf(
            "com.google.android.apps.maps",
            "com.waze",
            "net.osmand",
            "net.osmand.plus",
            "com.here.app.maps",
            "com.mapfactor.navigator",
        )

        private val CALL_PACKAGES = setOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.incallui",
            "com.android.incallui",
            "com.android.phone",
            "com.android.server.telecom",
        )

        private val TEXT_PACKAGES = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.thoughtcrime.securesms",
            "com.facebook.orca",
            "com.discord",
            "com.instagram.android",
            "com.snapchat.android",
            "com.Slack",
            "com.google.android.apps.dynamite",
            "com.viber.voip",
            "jp.naver.line.android",
        )

        private val DOWNLOAD_PACKAGES = setOf(
            "com.android.providers.downloads",
            "com.android.providers.downloads.ui",
            "com.android.vending",
        )

        private val NAV_DISTANCE_REGEX = Regex(
            """\b(?:\d{1,3}(?:,\d{3})+|\d+)(?:[.,]\d+)?\s?(?:ft|feet|yd|yds|yards|mi|miles|km|m|meters)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val NAV_ETA_REGEX = Regex(
            """\b(?:\d+\s?(?:hr|hrs|h)\s?)?\d+\s?(?:min|mins)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val TIME_REGEX = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?(?:\s?[AaPp][Mm])?\b""")
        private val DURATION_REGEX = Regex(
            """\b(\d+\s?(?:hr|hrs|h|min|mins|m|sec|secs|s)\b(?:\s+\d+\s?(?:min|mins|m|sec|secs|s)\b)*)""",
            RegexOption.IGNORE_CASE,
        )

        fun dismissSystemNotification(key: String) {
            val instance = activeInstance ?: return
            runCatching { instance.cancelNotification(key) }
            instance.removeCachedKey(key)
        }

        fun triggerClockAction(entryKey: String, actionIndex: Int) {
            val instance = activeInstance ?: return
            val action = instance.clockActionsByKey[entryKey]?.getOrNull(actionIndex) ?: return
            runCatching { action.actionIntent?.send() }
            instance.scheduleDelayedSync()
        }

        fun openClockEntry(entryKey: String) {
            val instance = activeInstance ?: return
            val intent = instance.clockContentIntentsByKey[entryKey] ?: return
            runCatching { intent.send() }
        }

        fun triggerNotificationAction(key: String, actionIndex: Int) {
            val instance = activeInstance ?: return
            val action = instance.notifActionsByKey[key]?.getOrNull(actionIndex) ?: return
            runCatching { action.actionIntent?.send() }
            instance.scheduleDelayedSync()
        }

        fun openNotification(key: String) {
            val instance = activeInstance ?: return
            val intent = instance.notifContentIntentsByKey[key] ?: return
            runCatching { intent.send() }
        }

        fun sendInlineReply(key: String, replyText: String): Boolean {
            val instance = activeInstance ?: return false
            val trimmed = replyText.trim()
            if (trimmed.isEmpty()) return false
            val replyAction = instance.notifReplyActionsByKey[key] ?: return false
            val remoteInputs = replyAction.remoteInputs ?: return false
            val intent = Intent()
            val resultsBundle = Bundle()
            for (input in remoteInputs) {
                resultsBundle.putCharSequence(input.resultKey, trimmed)
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, resultsBundle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            }
            return runCatching {
                replyAction.actionIntent.send(instance.applicationContext, 0, intent)
                true
            }.getOrDefault(false).also { sent ->
                if (sent) {
                    instance.scheduleDelayedSync(240L)
                }
            }
        }

        fun openLiveActivity(key: String) {
            val instance = activeInstance ?: return
            val intent = instance.liveActivityContentIntentsByKey[key] ?: return
            runCatching { intent.send() }
        }

        fun triggerLiveActivityAction(key: String, actionIndex: Int) {
            val instance = activeInstance ?: return
            val action = instance.liveActivityActionsByKey[key]?.getOrNull(actionIndex) ?: return
            runCatching { action.actionIntent?.send() }
            instance.scheduleDelayedSync()
        }

        fun openNavigation(key: String) {
            val instance = activeInstance ?: return
            val intent = instance.navContentIntentsByKey[key] ?: return
            runCatching { intent.send() }
        }

        fun triggerNavigationAction(key: String, actionIndex: Int) {
            val instance = activeInstance ?: return
            val action = instance.navActionsByKey[key]?.getOrNull(actionIndex) ?: return
            runCatching { action.actionIntent?.send() }
            instance.scheduleDelayedSync()
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val clockActionsByKey = ConcurrentHashMap<String, List<Notification.Action>>()
    private val clockContentIntentsByKey = ConcurrentHashMap<String, PendingIntent>()
    private val notifActionsByKey = ConcurrentHashMap<String, List<Notification.Action>>()
    private val notifReplyActionsByKey = ConcurrentHashMap<String, Notification.Action>()
    private val notifContentIntentsByKey = ConcurrentHashMap<String, PendingIntent>()
    private val liveActivityActionsByKey = ConcurrentHashMap<String, List<Notification.Action>>()
    private val liveActivityContentIntentsByKey = ConcurrentHashMap<String, PendingIntent>()
    private val navActionsByKey = ConcurrentHashMap<String, List<Notification.Action>>()
    private val navContentIntentsByKey = ConcurrentHashMap<String, PendingIntent>()
    private var snoozePollJob: Job? = null

    private fun removeCachedKey(key: String) {
        clockActionsByKey.remove(key)
        clockContentIntentsByKey.remove(key)
        notifActionsByKey.remove(key)
        notifReplyActionsByKey.remove(key)
        notifContentIntentsByKey.remove(key)
        liveActivityActionsByKey.remove(key)
        liveActivityContentIntentsByKey.remove(key)
        navActionsByKey.remove(key)
        navContentIntentsByKey.remove(key)
    }

    private fun scheduleDelayedSync(delayMs: Long = 180L) {
        serviceScope.launch {
            delay(delayMs)
            syncAllNotifications()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        AexperienceController.getInstance(applicationContext).refreshPermissions()
        syncAllNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance === this) {
            activeInstance = null
        }
        snoozePollJob?.cancel()
        clockActionsByKey.clear()
        clockContentIntentsByKey.clear()
        notifActionsByKey.clear()
        notifReplyActionsByKey.clear()
        notifContentIntentsByKey.clear()
        liveActivityActionsByKey.clear()
        liveActivityContentIntentsByKey.clear()
        navActionsByKey.clear()
        navContentIntentsByKey.clear()
        val controller = AexperienceController.getInstance(applicationContext)
        controller.updateSystemNotifications(emptyList())
        controller.updateClockEntries(emptyList())
        controller.updateLiveActivities(emptyList())
        controller.updateNavigationState(null)
        controller.updateExternalLocationNotificationActive(false)
        controller.refreshPermissions()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        snoozePollJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val controller = AexperienceController.getInstance(applicationContext)
        if (sbn != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && shouldImmediatelySnooze(sbn, controller)) {
            runCatching { snoozeNotification(sbn.key, SNOOZE_DURATION_MS) }
        }
        syncAllNotifications(justPosted = sbn)
        if (sbn != null) {
            scheduleDelayedSync(160L)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { removeCachedKey(it) }
        syncAllNotifications()
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        syncAllNotifications()
    }

    private fun shouldImmediatelySnooze(
        sbn: StatusBarNotification,
        controller: AexperienceController,
    ): Boolean {
        if (sbn.packageName == packageName) return false
        if (!controller.shouldSuppressSystemBar) return false
        if (controller.isSystemNotificationHidden(sbn.key, sbn.postTime)) return false
        val notification = sbn.notification ?: return false
        if (isMediaNotification(notification)) return false
        if (isCallNotification(sbn, notification)) return true
        if (parseClockEntry(sbn, notification) != null) return true
        if (parseNavigationState(sbn, notification) != null) return false
        if (parseLiveSystemActivity(sbn, notification) != null) return false
        if (isSilentNotification(sbn, notification)) return false
        if (isTextNotification(sbn, notification)) return true
        return true
    }

    private fun isMediaNotification(notification: Notification): Boolean {
        return notification.category == Notification.CATEGORY_TRANSPORT ||
            notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
    }

    private fun syncAllNotifications(justPosted: StatusBarNotification? = null) {
        val controller = AexperienceController.getInstance(applicationContext)
        val suppressSystemBar = controller.shouldSuppressSystemBar

        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val snoozed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { snoozedNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val activeKeySet = active.map { it.key }.toSet()
        val combinedList = buildList {
            if (justPosted != null) add(justPosted)
            addAll(active)
            addAll(snoozed)
        }.distinctBy { it.key }

        val clockEntries = mutableListOf<ClockEntry>()
        val clockKeysPresent = mutableSetOf<String>()
        val liveActivities = mutableListOf<LiveSystemActivityItem>()
        val liveActivityKeysPresent = mutableSetOf<String>()
        val navCandidates = mutableListOf<Pair<Int, NavigationNotchState>>()
        val navKeysPresent = mutableSetOf<String>()
        val regularCandidates = mutableListOf<StatusBarNotification>()
        var locationActive = false
        var hasSnoozedItems = false

        // Inspect active + snoozed notifications for Location, Navigation, Google Clock, and Live System Activities
        for (sbn in combinedList) {
            if (sbn.packageName == packageName) continue
            val notification = sbn.notification ?: continue

            if (isLocationNotification(sbn, notification)) {
                locationActive = true
            }

            val parsedClock = parseClockEntry(sbn, notification)
            if (parsedClock != null) {
                clockEntries.add(parsedClock)
                clockKeysPresent.add(sbn.key)
                clockActionsByKey[sbn.key] = notification.actions?.toList().orEmpty()
                if (notification.contentIntent != null) {
                    clockContentIntentsByKey[sbn.key] = notification.contentIntent
                }
                hasSnoozedItems = true

                if (suppressSystemBar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && sbn.key in activeKeySet) {
                    runCatching { snoozeNotification(sbn.key, SNOOZE_DURATION_MS) }
                }
                continue
            }

            if (!isMediaNotification(notification) && !isCallNotification(sbn, notification)) {
                val parsedNav = parseNavigationState(sbn, notification)
                if (parsedNav != null) {
                    navCandidates.add(scoreNavigationState(parsedNav, notification) to parsedNav)
                    navKeysPresent.add(sbn.key)
                    navActionsByKey[sbn.key] = notification.actions.orEmpty()
                        .filter { it.remoteInputs.isNullOrEmpty() }
                    if (notification.contentIntent != null) {
                        navContentIntentsByKey[sbn.key] = notification.contentIntent
                    }
                    continue
                }

                val liveActivity = parseLiveSystemActivity(sbn, notification)
                if (liveActivity != null) {
                    liveActivities.add(liveActivity)
                    liveActivityKeysPresent.add(sbn.key)
                    liveActivityActionsByKey[sbn.key] = notification.actions.orEmpty()
                        .filter { it.remoteInputs.isNullOrEmpty() }
                    if (notification.contentIntent != null) {
                        liveActivityContentIntentsByKey[sbn.key] = notification.contentIntent
                    }
                }
            }
        }
        val activeNavigation = navCandidates.maxByOrNull { it.first }?.second

        clockActionsByKey.keys.retainAll(clockKeysPresent)
        clockContentIntentsByKey.keys.retainAll(clockKeysPresent)
        liveActivityActionsByKey.keys.retainAll(liveActivityKeysPresent)
        liveActivityContentIntentsByKey.keys.retainAll(liveActivityKeysPresent)
        navActionsByKey.keys.retainAll(navKeysPresent)
        navContentIntentsByKey.keys.retainAll(navKeysPresent)

        val groupKeysWithChildren = combinedList
            .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 && it.groupKey != null }
            .mapNotNull { it.groupKey }
            .toSet()

        val capturedNotifKeys = mutableSetOf<String>()

        for (sbn in combinedList) {
            if (sbn.packageName == packageName) continue
            if (sbn.key in clockKeysPresent) continue
            if (sbn.key in navKeysPresent) continue
            if (sbn.key in liveActivityKeysPresent) continue
            val notification = sbn.notification ?: continue

            if (isMediaNotification(notification)) continue

            val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isSummary && sbn.groupKey in groupKeysWithChildren) continue

            val isCall = isCallNotification(sbn, notification)
            if (!isCall && isSilentNotification(sbn, notification)) continue

            if (controller.isSystemNotificationHidden(sbn.key, sbn.postTime)) {
                if (sbn.key in activeKeySet) {
                    runCatching { cancelNotification(sbn.key) }
                }
                continue
            }

            regularCandidates.add(sbn)
            capturedNotifKeys.add(sbn.key)

            val allActions = notification.actions.orEmpty()
            val actionable = allActions.filter { it.remoteInputs.isNullOrEmpty() }
            val replyAction = allActions.firstOrNull { !it.remoteInputs.isNullOrEmpty() }

            notifActionsByKey[sbn.key] = actionable
            if (replyAction != null) {
                notifReplyActionsByKey[sbn.key] = replyAction
            } else {
                notifReplyActionsByKey.remove(sbn.key)
            }
            if (notification.contentIntent != null) {
                notifContentIntentsByKey[sbn.key] = notification.contentIntent
            }

            if (suppressSystemBar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && sbn.key in activeKeySet) {
                runCatching { snoozeNotification(sbn.key, SNOOZE_DURATION_MS) }
            }
            if (isCall || sbn.key !in activeKeySet) {
                hasSnoozedItems = true
            }
        }

        notifActionsByKey.keys.retainAll(capturedNotifKeys)
        notifReplyActionsByKey.keys.retainAll(capturedNotifKeys)
        notifContentIntentsByKey.keys.retainAll(capturedNotifKeys)

        val now = System.currentTimeMillis()
        val parsedNotifications = regularCandidates
            .sortedWith(
                compareByDescending<StatusBarNotification> { isCallNotification(it, it.notification) }
                    .thenByDescending { it.postTime },
            )
            .mapNotNull { sbn -> toNotchNotificationItem(sbn, now) }
            .take(12)

        controller.updateSystemNotifications(parsedNotifications)
        controller.updateClockEntries(clockEntries)
        controller.updateLiveActivities(liveActivities)
        controller.updateNavigationState(activeNavigation)
        controller.updateExternalLocationNotificationActive(locationActive)

        manageSnoozePolling(hasSnoozedItems)
    }

    private fun scoreNavigationState(
        nav: NavigationNotchState,
        notification: Notification,
    ): Int {
        var score = 0
        if (notification.category == Notification.CATEGORY_NAVIGATION) score += 4
        if (NAV_DISTANCE_REGEX.containsMatchIn(nav.distanceText)) score += 5
        if (nav.etaText.isNotBlank()) score += 2
        val lowerInstr = nav.instruction.lowercase()
        if (lowerInstr != "continue route" &&
            lowerInstr != "navigating" &&
            !lowerInstr.contains("using your location")
        ) {
            score += 4
        }
        if (nav.actions.isNotEmpty()) score += 2
        return score
    }

    @Suppress("DEPRECATION")
    private fun parseNavigationState(
        sbn: StatusBarNotification,
        notification: Notification,
    ): NavigationNotchState? {
        val pkg = sbn.packageName
        if (notification.category == Notification.CATEGORY_PROGRESS) return null
        val extras = notification.extras ?: Bundle.EMPTY
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else {
            ""
        }

        val isOngoingEvent = sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isNavCategory = notification.category == Notification.CATEGORY_NAVIGATION
        val isKnownNavPkg = pkg in LOCATION_PACKAGES ||
            pkg.contains("maps", ignoreCase = true) ||
            pkg.contains("waze", ignoreCase = true)

        // Only treat progress notifications as downloads when not explicitly navigation
        val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val hasProgress = maxProg > 0 || extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (hasProgress && !isNavCategory && !channel.contains("nav", ignoreCase = true)) {
            return null
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val ticker = notification.tickerText?.toString()?.trim().orEmpty()

        val remoteTexts = extractAllRemoteNotificationTexts(pkg, notification)
        val extraCharSeqs = extractExtraCharSequences(extras)

        val actionTitles = notification.actions.orEmpty()
            .filter { it.remoteInputs.isNullOrEmpty() }
            .mapIndexedNotNull { idx, action ->
                val label = action.title?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                ClockActionLabel(index = idx, title = label)
            }
            .take(2)
        val actionsLower = actionTitles.map { it.title.lowercase() }
        val actionTitleSet = actionsLower.toSet()

        val primaryPool = (listOf(title, bigTitle, text, bigText, ticker) + textLines + remoteTexts + extraCharSeqs)
            .filter { it.isNotBlank() }
            .distinct()
        val allPool = (primaryPool + listOf(subText, infoText, summaryText))
            .filter { it.isNotBlank() }
            .distinct()
        val combinedText = allPool.joinToString(" ")
        val combinedLower = "$channel $combinedText ${actionsLower.joinToString(" ")}".lowercase()

        if (combinedLower.contains("location sharing") ||
            combinedLower.contains("sharing your location") ||
            combinedLower.contains("downloading")
        ) {
            return null
        }

        val isNavCandidate = isNavCategory ||
            (isOngoingEvent && (isKnownNavPkg || channel.contains("nav", ignoreCase = true) ||
                title.contains("navigat", ignoreCase = true) ||
                text.contains("directions", ignoreCase = true)))
        if (!isNavCandidate) return null

        val hasNavSignals = isNavCategory ||
            channel.contains("nav", ignoreCase = true) ||
            actionsLower.any { it.contains("exit") || it.contains("stop") || it.contains("end") } ||
            NAV_DISTANCE_REGEX.containsMatchIn(combinedText) ||
            NAV_ETA_REGEX.containsMatchIn(combinedText) ||
            combinedLower.contains("turn ") ||
            combinedLower.contains("head ") ||
            combinedLower.contains("keep ") ||
            combinedLower.contains("merge") ||
            combinedLower.contains("roundabout") ||
            combinedLower.contains("onto ") ||
            combinedLower.contains("toward ") ||
            combinedLower.contains("directions")
        if (!hasNavSignals) return null

        val appDisplayName = appLabel(pkg)
        val distanceMatch = primaryPool.firstNotNullOfOrNull { candidate ->
            NAV_DISTANCE_REGEX.find(candidate)?.value?.trim()
        } ?: allPool.firstNotNullOfOrNull { candidate ->
            NAV_DISTANCE_REGEX.find(candidate)?.value?.trim()
        }.orEmpty()

        val etaMatch = (listOf(subText, infoText, summaryText, text, title) + remoteTexts + textLines)
            .firstNotNullOfOrNull { candidate ->
                NAV_ETA_REGEX.find(candidate)?.value?.trim()
            }.orEmpty()

        val isNoiseLine: (String) -> Boolean = { line ->
            val low = line.trim().lowercase()
            low.isBlank() ||
                low == appDisplayName.lowercase() ||
                low == "maps" ||
                low == "google maps" ||
                low == "waze" ||
                low in actionTitleSet ||
                low.contains("exit navigation") ||
                low.contains("using your location") ||
                low == distanceMatch.lowercase() ||
                low == etaMatch.lowercase()
        }

        val orderedInstrCandidates = (listOf(text, bigText, title, bigTitle) + textLines + remoteTexts + listOf(ticker, subText))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val rawInstruction = orderedInstrCandidates.firstOrNull { line ->
            !isNoiseLine(line) && !line.lowercase().startsWith("eta")
        } ?: orderedInstrCandidates.firstOrNull { line ->
            !isNoiseLine(line)
        } ?: title.ifBlank { "Navigating" }

        val cleanedInstruction = rawInstruction
            .let { str ->
                if (distanceMatch.isNotBlank() && str.startsWith(distanceMatch, ignoreCase = true)) {
                    str.drop(distanceMatch.length).trimStart(' ', '-', '·', ':', ',')
                } else {
                    str
                }
            }
            .ifBlank { "Continue route" }

        val direction = inferNavigationDirection(
            "$title $bigTitle $text $bigText $ticker ${remoteTexts.joinToString(" ")}",
        )

        val compactDistance = distanceMatch.ifBlank {
            etaMatch.ifBlank {
                cleanedInstruction.take(14)
            }
        }

        return NavigationNotchState(
            key = sbn.key,
            appName = appDisplayName,
            distanceText = compactDistance,
            instruction = cleanedInstruction,
            etaText = etaMatch,
            direction = direction,
            actions = actionTitles,
            canOpen = notification.contentIntent != null,
        )
    }

    @Suppress("DEPRECATION")
    private fun extractExtraCharSequences(extras: Bundle): List<String> {
        val result = mutableListOf<String>()
        for (k in extras.keySet().orEmpty()) {
            if (k == Notification.EXTRA_TEMPLATE || k == "android.appInfo") continue
            val value = extras.get(k)
            when (value) {
                is CharSequence -> {
                    val s = value.toString().trim()
                    if (s.isNotBlank() && s.length <= 160) result.add(s)
                }
                is Array<*> -> {
                    value.forEach { elem ->
                        val s = (elem as? CharSequence)?.toString()?.trim()
                        if (!s.isNullOrBlank() && s.length <= 160) result.add(s)
                    }
                }
            }
        }
        return result.distinct()
    }

    @Suppress("DEPRECATION")
    private fun extractAllRemoteNotificationTexts(pkg: String, notification: Notification): List<String> {
        val remoteCtx = runCatching {
            createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrDefault(applicationContext)
        val themedRemoteCtx = android.view.ContextThemeWrapper(
            remoteCtx,
            android.R.style.Theme_DeviceDefault,
        )

        val viewsToInspect = mutableListOf<RemoteViews>()
        notification.bigContentView?.let { viewsToInspect.add(it) }
        notification.contentView?.let { viewsToInspect.add(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            notification.headsUpContentView?.let { viewsToInspect.add(it) }
            runCatching {
                val recovered = Notification.Builder.recoverBuilder(applicationContext, notification)
                recovered.createBigContentView()?.let { viewsToInspect.add(it) }
                recovered.createContentView()?.let { viewsToInspect.add(it) }
            }
        }

        val collected = linkedSetOf<String>()
        fun walk(view: View) {
            val desc = view.contentDescription?.toString()?.trim()
            if (view is TextView) {
                val txt = view.text?.toString()?.trim()
                if (!txt.isNullOrBlank()) collected.add(txt)
            }
            if (!desc.isNullOrBlank() && desc.length <= 120) {
                collected.add(desc)
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    walk(view.getChildAt(i))
                }
            }
        }

        for (rv in viewsToInspect) {
            val inflated = runCatching { rv.apply(themedRemoteCtx, FrameLayout(themedRemoteCtx)) }.getOrNull()
                ?: runCatching { rv.apply(remoteCtx, FrameLayout(remoteCtx)) }.getOrNull()
                ?: runCatching { rv.apply(applicationContext, FrameLayout(applicationContext)) }.getOrNull()
            if (inflated != null) {
                walk(inflated)
            }
        }
        return collected.toList()
    }

    private fun inferNavigationDirection(raw: String): NavigationTurnDirection {
        val lower = raw.lowercase()
        return when {
            lower.contains("u-turn") || lower.contains("uturn") || lower.contains("make a u") ->
                NavigationTurnDirection.UTURN
            lower.contains("roundabout") || lower.contains("rotary") || lower.contains("traffic circle") ->
                NavigationTurnDirection.ROUNDABOUT
            lower.contains("sharp left") -> NavigationTurnDirection.SHARP_LEFT
            lower.contains("sharp right") -> NavigationTurnDirection.SHARP_RIGHT
            lower.contains("slight left") || lower.contains("bear left") || lower.contains("keep left") ->
                NavigationTurnDirection.SLIGHT_LEFT
            lower.contains("slight right") || lower.contains("bear right") || lower.contains("keep right") ->
                NavigationTurnDirection.SLIGHT_RIGHT
            lower.contains("left") -> NavigationTurnDirection.LEFT
            lower.contains("right") -> NavigationTurnDirection.RIGHT
            lower.contains("merge") || lower.contains("ramp") || lower.contains("exit") ->
                NavigationTurnDirection.MERGE
            lower.contains("arrive") || lower.contains("destination") ->
                NavigationTurnDirection.ARRIVE
            else -> NavigationTurnDirection.STRAIGHT
        }
    }

    private fun parseLiveSystemActivity(
        sbn: StatusBarNotification,
        notification: Notification,
    ): LiveSystemActivityItem? {
        val pkg = sbn.packageName
        val extras = notification.extras ?: Bundle.EMPTY
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else {
            ""
        }
        val tag = sbn.tag.orEmpty()
        val isOngoingEvent = sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val actionTitles = notification.actions.orEmpty()
            .filter { it.remoteInputs.isNullOrEmpty() }
            .mapIndexedNotNull { idx, action ->
                val label = action.title?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                ClockActionLabel(index = idx, title = label)
            }
            .take(2)
        val combinedLower = "$pkg $title $text $subText $channel $tag".lowercase()

        // 1. Screen Recording
        val isScreenRecord = isOngoingEvent && (
            combinedLower.contains("screen record") ||
                combinedLower.contains("recording screen") ||
                combinedLower.contains("screen_record") ||
                combinedLower.contains("screen capture") ||
                combinedLower.contains("screenrecord")
            )
        if (isScreenRecord) {
            val showChrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
            val remoteChrono = extractRemoteClockInfo(pkg, notification)?.chronoAnchorEpochMs ?: 0L
            val anchor = when {
                remoteChrono > 0L -> remoteChrono
                showChrono && notification.`when` > 0L -> notification.`when`
                notification.`when` > 0L -> notification.`when`
                else -> sbn.postTime
            }
            return LiveSystemActivityItem(
                key = sbn.key,
                kind = LiveSystemActivityKind.SCREEN_RECORD,
                title = title.ifBlank { "Screen Recording" },
                subtitle = text.ifBlank { "Recording" },
                chronoAnchorEpochMs = anchor,
                actions = actionTitles,
                canOpen = notification.contentIntent != null,
            )
        }

        // 2. Mobile Hotspot
        val isHotspot = isOngoingEvent && (
            combinedLower.contains("hotspot") ||
                combinedLower.contains("tethering") ||
                combinedLower.contains("tether")
            )
        if (isHotspot) {
            return LiveSystemActivityItem(
                key = sbn.key,
                kind = LiveSystemActivityKind.HOTSPOT,
                title = title.ifBlank { "Mobile Hotspot" },
                subtitle = text.ifBlank { "Active" },
                actions = actionTitles,
                canOpen = notification.contentIntent != null,
            )
        }

        // 3. Active File Download / Progress
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = max > 0 || indeterminate || notification.category == Notification.CATEGORY_PROGRESS
        val isDownloadPkgOrText = pkg in DOWNLOAD_PACKAGES ||
            combinedLower.contains("downloading") ||
            (hasProgress && combinedLower.contains("download"))
        if (hasProgress && (isOngoingEvent || isDownloadPkgOrText) && (indeterminate || max == 0 || progress < max)) {
            if (isLocationNotification(sbn, notification)) return null
            val fraction = if (max > 0 && !indeterminate) (progress.toFloat() / max.toFloat()).coerceIn(0f, 1f) else null
            val pctLabel = if (fraction != null) "${(fraction * 100f).toInt()}%" else text.ifBlank { "Downloading" }
            return LiveSystemActivityItem(
                key = sbn.key,
                kind = LiveSystemActivityKind.DOWNLOAD,
                title = title.ifBlank { appLabel(pkg) },
                subtitle = pctLabel,
                progressFraction = fraction,
                isIndeterminate = indeterminate || (max <= 0),
                actions = actionTitles,
                canOpen = notification.contentIntent != null,
            )
        }

        return null
    }

    private fun manageSnoozePolling(hasActiveSnoozedItems: Boolean) {
        if (hasActiveSnoozedItems && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (snoozePollJob?.isActive != true) {
                snoozePollJob = serviceScope.launch {
                    while (isActive) {
                        delay(1500L)
                        syncAllNotifications()
                    }
                }
            }
        } else {
            snoozePollJob?.cancel()
            snoozePollJob = null
        }
    }

    private fun isCallNotification(sbn: StatusBarNotification, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return true
        val template = notification.extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (template.contains("CallStyle", ignoreCase = true)) return true
        if (sbn.packageName in CALL_PACKAGES) {
            val actionsLower = notification.actions.orEmpty().mapNotNull { it.title?.toString()?.lowercase() }
            if (actionsLower.any {
                    it.contains("answer") || it.contains("decline") || it.contains("hang up") ||
                        it.contains("end call") || it.contains("reject")
                }
            ) {
                return true
            }
        }
        return false
    }

    private fun isTextNotification(sbn: StatusBarNotification, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_MESSAGE) return true
        val template = notification.extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (template.contains("MessagingStyle", ignoreCase = true)) return true
        if (notification.extras?.containsKey(Notification.EXTRA_MESSAGES) == true) return true
        if (sbn.packageName in TEXT_PACKAGES) return true
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty().lowercase()
        } else {
            ""
        }
        return channel.contains("message") || channel.contains("sms") || channel.contains("chat")
    }

    @Suppress("DEPRECATION")
    private fun toNotchNotificationItem(sbn: StatusBarNotification, nowMs: Long): NotchNotificationItem? {
        val n = sbn.notification ?: return null
        val extras = n.extras ?: Bundle.EMPTY
        val appName = appLabel(sbn.packageName)
        val isCall = isCallNotification(sbn, n)

        val callPersonName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
            } else {
                extras.getParcelable(Notification.EXTRA_CALL_PERSON) as? Person
            }
            person?.name?.toString()?.trim()
        } else {
            null
        }

        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val rawBig = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val rawSub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val lastMsgBundleText = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.mapNotNull { it as? Bundle }
            ?.lastOrNull()
            ?.getCharSequence("text")
            ?.toString()
            ?.trim()

        val sender = callPersonName?.takeIf { it.isNotBlank() }
            ?: convTitle?.takeIf { it.isNotBlank() }
            ?: rawTitle?.takeIf { it.isNotBlank() }
            ?: appName

        val body = lastMsgBundleText?.takeIf { it.isNotBlank() }
            ?: rawBig?.takeIf { it.isNotBlank() }
            ?: rawText?.takeIf { it.isNotBlank() }
            ?: lines.lastOrNull()
            ?: rawSub?.takeIf { it.isNotBlank() }
            ?: if (isCall) "Active call" else appName

        if (sender.isBlank() && body.isBlank()) return null

        val kind = when {
            isCall -> NotchNotificationKind.CALL
            isTextNotification(sbn, n) ||
                n.category == Notification.CATEGORY_EMAIL ||
                n.category == Notification.CATEGORY_SOCIAL -> NotchNotificationKind.MESSAGE
            else -> NotchNotificationKind.SYSTEM
        }

        val callAnchorMs = if (isCall) {
            val showChrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
            val remoteChrono = if (showChrono) 0L else extractRemoteClockInfo(sbn.packageName, n)?.chronoAnchorEpochMs ?: 0L
            when {
                remoteChrono > 0L -> remoteChrono
                showChrono && n.`when` > 0L -> n.`when`
                else -> 0L
            }
        } else {
            0L
        }

        val allActions = n.actions.orEmpty()
        val actionLabels = allActions
            .filter { it.remoteInputs.isNullOrEmpty() }
            .mapIndexedNotNull { idx, action ->
                val title = action.title?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                ClockActionLabel(index = idx, title = title)
            }
            .take(3)
        val replyAction = allActions.firstOrNull { !it.remoteInputs.isNullOrEmpty() }
        val replyTitle = replyAction?.title?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: "Reply"

        return NotchNotificationItem(
            id = sbn.key.hashCode(),
            sender = sender,
            body = body,
            timeLabel = if (isCall) "Call" else formatRelativeTime(sbn.postTime, nowMs),
            kind = kind,
            systemKey = sbn.key,
            appName = appName,
            postTimeMs = sbn.postTime,
            actions = actionLabels,
            canOpen = n.contentIntent != null,
            callChronoAnchorEpochMs = callAnchorMs,
            canReply = replyAction != null,
            replyLabel = replyTitle,
        )
    }

    private fun formatRelativeTime(postTimeMs: Long, nowMs: Long): String {
        val diffMin = ((nowMs - postTimeMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "Now"
            diffMin < 60L -> "${diffMin}m"
            else -> "${diffMin / 60L}h"
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.'))

    @Suppress("DEPRECATION")
    private fun isSilentNotification(sbn: StatusBarNotification, notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return false
        if (sbn.isOngoing) return true

        val ranking = Ranking()
        val hasRanking = runCatching { currentRanking?.getRanking(sbn.key, ranking) == true }.getOrDefault(false)
        if (hasRanking) {
            if (ranking.isAmbient) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = ranking.channel
                if (channel != null) {
                    if (channel.importance <= NotificationManager.IMPORTANCE_LOW) return true
                    if (channel.sound == null) return true
                    return false
                }
                if (ranking.importance <= NotificationManager.IMPORTANCE_LOW) return true
            }
        }

        if (notification.priority < Notification.PRIORITY_DEFAULT) return true
        val hasDirectSound = notification.sound != null ||
            (notification.defaults and Notification.DEFAULT_SOUND) != 0
        return !hasDirectSound
    }

    private fun isLocationNotification(sbn: StatusBarNotification, notification: Notification): Boolean {
        val pkg = sbn.packageName
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().lowercase()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().lowercase()
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty().lowercase()
        } else {
            ""
        }

        if (notification.category == Notification.CATEGORY_NAVIGATION) return true
        if (pkg in LOCATION_PACKAGES && sbn.isOngoing) return true
        if (sbn.isOngoing && (
                channel.contains("nav") ||
                    channel.contains("location") ||
                    title.contains("navigat") ||
                    title.contains("sharing location") ||
                    text.contains("directions") ||
                    text.contains("using your location")
                )
        ) {
            return true
        }
        return false
    }

    private data class RemoteClockExtraction(
        val texts: List<String>,
        val chronoAnchorEpochMs: Long,
        val chronoCountDown: Boolean?,
        val chronoText: String,
    )

    @Suppress("DEPRECATION")
    private fun extractRemoteClockInfo(pkg: String, notification: Notification): RemoteClockExtraction? {
        val rv: RemoteViews = notification.bigContentView ?: notification.contentView ?: return null
        return runCatching {
            val remoteCtx = runCatching {
                createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
            }.getOrDefault(applicationContext)
            val container = FrameLayout(remoteCtx)
            val inflated = rv.apply(remoteCtx, container)
            val texts = mutableListOf<String>()
            var chronoAnchor = 0L
            var chronoCountDown: Boolean? = null
            var chronoText = ""

            fun walk(view: View) {
                when (view) {
                    is Chronometer -> {
                        val delta = view.base - SystemClock.elapsedRealtime()
                        chronoAnchor = System.currentTimeMillis() + delta
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            chronoCountDown = view.isCountDown
                        }
                        chronoText = view.text?.toString().orEmpty()
                    }
                    is TextView -> {
                        view.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
                    }
                }
                if (view is ViewGroup) {
                    for (i in 0 until view.childCount) {
                        walk(view.getChildAt(i))
                    }
                }
            }
            walk(inflated)
            RemoteClockExtraction(texts, chronoAnchor, chronoCountDown, chronoText)
        }.getOrNull()
    }

    private fun parseClockEntry(sbn: StatusBarNotification, notification: Notification): ClockEntry? {
        val pkg = sbn.packageName
        val extras = notification.extras ?: Bundle.EMPTY
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else {
            ""
        }
        val tag = sbn.tag.orEmpty()

        val showChrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val extraCountDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else {
            false
        }

        val isClockPkg = pkg in CLOCK_PACKAGES || pkg.contains("deskclock") || pkg.endsWith(".clock")
        val isAlarmCategory = notification.category == Notification.CATEGORY_ALARM
        if (!isClockPkg && !isAlarmCategory) return null

        val remoteInfo = extractRemoteClockInfo(pkg, notification)
        val remoteJoined = remoteInfo?.texts?.joinToString(" ").orEmpty()
        val actionTitles = notification.actions.orEmpty().mapNotNull { it.title?.toString() }
        val actionTitlesLower = actionTitles.map { it.lowercase() }

        val combinedLower = "$title $text $subText $bigText $channel $tag $remoteJoined ${actionTitlesLower.joinToString(" ")}".lowercase()

        val hasChrono = showChrono || (remoteInfo != null && remoteInfo.chronoAnchorEpochMs > 0L)
        val hasForegroundService = (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isOngoingEvent = sbn.isOngoing || (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

        val isTimer = extraCountDown ||
            remoteInfo?.chronoCountDown == true ||
            combinedLower.contains("timer") ||
            actionTitlesLower.any { it.contains("+1") || it.contains("add 1") }
        val isAlarm = !isTimer && (
            isAlarmCategory ||
                combinedLower.contains("alarm") ||
                combinedLower.contains("snooz") ||
                actionTitlesLower.any { it.contains("snooze") || it.contains("dismiss") }
            )
        val isStopwatchCandidate = !isTimer && !isAlarm && isClockPkg && (
            combinedLower.contains("stopwatch") ||
                actionTitlesLower.any { it.contains("lap") } ||
                hasChrono
            )

        val hasPauseAction = actionTitlesLower.any { it.contains("pause") }
        val hasResumeAction = actionTitlesLower.any { it.contains("resume") || it.contains("start") }
        val textSaysPaused = combinedLower.contains("paused")

        val isRunning = when {
            isAlarm -> hasChrono || notification.`when` > System.currentTimeMillis()
            hasResumeAction && !hasPauseAction -> false
            hasPauseAction -> true
            textSaysPaused -> false
            hasChrono -> true
            else -> false
        }

        // Only show Stopwatch when the Clock app is actively open/running in the background
        val isStopwatch = isStopwatchCandidate && isOngoingEvent && (isRunning || hasForegroundService)
        if (!isTimer && !isStopwatch && !isAlarm) return null

        val anchorMs = when {
            isRunning && remoteInfo != null && remoteInfo.chronoAnchorEpochMs > 0L -> remoteInfo.chronoAnchorEpochMs
            isRunning && (showChrono || isTimer || isAlarm) && notification.`when` > 0L -> notification.`when`
            else -> 0L
        }

        val allTextPool = "$title $text $bigText $subText ${remoteInfo?.chronoText.orEmpty()} $remoteJoined"
        val timeMatch = TIME_REGEX.find(allTextPool)?.value
            ?: DURATION_REGEX.find(allTextPool)?.value
            ?: ""
        val fallbackText = when {
            timeMatch.isNotBlank() -> timeMatch
            remoteInfo?.chronoText?.isNotBlank() == true -> remoteInfo.chronoText
            text.isNotBlank() -> text
            isAlarm -> "Alarm"
            isTimer -> "Timer"
            else -> "Stopwatch"
        }

        val type = when {
            isTimer -> ClockActivityType.TIMER
            isStopwatch -> ClockActivityType.STOPWATCH
            else -> ClockActivityType.ALARM
        }
        val cleanLabel = title.takeIf { it.isNotBlank() && !TIME_REGEX.matches(it.trim()) }
            ?: remoteInfo?.texts?.firstOrNull { !TIME_REGEX.matches(it) && it.length in 2..28 }
            ?: when (type) {
                ClockActivityType.TIMER -> "Timer"
                ClockActivityType.STOPWATCH -> "Stopwatch"
                ClockActivityType.ALARM -> "Alarm"
            }

        val actions = notification.actions.orEmpty().mapIndexedNotNull { idx, action ->
            val label = action.title?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            ClockActionLabel(index = idx, title = label)
        }

        return ClockEntry(
            key = sbn.key,
            type = type,
            label = cleanLabel,
            isRunning = isRunning,
            anchorEpochMs = anchorMs,
            fallbackText = fallbackText,
            actions = actions,
            canOpen = notification.contentIntent != null,
        )
    }
}
