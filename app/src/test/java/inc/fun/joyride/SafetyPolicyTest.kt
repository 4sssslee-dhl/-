package inc.`fun`.joyride

import inc.`fun`.joyride.skydive.SafetyPolicy as P
import org.junit.Assert.*
import org.junit.Test

class SafetyPolicyTest {
    @Test fun dangerousButtonsAreRefused() {
        for (s in listOf("결제하기", "12,000원 결제", "송금", "보내기", "전송", "주문하기", "삭제", "게시", "동의하고 계속",
            "결재 승인", "전화 걸기", "예매하기", "Send", "Buy now", "Place order", "Delete", "Sign out"))
            assertNotNull(s, P.riskyWord(s))
    }
    @Test fun ordinaryButtonsAreAllowed() {
        for (s in listOf("재생", "일시중지", "검색", "뒤로", "길찾기", "예매율", "전기차 충전소", "홈", "새 노트", "Play",
            "Search", "Sender", "Payload", "Display", "가".repeat(41) + "결제"))
            assertNull(s, P.riskyWord(s))
    }
    @Test fun buttonIds() {
        for (s in listOf("com.x:id/btn_send", "com.x:id/sendButton", "com.x:id/pay_now")) assertNotNull(s, P.riskyId(s))
        for (s in listOf("com.x:id/player_view", "com.x:id/sender_name", "com.x:id/search")) assertNull(s, P.riskyId(s))
    }
    @Test fun financeAndSystemAppsStayLocked() {
        for (s in listOf("viva.republica.toss", "com.kakaobank.channel", "com.kakaopay.app", "com.samsung.android.spay",
            "com.kbstar.kbbank", "com.android.settings", "com.android.vending", "com.google.android.apps.authenticator2"))
            assertTrue(s, P.locked(s))
        assertTrue(P.locked("a.b", "우리은행")); assertTrue(P.locked("a.b", "네이버페이"))
        for (s in listOf("com.google.android.youtube", "com.nhn.android.nmap", "net.daum.android.map",
            "com.skt.tmap.ku", "com.samsung.android.app.notes", "com.sec.android.app.launcher"))
            assertFalse(s, P.locked(s))
        assertFalse(P.locked("com.facebook.katana", "페이스북"))
    }
    @Test fun enterNeverSends() {
        assertTrue(P.enterAllowed(3, "")); assertTrue(P.enterAllowed(2, "com.android.chrome:id/url_bar"))
        for (action in listOf(0, 1, 4, 6)) assertFalse(P.enterAllowed(action, "com.x:id/search"))
        assertFalse(P.enterAllowed(2, "com.x:id/amount"))
    }
    @Test fun privateFields() {
        for (s in listOf("비밀번호", "인증번호 6자리", "카드 번호", "CVC", "otp_input", "card_number"))
            assertTrue(s, P.sensitiveField(null, s))
        for (s in listOf("검색어를 입력하세요", "제목", "shipping", null)) assertFalse(P.sensitiveField(s))
    }
    @Test fun onlyLongVerticalScrollSkipsButtonCheck() {
        assertTrue(P.pageScroll(false, 0, -400, 1200))
        assertFalse(P.pageScroll(true, 0, -400, 1200))
        assertFalse(P.pageScroll(false, 300, 0, 1200))
        assertFalse(P.pageScroll(false, 0, 3, 1200))
    }
    @Test fun neutralConfirmation() {
        assertTrue(P.neutralConfirm(" 확인 ")); assertTrue(P.neutralConfirm("OK")); assertFalse(P.neutralConfirm("확인 방법"))
    }
}
