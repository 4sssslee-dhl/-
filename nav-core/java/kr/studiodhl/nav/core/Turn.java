package kr.studiodhl.nav.core;
/** 티맵 회전 코드 → 말과 방향. 직진·출발·경유는 안내하지 않는다. */
public final class Turn {
    public static boolean shown(int t) { return (t >= 12 && t <= 19 && t != 15) || (t >= 125 && t <= 129) || t == 201 || (t >= 211 && t <= 218); }
    public static String name(int t) {
        switch (t) {
            case 12: return "좌회전"; case 13: return "우회전"; case 14: return "뒤로 돌기";
            case 16: return "왼쪽 뒤로"; case 17: return "왼쪽 앞으로"; case 18: return "오른쪽 앞으로"; case 19: return "오른쪽 뒤로";
            case 125: return "육교"; case 126: return "지하보도"; case 127: return "계단"; case 128: return "경사로"; case 129: return "계단·경사로"; case 218: return "엘리베이터";
            case 201: return "도착"; case 211: return "횡단보도 건너기"; case 212: case 214: case 215: return "왼쪽 횡단보도"; case 213: case 216: case 217: return "오른쪽 횡단보도";
            default: return "직진";
        }
    }
    /** 0 = 앞, 90 = 오른쪽 */
    public static int angle(int t) {
        switch (t) { case 12: case 212: return -90; case 13: case 213: return 90; case 14: return 180; case 16: case 214: return -120; case 17: case 215: return -60; case 18: case 216: return 60; case 19: case 217: return 120; default: return 0; }
    }
    public static boolean cross(int t) { return t >= 211 && t <= 217; }
    public static boolean stairs(int t) { return t >= 125 && t <= 129 || t == 218; }
}
