package inc.`fun`.joyride.skydive

/** Pure safety rules, free of Android types so they can be tested on any computer. */
internal object SafetyPolicy {
    const val MAX_REFUSALS = 5
    private const val MAX_LABEL = 40

    private val lockedPackage = Regex(
        "bank|pay|wallet|card|finance|securities|stock|invest|insurance|(^|\\.)otp|authenticator|toss|" +
            "viva\\.republica|kbstar|shinhan|nonghyup|(^|\\.)ibk|bithumb|upbit|dunamu|coin|samsungpass|password|" +
            "bitwarden|lastpass|packageinstaller|permissioncontroller|com\\.android\\.settings|" +
            "com\\.android\\.systemui|com\\.android\\.vending|samsungapps", RegexOption.IGNORE_CASE)
    private val lockedLabel = Regex(
        "은행|뱅크|뱅킹|페이(?!스|지)|증권|카드|보험|인증|토스|지갑|비밀번호|결제|\\bOTP\\b|\\bbank|\\bpay\\b|wallet",
        RegexOption.IGNORE_CASE)

    /** These apps stay hidden even if they were somehow added to the allowed list. */
    fun locked(pkg: String, label: String = "") =
        lockedPackage.containsMatchIn(pkg) || lockedLabel.containsMatchIn(label)

    private val riskyKorean = Regex(
        "결제|송금|이체|입금|출금|충전(?!소)|구매|구입|주문|예매(?!율)|예약|보내기|전송|발송|게시|올리기|업로드|공유|" +
            "등록|제출|신청|가입|삭제|제거|지우기|비우기|초기화|탈퇴|해지|동의|승인|허용|결재|서명|계약|전화|통화|설치|로그아웃")
    private val riskyEnglish = Regex(
        "\\b(pay|buy|purchase|order|checkout|send|post|publish|submit|share|delete|remove|erase|reset|" +
            "transfer|agree|accept|allow|approve|sign|call|install|uninstall|log ?out|sign ?out)\\b",
        RegexOption.IGNORE_CASE)
    private val riskyId = setOf("send", "pay", "payment", "purchase", "buy", "checkout", "submit", "delete",
        "remove", "transfer", "publish", "post", "approve", "call")
    private val neutral = Regex("^(확인|예|네|완료|계속|다음|진행|ok|okay|yes|done|continue|confirm|next)$",
        RegexOption.IGNORE_CASE)

    /** The dangerous word in a button label, or null. Long text is content, not a button. */
    fun riskyWord(label: String): String? {
        val text = label.trim()
        if (text.isEmpty() || text.length > MAX_LABEL) return null
        return (riskyKorean.find(text) ?: riskyEnglish.find(text))?.value
    }

    fun riskyId(viewId: String): String? = viewId.substringAfterLast('/')
        .replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase().split('_', '-', '.')
        .firstOrNull { it in riskyId }

    /** "OK" is only dangerous when the surrounding screen is about something dangerous. */
    fun neutralConfirm(label: String) = neutral.matches(label.trim())

    private val sensitiveField = Regex(
        "비밀번호|암호|인증\\s*번호|인증\\s*코드|카드\\s*번호|계좌\\s*번호|주민|여권|유효\\s*기간|\\b(cvc|cvv|otp|pin|passcode|password)\\b|" +
            "card.?number|account.?number|verification.?code", RegexOption.IGNORE_CASE)
    fun sensitiveField(vararg labels: String?) = labels.any {
        it != null && it.length <= 120 && sensitiveField.containsMatchIn(it.replace('_', ' '))
    }

    /** Enter may search or change fields. It may not send, finish or submit. */
    fun enterAllowed(imeAction: Int, viewId: String): Boolean = when (imeAction) {
        3, 5, 7 -> true // search, next, previous
        2 -> listOf("url_bar", "location_bar", "address_bar", "search").any { it in viewId.lowercase() }
        else -> false
    }

    /** A vertical page scroll cannot press the button under its first touch. */
    fun pageScroll(pointerDrag: Boolean, dx: Int, dy: Int, height: Int): Boolean {
        val rise = kotlin.math.abs(dy)
        return !pointerDrag && rise > kotlin.math.abs(dx) && rise * 20 >= height
    }
}
