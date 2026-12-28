package com.bonefracture.practice;

/** How good the student's answer is, from the overlap (IoU) with the correct box. */
public enum Verdict {
    CORRECT, CLOSE, WRONG;

    private static final float CORRECT_FROM = 0.5f;
    private static final float CLOSE_FROM = 0.3f;

    public static Verdict forOverlap(float overlap) {
        if (overlap >= CORRECT_FROM) {
            return CORRECT;
        }
        return overlap >= CLOSE_FROM ? CLOSE : WRONG;
    }
}
