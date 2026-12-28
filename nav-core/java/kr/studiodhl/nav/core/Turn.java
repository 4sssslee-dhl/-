package kr.studiodhl.nav.core;
/** 티맵 회전 코드 → 말과 방향. 직진·출발·경유는 안내하지 않는다. */
public final class Turn {
    public static boolean shown(int t) { return (t >= 12 && t <= 19) || t == 43 || t == 44 || (t >= 101 && t <= 106) || (t >= 111 && t <= 120) || t == 123 || t == 124 || (t >= 131 && t <= 142) || (t >= 125 && t <= 129) || t == 201 || (t >= 211 && t <= 218); }
    public static String name(int t) {
        if (t >= 131 && t <= 142) return "로터리 " + (t - 130) + "시 방향";
        switch (t) {
            case 12: return "좌회전"; case 13: return "우회전"; case 14: return "유턴"; case 15: return "P턴"; case 43: case 117: return "오른쪽 길"; case 44: case 118: return "왼쪽 길";
            case 101: return "오른쪽 고속도로 입구"; case 102: return "왼쪽 고속도로 입구"; case 103: return "고속도로 입구"; case 104: return "오른쪽 고속도로 출구"; case 105: return "왼쪽 고속도로 출구"; case 106: return "고속도로 출구";
            case 111: return "오른쪽 도시고속 입구"; case 112: return "왼쪽 도시고속 입구"; case 113: return "도시고속 입구"; case 114: return "오른쪽 도시고속 출구"; case 115: return "왼쪽 도시고속 출구"; case 116: return "도시고속 출구";
            case 119: return "지하차도 진입"; case 120: return "고가도로 진입"; case 123: return "지하차도 옆길"; case 124: return "고가도로 옆길";
            case 16: return "왼쪽 뒤로"; case 17: return "왼쪽 앞으로"; case 18: return "오른쪽 앞으로"; case 19: return "오른쪽 뒤로";
            case 125: return "육교"; case 126: return "지하보도"; case 127: return "계단"; case 128: return "경사로"; case 129: return "계단·경사로"; case 218: return "엘리베이터";
            case 201: return "도착"; case 211: return "횡단보도 건너기"; case 212: case 214: case 215: return "왼쪽 횡단보도"; case 213: case 216: case 217: return "오른쪽 횡단보도";
            default: return "직진";
        }
    }
    /** 0 = 앞, 90 = 오른쪽 */
    public static int angle(int t) {
        if (t >= 131 && t <= 142) { int a = (t - 130) * 30; return a > 180 ? a - 360 : a == 360 ? 0 : a; }
        switch (t) { case 43: case 101: case 104: case 111: case 114: case 117: case 123: case 124: return 40; case 44: case 102: case 105: case 112: case 115: case 118: return -40; case 15: return 180;
            case 12: case 212: return -90; case 13: case 213: return 90; case 14: return 180; case 16: case 214: return -120; case 17: case 215: return -60; case 18: case 216: return 60; case 19: case 217: return 120; default: return 0; }
    }
    public static boolean cross(int t) { return t >= 211 && t <= 217; }
    public static boolean stairs(int t) { return t >= 125 && t <= 129 || t == 218; }
}
