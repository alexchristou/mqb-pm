package com.mqbcoding.stats;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * The backgrounds that the app draws itself, each for the dark and for the light. They are sharp on every
 * screen, and quiet enough for white or black text to be read on top of them.
 */
final class GroundArt extends Drawable {
    static final List<String> NAMES = Arrays.asList("ground_carbon", "ground_metal", "ground_quilt", "ground_mesh",
            "ground_green", "ground_red", "ground_stripes", "ground_dusk", "ground_contour", "ground_aurora");
    /** Everything is drawn on a ground this high. The width depends on the screen. */
    private static final int HEIGHT = 480, WIDTH = 800;

    private final String mName;
    private final boolean mDay;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mCopy = new Paint(Paint.FILTER_BITMAP_FLAG);
    /** Drawn once for a size, because the gauges on top move all the time. */
    private Bitmap mPicture;

    private GroundArt(String name, boolean day) {
        mName = name;
        mDay = day;
    }

    /** Null for the names of pictures. */
    @Nullable
    static GroundArt of(String name, boolean day) {
        return NAMES.contains(name) ? new GroundArt(name, day) : null;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect at = getBounds();
        if (at.isEmpty()) {
            return;
        }
        if (mPicture == null || mPicture.getWidth() != at.width() || mPicture.getHeight() != at.height()) {
            mPicture = picture(at.width(), at.height());
        }
        canvas.drawBitmap(mPicture, at.left, at.top, mCopy);
    }

    private Bitmap picture(int width, int height) {
        Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(picture);
        float scale = height / (float) HEIGHT;
        canvas.scale(scale, scale);
        paint(canvas, width / scale);
        grain(picture);
        return picture;
    }

    /** Without it, soft light on a dark ground shows rings. */
    private static void grain(Bitmap picture) {
        int width = picture.getWidth();
        int[] row = new int[width];
        int seed = 1;
        for (int y = 0; y < picture.getHeight(); y++) {
            picture.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width; x++) {
                seed = seed * 1103515245 + 12345;
                int add = (seed >>> 16) % 3 - 1;
                int c = row[x];
                row[x] = 0xFF000000 | near((c >> 16 & 255) + add) << 16 | near((c >> 8 & 255) + add) << 8 | near((c & 255) + add);
            }
            picture.setPixels(row, 0, width, 0, y, width, 1);
        }
    }

    private static int near(int part) {
        return Math.max(0, Math.min(255, part));
    }

    private int pick(int night, int day) {
        return mDay ? day : night;
    }

    private void paint(Canvas canvas, float w) {
        switch (mName) {
            case "ground_carbon":
                carbon(canvas, w);
                break;
            case "ground_metal":
                metal(canvas, w);
                break;
            case "ground_quilt":
                quilt(canvas, w);
                break;
            case "ground_mesh":
                mesh(canvas, w);
                break;
            case "ground_green":
                green(canvas, w);
                break;
            case "ground_red":
                red(canvas, w);
                break;
            case "ground_stripes":
                stripes(canvas, w);
                break;
            case "ground_dusk":
                dusk(canvas, w);
                break;
            case "ground_contour":
                contour(canvas, w);
                break;
            default:
                aurora(canvas, w);
        }
    }

    private void fill(int colour) {
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(colour);
    }

    private void line(int colour, float width) {
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(width);
        mPaint.setColor(colour);
    }

    /** Light round one place over the whole ground. */
    private void glow(Canvas canvas, float w, float x, float y, float radius, int middle, int edge) {
        fill(0xFF000000);
        mPaint.setShader(new RadialGradient(x, y, radius, middle, edge, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, HEIGHT, mPaint);
        mPaint.setShader(null);
    }

    private void down(Canvas canvas, float w, int... colours) {
        fill(0xFF000000);
        mPaint.setShader(new LinearGradient(0, 0, 0, HEIGHT, colours, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, HEIGHT, mPaint);
        mPaint.setShader(null);
    }

    /** Darker, or by day whiter, towards the corners. */
    private void corners(Canvas canvas, float w, int strength) {
        int edge = pick(0x000000, 0xFFFFFF);
        glow(canvas, w, w / 2, HEIGHT * 0.42f, w * 0.62f, edge, ColorUtils.setAlphaComponent(edge, strength));
    }

    private void carbon(Canvas canvas, float w) {
        canvas.drawColor(pick(0xFF0A0B0C, 0xFFD3D8DC));
        float cell = 8;
        for (int j = 0; j * cell < HEIGHT; j++) {
            for (int i = 0; i * cell < w; i++) {
                float x = i * cell, y = j * cell;
                boolean across = ((i + j) & 3) < 2;
                fill(across ? pick(0xFF24282B, 0xFFE9ECEE) : pick(0xFF15181A, 0xFFDDE1E4));
                canvas.drawRect(x + 0.5f, y + 0.5f, x + cell - 0.5f, y + cell - 0.5f, mPaint);
                fill(across ? pick(0xFF2E3337, 0xFFF1F3F5) : pick(0xFF1B1F21, 0xFFE4E7EA));
                if (across) {
                    canvas.drawRect(x + 0.5f, y + 2.5f, x + cell - 0.5f, y + 4.5f, mPaint);
                } else {
                    canvas.drawRect(x + 2.5f, y + 0.5f, x + 4.5f, y + cell - 0.5f, mPaint);
                }
            }
        }
        corners(canvas, w, 200);
    }

    private void metal(Canvas canvas, float w) {
        down(canvas, w, pick(0xFF1C2023, 0xFFDDE1E4), pick(0xFF30363A, 0xFFF1F3F4), pick(0xFF1F2427, 0xFFDFE3E6), pick(0xFF0E1113, 0xFFCFD5D9));
        Random random = new Random(7);
        for (int i = 0; i < 1500; i++) {
            float y = random.nextFloat() * HEIGHT;
            float x = random.nextFloat() * w * 1.4f - w * 0.4f;
            line(ColorUtils.setAlphaComponent(random.nextBoolean() ? 0xFFFFFF : 0x000000, 5 + random.nextInt(pick(11, 14))), 0.8f);
            canvas.drawLine(x, y, x + w * (0.15f + random.nextFloat() * 0.5f), y, mPaint);
        }
    }

    private void quilt(Canvas canvas, float w) {
        canvas.drawColor(pick(0xFF121110, 0xFFE4DED4));
        float a = 50, b = 34;
        Path cell = new Path();
        for (int j = -1; j * b < HEIGHT + b; j++) {
            for (int i = -1; i * a * 2 < w + 2 * a; i++) {
                float x = i * a * 2 + ((j & 1) == 0 ? 0 : a), y = j * b;
                cell.rewind();
                cell.moveTo(x, y - b);
                cell.lineTo(x + a, y);
                cell.lineTo(x, y + b);
                cell.lineTo(x - a, y);
                cell.close();
                fill(0xFF000000);
                mPaint.setShader(new RadialGradient(x, y - 8, a, pick(0xFF2C2927, 0xFFF6F2EB), pick(0xFF0F0E0D, 0xFFD9D2C6), Shader.TileMode.CLAMP));
                canvas.drawPath(cell, mPaint);
                line(pick(0xFF080707, 0xFFC4BBAC), 2);
                canvas.drawPath(cell, mPaint);
            }
        }
        line(pick(0xFF5A4A3A, 0xFFB5A48B), 1.2f);
        mPaint.setPathEffect(new android.graphics.DashPathEffect(new float[]{5, 4}, 0));
        float reach = HEIGHT * a / b;
        for (float x = -reach - a; x < w + reach + a; x += 2 * a) {
            float start = Math.round(x / (2 * a)) * 2 * a + a;
            canvas.drawLine(start + 3, 0, start + 3 + reach, HEIGHT, mPaint);
            canvas.drawLine(start + 3, 0, start + 3 - reach, HEIGHT, mPaint);
        }
        mPaint.setPathEffect(null);
        corners(canvas, w, 170);
    }

    private void mesh(Canvas canvas, float w) {
        glow(canvas, w, w / 2, HEIGHT * 0.4f, w * 0.6f, pick(0xFF3A4248, 0xFFFFFFFF), pick(0xFF14181B, 0xFFDCE1E5));
        float r = 15;
        float stepX = r * 1.5f + 3, stepY = r * 1.732f + 3.5f;
        Path hole = new Path();
        for (int i = 0; i * stepX < w + r; i++) {
            for (int j = 0; j * stepY < HEIGHT + 2 * r; j++) {
                float x = i * stepX, y = j * stepY + ((i & 1) == 0 ? 0 : stepY / 2);
                hole.rewind();
                for (int k = 0; k < 6; k++) {
                    double angle = Math.toRadians(60 * k);
                    float px = x + r * (float) Math.cos(angle), py = y + r * (float) Math.sin(angle);
                    if (k == 0) {
                        hole.moveTo(px, py);
                    } else {
                        hole.lineTo(px, py);
                    }
                }
                hole.close();
                fill(pick(0xF0080A0B, 0xB0D3D9DE));
                canvas.drawPath(hole, mPaint);
            }
        }
        corners(canvas, w, 150);
    }

    /** Paint and two thin lines, as on an old racing car. */
    private void green(Canvas canvas, float w) {
        glow(canvas, w, w / 2, HEIGHT * 0.35f, w * 0.68f, pick(0xFF10503A, 0xFFF3F6EF), pick(0xFF03170F, 0xFFCFDDD3));
        int cream = pick(0xFFD8CBAA, 0xFF2C6B4F);
        Path sweep = new Path();
        for (int i = 0; i < 2; i++) {
            sweep.rewind();
            sweep.moveTo(0, 412 + i * 9);
            sweep.cubicTo(w * 0.3f, 412 + i * 9, w * 0.55f, 452 + i * 9, w, 384 + i * 9);
            line(ColorUtils.setAlphaComponent(cream, i == 0 ? pick(54, 110) : pick(45, 60)), i == 0 ? 2.5f : 1.2f);
            canvas.drawPath(sweep, mPaint);
        }
    }

    /** The light on a red body: broad curves, each a little darker than the one above. */
    private void red(Canvas canvas, float w) {
        glow(canvas, w, w * 0.4f, HEIGHT * 0.2f, w * 0.75f, pick(0xFF86101A, 0xFFFFFAFA), pick(0xFF240307, 0xFFF8E4E4));
        Path body = new Path();
        for (int i = 0; i < 4; i++) {
            float y = 170 + i * 82;
            body.rewind();
            body.moveTo(0, y + 40);
            body.cubicTo(w * 0.35f, y - 50, w * 0.65f, y + 70, w, y - 40);
            Path edge = new Path(body);
            body.lineTo(w, HEIGHT);
            body.lineTo(0, HEIGHT);
            body.close();
            fill(pick(0x38000000, 0x0EB01020));
            canvas.drawPath(body, mPaint);
            line(pick(0x30FF9C9C, 0x90FFFFFF), 1.5f);
            canvas.drawPath(edge, mPaint);
        }
    }

    private void stripes(Canvas canvas, float w) {
        glow(canvas, w, w / 2, HEIGHT * 0.35f, w * 0.7f, pick(0xFF14346E, 0xFFFAFCFF), pick(0xFF050D22, 0xFFD5E0F0));
        float lean = 150;
        int colour = pick(0x24FFFFFF, 0x2A1F5BB5);
        band(canvas, w / 2 - 98, 8, lean, colour);
        band(canvas, w / 2 - 78, 70, lean, colour);
        band(canvas, w / 2 + 8, 70, lean, colour);
        band(canvas, w / 2 + 90, 8, lean, colour);
    }

    private void band(Canvas canvas, float x, float width, float lean, int colour) {
        Path band = new Path();
        band.moveTo(x + lean, 0);
        band.lineTo(x + lean + width, 0);
        band.lineTo(x - lean + width, HEIGHT);
        band.lineTo(x - lean, HEIGHT);
        band.close();
        fill(colour);
        canvas.drawPath(band, mPaint);
    }

    /** Mountains low on the screen, with the last light behind them. */
    private void dusk(Canvas canvas, float w) {
        down(canvas, w, pick(0xFF070B1C, 0xFFDCE8F4), pick(0xFF141736, 0xFFE9EEF5), pick(0xFF3B2148, 0xFFF8E9E2), pick(0xFF7A3A3C, 0xFFFBDCC4));
        if (!mDay) {
            Random stars = new Random(3);
            for (int i = 0; i < 90; i++) {
                fill(ColorUtils.setAlphaComponent(0xFFFFFF, 20 + stars.nextInt(45)));
                canvas.drawCircle(stars.nextFloat() * w, stars.nextFloat() * 210, 0.5f + stars.nextFloat() * 0.7f, mPaint);
            }
        }
        int[] far = {pick(0xFF33203F, 0xFFD9D3DE), pick(0xFF1C152C, 0xFFC3C5D3), pick(0xFF0B0A17, 0xFFAEB6C6)};
        for (int i = 0; i < 3; i++) {
            Path ridge = new Path();
            ridge.moveTo(0, HEIGHT);
            for (float x = 0; x <= w + 4; x += 4) {
                double t = x / 100.0 + i * 5.3;
                double top = 330 + i * 46 - 26 * Math.sin(t * 0.9) - 15 * Math.abs(Math.sin(t * 2.1 + i)) - 6 * Math.abs(Math.sin(t * 5.3)) - 2 * Math.sin(t * 13);
                ridge.lineTo(x, (float) top);
            }
            ridge.lineTo(w + 4, HEIGHT);
            ridge.close();
            fill(far[i]);
            canvas.drawPath(ridge, mPaint);
        }
    }

    /** Lines of equal height, as on a map: two hills that run into each other. */
    private void contour(Canvas canvas, float w) {
        glow(canvas, w, w / 2, HEIGHT * 0.4f, w * 0.65f, pick(0xFF14242A, 0xFFF9FBFB), pick(0xFF060B0E, 0xFFDDE6E8));
        float step = 6;
        int columns = (int) (w / step) + 2, rows = (int) (HEIGHT / step) + 2;
        float[][] height = new float[columns][rows];
        for (int i = 0; i < columns; i++) {
            for (int j = 0; j < rows; j++) {
                height[i][j] = land(i * step - w / 2, j * step);
            }
        }
        for (int level = 1; level < 22; level++) {
            float at = level * 0.075f;
            line(ColorUtils.setAlphaComponent(pick(0x5FB8C4, 0x2F7480), level % 5 == 0 ? 90 : 44), level % 5 == 0 ? 1.6f : 1);
            for (int i = 0; i + 1 < columns; i++) {
                for (int j = 0; j + 1 < rows; j++) {
                    cross(canvas, height, i, j, step, at);
                }
            }
        }
    }

    private static float land(float x, float y) {
        double a = Math.exp(-(sq(x + 210) / 52000 + sq(y - 150) / 26000));
        double b = Math.exp(-(sq(x - 250) / 70000 + sq(y - 330) / 24000));
        return (float) (a * 1.25 + b * 1.4 + 0.10 * Math.sin(x / 70) * Math.cos(y / 55) + 0.05 * Math.sin(x / 31 + y / 43) + 0.15);
    }

    private static double sq(double v) {
        return v * v;
    }

    /** The piece of a line of equal height in one square of the grid. */
    private void cross(Canvas canvas, float[][] h, int i, int j, float step, float at) {
        float a = h[i][j], b = h[i + 1][j], c = h[i + 1][j + 1], d = h[i][j + 1];
        float[] p = new float[8];
        int n = 0;
        float x = i * step, y = j * step;
        if (a < at != b < at) {
            p[n++] = x + step * (at - a) / (b - a);
            p[n++] = y;
        }
        if (b < at != c < at) {
            p[n++] = x + step;
            p[n++] = y + step * (at - b) / (c - b);
        }
        if (c < at != d < at) {
            p[n++] = x + step * (at - d) / (c - d);
            p[n++] = y + step;
        }
        if (d < at != a < at) {
            p[n++] = x;
            p[n++] = y + step * (at - a) / (d - a);
        }
        for (int k = 0; k + 3 < n; k += 4) {
            canvas.drawLine(p[k], p[k + 1], p[k + 2], p[k + 3], mPaint);
        }
    }

    private void aurora(Canvas canvas, float w) {
        canvas.drawColor(pick(0xFF05070F, 0xFFF1F4F8));
        int[] light = {pick(0x0E7C66, 0x8FDCC8), pick(0x4B2C9C, 0xC3B4F0), pick(0x0F4C8A, 0xA9CFF2), pick(0x7A1F6B, 0xF0BEDF)};
        float[][] at = {{0.18f, 0.25f, 0.42f}, {0.55f, 0.05f, 0.45f}, {0.85f, 0.55f, 0.45f}, {0.35f, 1.0f, 0.4f}};
        for (int i = 0; i < 4; i++) {
            glow(canvas, w, w * at[i][0], HEIGHT * at[i][1], w * at[i][2],
                    ColorUtils.setAlphaComponent(light[i], pick(150, 150)), ColorUtils.setAlphaComponent(light[i], 0));
        }
    }

    @Override
    public int getIntrinsicWidth() {
        return WIDTH;
    }

    @Override
    public int getIntrinsicHeight() {
        return HEIGHT;
    }

    @Override
    public void setAlpha(int alpha) {
        mCopy.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        mCopy.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
