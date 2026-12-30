package local.pico.power;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

final class Appearance {
    static final int BACKGROUND = 0xfff7faf6;
    static final int SURFACE = 0xffedf4ee;
    static final int LINE = 0xffd4e2d8;
    static final int TEXT = 0xff182d26;
    static final int MUTED = 0xff4d655b;
    static final int MINT = 0xff176b51;
    static final int AMBER = 0xff96481e;
    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface DISPLAY = Typeface.create("sans-serif-light", Typeface.NORMAL);

    private Appearance() {}

    static GradientDrawable surface(int color, int border, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setStroke(1, border);
        drawable.setCornerRadius(radius);
        return drawable;
    }

}
