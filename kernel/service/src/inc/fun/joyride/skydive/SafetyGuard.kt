package inc.`fun`.joyride.skydive

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import inc.`fun`.joyride.SafetySettings
import org.json.JSONObject

/** Decides what the AI may see and press. Anything it cannot identify is refused. Main thread only. */
internal class SafetyGuard(private val ax: SkydiveWindows) {
    private val settings = SafetySettings(ax)

    /** Why the current screen must stay private, or null. Checks split screen and pop-up windows too. */
    fun hiddenReason(windows: List<AccessibilityWindowInfo>, focused: Int, pkg: String,
                     field: AccessibilityNodeInfo?): String? {
        if (!settings.visible(pkg)) return settings.label(pkg)
        for (window in windows) {
            if (window.id == focused || window.displayId != 0 ||
                window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val other = window.root?.packageName?.toString() ?: return "확인되지 않은 창"
            if (!settings.visible(other)) return settings.label(other)
        }
        if (field != null && SafetyPolicy.sensitiveField(field.hintText?.toString(),
                field.contentDescription?.toString(), field.viewIdResourceName?.substringAfterLast('/')))
            return "민감한 입력칸"
        return null
    }

    /** Why this action is refused, or null. */
    fun refusal(method: String, p: JSONObject, target: SkydiveWindows.Target, screen: Rect,
                width: Int, height: Int): String? = when (method) {
        "click" -> press(target, screen, p.optInt("x", -1) * screen.width() / width,
            p.optInt("y", -1) * screen.height() / height)
        "drag" -> {
            val phase = p.optString("phase")
            val scroll = phase.isEmpty() && SafetyPolicy.pageScroll(p.optBoolean("pointer_drag"),
                p.optInt("to_x") - p.optInt("from_x"), p.optInt("to_y") - p.optInt("from_y"), height)
            if (phase == "move" || phase == "up" || scroll) null
            else press(target, screen, p.optInt("x", p.optInt("from_x", -1)) * screen.width() / width,
                p.optInt("y", p.optInt("from_y", -1)) * screen.height() / height)
        }
        "press_key" -> {
            val key = p.optString("key").substringAfterLast('+').lowercase()
            if (key != "enter" && key != "return") null else {
                val action = (ax.inputMethod?.currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                if (SafetyPolicy.enterAllowed(action, target.editor?.viewIdResourceName.orEmpty())) null else "엔터(전송)"
            }
        }
        else -> null
    }

    private fun press(target: SkydiveWindows.Target, screen: Rect, x: Int, y: Int): String? {
        val all = ax.windows
        val bounds = Rect()
        for (window in all) {
            window.getBoundsInScreen(bounds)
            if (!bounds.contains(x, y)) continue
            if (window.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return "키보드"
            // Notifications can carry buttons. Keep the navigation bar at the bottom usable.
            val small = bounds.width().toLong() * bounds.height() * 2 < screen.width().toLong() * screen.height()
            if (window.type == AccessibilityWindowInfo.TYPE_SYSTEM && small && y < screen.top + screen.height() * 9 / 10)
                return "알림"
        }
        val root = all.firstOrNull { it.id == target.id }?.root ?: return "확인되지 않은 버튼"
        val hits = mutableListOf<AccessibilityNodeInfo>()
        if (!collect(root, x, y, hits)) return "확인되지 않은 버튼"

        val names = mutableListOf<String>()
        val screenArea = screen.width().toLong() * screen.height()
        for (node in hits) {
            node.getBoundsInScreen(bounds)
            val area = bounds.width().toLong() * bounds.height()
            // A whole page can be clickable. Its other contents don't describe this button.
            if (area * 6 > screenArea) continue
            node.viewIdResourceName?.let { SafetyPolicy.riskyId(it) }?.let { return it }
            names += labels(node)
            if (node.isClickable) walk(node, 40) { names += labels(it); false }
        }
        names.firstNotNullOfOrNull { SafetyPolicy.riskyWord(it) }?.let { return it }
        if (names.any { SafetyPolicy.neutralConfirm(it) }) {
            var word: String? = null
            // Read headings and sentences here, because the dialog text explains the button.
            val complete = walk(root, 600) { node ->
                word = labels(node).firstNotNullOfOrNull { text ->
                    text.chunked(40).firstNotNullOfOrNull { SafetyPolicy.riskyWord(it) }
                }
                word != null
            }
            if (word != null) return "$word 확인"
            if (!complete) return "확인되지 않은 버튼"
        }
        // An unnamed icon beside a text box is often Send.
        val editor = target.editor
        if (names.isEmpty() && editor != null && hits.none { it.isEditable }) return "이름 없는 버튼"
        return null
    }

    private fun labels(node: AccessibilityNodeInfo): List<String> =
        if (node.isEditable) emptyList()
        else listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).filter { it.isNotBlank() }

    /** Every node under the finger, including overlapping siblings. False if the tree is too large to check. */
    private fun collect(root: AccessibilityNodeInfo, x: Int, y: Int, out: MutableList<AccessibilityNodeInfo>): Boolean {
        val pending = ArrayDeque(listOf(root))
        val bounds = Rect()
        var budget = 1500
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            out += node
            for (i in 0 until node.childCount) {
                if (--budget < 0) return false
                val child = node.getChild(i) ?: continue
                child.getBoundsInScreen(bounds)
                if (child.isVisibleToUser && bounds.contains(x, y)) pending.addLast(child)
            }
        }
        return true
    }

    /** Visits descendants until [visit] returns true. False if the budget ran out first. */
    private fun walk(root: AccessibilityNodeInfo, limit: Int, visit: (AccessibilityNodeInfo) -> Boolean): Boolean {
        val pending = ArrayDeque(listOf(root))
        var budget = limit
        while (pending.isNotEmpty()) {
            if (--budget < 0) return false
            val node = pending.removeFirst()
            if (visit(node)) return true
            for (i in 0 until node.childCount) node.getChild(i)?.let(pending::addLast)
        }
        return true
    }
}
