package kr.studiodhl.radio.core;
/** 그리기 도구. level: 0 흐림, 1 보통, 2 밝음, 3 아주 흐림. 선 끝은 둥글다. */
public interface Pen {
    int LEFT = 0, CENTER = 1, RIGHT = 2;
    float width(String s, float size, boolean bold);
    void text(String s, float x, float y, float size, boolean bold, int align, int level);
    void line(float x1, float y1, float x2, float y2, float thick, int level);
    /** 뒤를 검게(투명하게) 지운다 */
    void clear(float x, float y, float w, float h);
}
