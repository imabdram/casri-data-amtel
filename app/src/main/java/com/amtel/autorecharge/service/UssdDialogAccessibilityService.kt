package com.amtel.autorecharge.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.amtel.autorecharge.domain.usecase.UssdDialogConfirmer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reads the phone app's USSD response dialog while a recharge is armed, reports the text
 * to [UssdDialogConfirmer] so the transaction can be confirmed or failed before the 913
 * SMS arrives, and then clicks OK to close the dialog.
 *
 * The service ignores every event until the recharge queue arms a transaction. It never
 * clicks a button for an unarmed dialog or for our own app windows.
 */
@AndroidEntryPoint
class UssdDialogAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var confirmer: UssdDialogConfirmer

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var handling = false
    private var lastText = ""
    private var lastTextAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || handling) return
        if (!confirmer.isArmed()) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return
        val root = rootInActiveWindow ?: return
        val text = collectText(root)
        if (text.isBlank()) return
        val now = System.currentTimeMillis()
        if (text == lastText && now - lastTextAt < DUPLICATE_WINDOW_MS) return
        lastText = text
        lastTextAt = now
        handling = true
        scope.launch {
            try {
                val shouldClick = runCatching {
                    confirmer.handleDialogText(text, packageName)
                }.getOrDefault(false)
                if (shouldClick) clickOk()
            } finally {
                handling = false
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun collectText(root: AccessibilityNodeInfo?): String {
        val builder = StringBuilder()
        val seen = HashSet<String>()
        var visited = 0
        fun visit(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= MAX_NODES || builder.length >= MAX_CHARS) return
            visited++
            for (piece in listOfNotNull(node.text?.toString(), node.contentDescription?.toString())) {
                val clean = piece.trim()
                if (clean.isNotEmpty() && seen.add(clean)) {
                    if (builder.isNotEmpty()) builder.append(' ')
                    builder.append(clean)
                }
            }
            for (index in 0 until node.childCount) {
                visit(node.getChild(index))
            }
        }
        visit(root)
        return builder.toString().take(MAX_CHARS)
    }

    private fun clickOk() {
        val root = rootInActiveWindow ?: return
        val target = findButtonByLabels(root, OK_LABELS) ?: return
        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
        var parent = target.parent
        while (parent != null) {
            if (parent.isClickable &&
                parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) return
            parent = parent.parent
        }
    }

    private fun findButtonByLabels(
        root: AccessibilityNodeInfo,
        labels: Set<String>
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            val label = (node.text ?: node.contentDescription)
                ?.toString()
                ?.trim()
                ?.lowercase()
            if (label != null && label in labels) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { queue.add(it) }
            }
        }
        return null
    }

    private companion object {
        const val MAX_NODES = 150
        const val MAX_CHARS = 2000
        const val DUPLICATE_WINDOW_MS = 1_000L
        val OK_LABELS = setOf("ok", "close", "got it", "dismiss", "accept")
    }
}
