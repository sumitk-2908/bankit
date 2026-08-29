package `in`.bankit.app.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.money.ingestion.NotificationFinanceParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BankitNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        val packageName = sbn.packageName ?: return

        // 1. Strict package allowlist check
        if (!NotificationFinanceParser.isAllowedPackage(packageName)) {
            // Discard immediately without inspection or retention
            return
        }

        // 2. Extract notification texts
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val combinedText = bigText ?: text

        // 3. Parse in-memory financial data
        val parsed =
            NotificationFinanceParser.parseNotification(
                packageName = packageName,
                title = title,
                text = combinedText,
                timestampEpochMillis = sbn.postTime,
            )

        // 4. If financial, stage in memory
        if (parsed != null) {
            stageNotification(parsed)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isListenerConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isListenerConnected.value = false
    }

    companion object {
        private val _isListenerConnected = MutableStateFlow(false)
        val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

        private val _stagedNotifications = MutableStateFlow<List<ParsedRecord>>(emptyList())
        val stagedNotifications: StateFlow<List<ParsedRecord>> = _stagedNotifications.asStateFlow()

        fun stageNotification(record: ParsedRecord) {
            val current = _stagedNotifications.value.toMutableList()
            // Deduplicate in memory by rawContent
            if (current.none { it.rawContent == record.rawContent }) {
                current.add(0, record)
                if (current.size > 50) {
                    current.removeAt(current.size - 1)
                }
                _stagedNotifications.value = current
            }
        }

        fun removeStagedNotification(index: Int) {
            val current = _stagedNotifications.value.toMutableList()
            if (index in current.indices) {
                current.removeAt(index)
                _stagedNotifications.value = current
            }
        }

        fun clearStagedNotifications() {
            _stagedNotifications.value = emptyList()
        }
    }
}
