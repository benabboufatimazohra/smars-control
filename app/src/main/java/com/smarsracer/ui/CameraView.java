package com.smarsracer.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import com.smarsracer.robot.Target;

/** What the robot sees, with a frame around the red object that it follows. */
public class CameraView extends View {
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RobotArt art = new RobotArt();
    private final RectF place = new RectF();
    private Bitmap image;
    private Target target;
    private boolean whole = false;
    private boolean faded = false;

    public CameraView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setImage(Bitmap image) {
        this.image = image;
        invalidate();
    }

    public boolean hasImage() {
        return image != null;
    }

    public void setTarget(Target target) {
        this.target = target;
        invalidate();
    }

    /** true: the whole image with empty sides; false: the image fills the screen. */
    public void setWhole(boolean whole) {
        this.whole = whole;
        invalidate();
    }

    /** The image is old because the link is lost. */
    public void setFaded(boolean faded) {
        this.faded = faded;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Palette.SKY);
        if (image == null) return;
        float sx = getWidth() / (float) image.getWidth();
        float sy = getHeight() / (float) image.getHeight();
        float k = whole ? Math.min(sx, sy) : Math.max(sx, sy);
        float w = image.getWidth() * k;
        float h = image.getHeight() * k;
        place.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
        c.drawBitmap(image, null, place, photo);
        if (faded) c.drawColor(Palette.alpha(Palette.SKY, 0.7f));
        if (target != null) drawTarget(c);
    }

    private void drawTarget(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float x1 = place.left + target.x * place.width() - 6 * d;
        float y1 = place.top + target.y * place.height() - 6 * d;
        float x2 = x1 + target.w * place.width() + 12 * d;
        float y2 = y1 + target.h * place.height() + 12 * d;
        float k = Math.min(20 * d, (x2 - x1) / 3);
        corner(c, x1, y1, k, k, d);
        corner(c, x1, y2, k, -k, d);
        corner(c, x2, y1, -k, k, d);
        corner(c, x2, y2, -k, -k, d);
    }

    private void corner(Canvas c, float x, float y, float dx, float dy, float d) {
        art.line(c, x, y, x + dx, y, 4 * d, Palette.WHITE);
        art.line(c, x, y, x, y + dy, 4 * d, Palette.WHITE);
    }
}
