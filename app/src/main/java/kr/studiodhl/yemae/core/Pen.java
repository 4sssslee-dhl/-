package kr.studiodhl.yemae.core;
/** 그리기 도구. 안경에서는 Canvas, 시험에서는 PC 이미지로 연결된다. level: 0 흐림, 1 보통, 2 밝음 */
public interface Pen {
    int LEFT = 0, CENTER = 1, RIGHT = 2;
    float width(String s, float size, boolean bold);
    void text(String s, float x, float y, float size, boolean bold, int align, int level);
    void box(float x, float y, float w, float h, boolean fill, int level);
    void line(float x1, float y1, float x2, float y2, float thick, int level);
}
