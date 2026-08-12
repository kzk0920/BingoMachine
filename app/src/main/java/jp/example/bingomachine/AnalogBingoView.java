package jp.example.bingomachine;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** 画像に依存せず、部品単位で手回し抽選機を描画するアナログモード用View。 */
public class AnalogBingoView extends View {
    private static final long EJECT_DURATION_MS = 1050L;
    private static final int MAX_VISIBLE_HISTORY = 10;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int[] ballColors;
    private final String[] letters;
    private final float[] phaseX = new float[13];
    private final float[] phaseY = new float[13];
    private final List<Integer> history = new ArrayList<>();

    private boolean drawing;
    private Integer resultNumber;
    private long animationStartMs;
    private long ejectStartMs;

    public AnalogBingoView(Context context) {
        this(context, null);
    }

    public AnalogBingoView(Context context, AttributeSet attrs) {
        super(context, attrs);
        ballColors = new int[] {
                getResources().getColor(R.color.bingo_b, context.getTheme()),
                getResources().getColor(R.color.bingo_i, context.getTheme()),
                getResources().getColor(R.color.bingo_n, context.getTheme()),
                getResources().getColor(R.color.bingo_g, context.getTheme()),
                getResources().getColor(R.color.bingo_o, context.getTheme())
        };
        letters = getResources().getStringArray(R.array.bingo_letters);
        Random random = new MersenneTwisterRandom(7515L);
        for (int index = 0; index < phaseX.length; index++) {
            phaseX[index] = random.nextFloat() * 6.283f;
            phaseY[index] = random.nextFloat() * 6.283f;
        }
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        setContentDescription(getResources().getString(
                R.string.analog_machine_content_description));
    }

    public void setDrawing(boolean value) {
        if (drawing == value) return;
        drawing = value;
        if (drawing) {
            animationStartMs = SystemClock.uptimeMillis();
            resultNumber = null;
            ejectStartMs = 0L;
        }
        invalidate();
    }

    public void setHistory(List<Integer> values) {
        history.clear();
        if (values != null) history.addAll(values);
        invalidate();
    }

    public void showResult(Integer number) {
        resultNumber = number;
        ejectStartMs = SystemClock.uptimeMillis();
        invalidate();
    }

    public void restoreResult(Integer number) {
        resultNumber = number;
        ejectStartMs = number == null ? 0L
                : SystemClock.uptimeMillis() - EJECT_DURATION_MS;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        canvas.drawColor(getResources().getColor(dark
                ? R.color.analog_background_dark
                : R.color.analog_background_light, getContext().getTheme()));

        long now = SystemClock.uptimeMillis();
        float seconds = (now - animationStartMs) / 1000f;
        boolean landscape = getWidth() > getHeight();
        float machineAreaBottom = landscape ? getHeight() * 0.73f : getHeight() * 0.67f;
        float cageRadius = Math.min(getWidth() * (landscape ? 0.19f : 0.32f),
                machineAreaBottom * 0.33f);
        float cageX = getWidth() * 0.45f;
        float cageY = machineAreaBottom * 0.43f;
        RectF cage = new RectF(cageX - cageRadius, cageY - cageRadius,
                cageX + cageRadius, cageY + cageRadius);

        drawStand(canvas, cage, cageRadius, machineAreaBottom);
        drawChute(canvas, cage, cageRadius);
        drawCageBack(canvas, cage, cageRadius);
        drawInternalBalls(canvas, cage, cageRadius, seconds);
        drawRotatingCage(canvas, cage, cageRadius, seconds);
        drawAxleAndCrank(canvas, cage, cageRadius, seconds);

        float rackTop = landscape ? getHeight() * 0.73f : getHeight() * 0.70f;
        drawHistoryRack(canvas, rackTop, landscape, now);
        if (!drawing && resultNumber == null && history.isEmpty()) {
            drawReadyMessage(canvas, rackTop);
        }
        if (drawing || (resultNumber != null
                && now - ejectStartMs < EJECT_DURATION_MS)) {
            postInvalidateOnAnimation();
        }
    }

    private void drawStand(Canvas canvas, RectF cage, float r, float bottom) {
        int navy = getResources().getColor(R.color.analog_stand, getContext().getTheme());
        fillPaint.setColor(navy);
        float leftFoot = cage.left - r * 0.36f;
        float rightFoot = cage.right + r * 0.24f;
        path.reset();
        path.moveTo(cage.left + r * 0.12f, cage.centerY() + r * 0.52f);
        path.lineTo(leftFoot, bottom);
        path.lineTo(leftFoot + r * 0.34f, bottom);
        path.lineTo(cage.left + r * 0.42f, cage.centerY() + r * 0.62f);
        path.close();
        canvas.drawPath(path, fillPaint);
        path.reset();
        path.moveTo(cage.right - r * 0.12f, cage.centerY() + r * 0.52f);
        path.lineTo(rightFoot, bottom);
        path.lineTo(rightFoot - r * 0.34f, bottom);
        path.lineTo(cage.right - r * 0.42f, cage.centerY() + r * 0.62f);
        path.close();
        canvas.drawPath(path, fillPaint);
        canvas.drawRoundRect(leftFoot - r * 0.10f, bottom - r * 0.11f,
                rightFoot + r * 0.12f, bottom + r * 0.12f,
                r * 0.08f, r * 0.08f, fillPaint);
    }

    private void drawChute(Canvas canvas, RectF cage, float r) {
        int gold = getResources().getColor(R.color.analog_cage_gold, getContext().getTheme());
        fillPaint.setColor(gold);
        path.reset();
        path.moveTo(cage.centerX() - r * 0.18f, cage.bottom - r * 0.10f);
        path.cubicTo(cage.centerX() - r * 0.13f, cage.bottom + r * 0.36f,
                cage.centerX() + r * 0.10f, cage.bottom + r * 0.37f,
                cage.centerX() + r * 0.33f, cage.bottom + r * 0.53f);
        path.lineTo(cage.centerX() + r * 0.12f, cage.bottom + r * 0.66f);
        path.cubicTo(cage.centerX() - r * 0.18f, cage.bottom + r * 0.46f,
                cage.centerX() - r * 0.38f, cage.bottom + r * 0.30f,
                cage.centerX() - r * 0.38f, cage.bottom - r * 0.04f);
        path.close();
        canvas.drawPath(path, fillPaint);
        strokePaint.setColor(adjustBrightness(gold, 0.60f));
        strokePaint.setStrokeWidth(r * 0.035f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawCageBack(Canvas canvas, RectF cage, float r) {
        fillPaint.setColor(getResources().getColor(
                R.color.analog_cage_inside, getContext().getTheme()));
        canvas.drawCircle(cage.centerX(), cage.centerY(), r * 0.93f, fillPaint);
    }

    private void drawInternalBalls(Canvas canvas, RectF cage, float r, float seconds) {
        canvas.save();
        Path clip = new Path();
        clip.addCircle(cage.centerX(), cage.centerY(), r * 0.86f, Path.Direction.CW);
        canvas.clipPath(clip);
        float ballRadius = r * 0.105f;
        for (int index = 0; index < phaseX.length; index++) {
            float movement = drawing ? seconds : 0f;
            float x = cage.centerX() + (float) Math.sin(
                    movement * (3.7f + index * 0.047f) + phaseX[index])
                    * r * (0.54f + 0.08f * (index % 3));
            float y = cage.centerY() + (float) Math.sin(
                    movement * (5.2f + index * 0.063f) + phaseY[index])
                    * r * 0.61f;
            drawGlossyBall(canvas, x, y, ballRadius,
                    ballColors[index % ballColors.length], null, 0.28f);
        }
        canvas.restore();
    }

    private void drawRotatingCage(Canvas canvas, RectF cage, float r, float seconds) {
        int gold = getResources().getColor(R.color.analog_cage_gold, getContext().getTheme());
        strokePaint.setColor(gold);
        strokePaint.setStrokeWidth(r * 0.045f);
        canvas.drawCircle(cage.centerX(), cage.centerY(), r, strokePaint);
        canvas.drawCircle(cage.centerX(), cage.centerY(), r * 0.78f, strokePaint);

        canvas.save();
        float angle = drawing ? seconds * 220f : 0f;
        canvas.rotate(angle, cage.centerX(), cage.centerY());
        for (int degree = 0; degree < 180; degree += 24) {
            double rad = Math.toRadians(degree);
            float dx = (float) Math.cos(rad) * r;
            float dy = (float) Math.sin(rad) * r;
            canvas.drawLine(cage.centerX() - dx, cage.centerY() - dy,
                    cage.centerX() + dx, cage.centerY() + dy, strokePaint);
        }
        canvas.restore();
        highlightPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setStrokeWidth(r * 0.018f);
        highlightPaint.setColor(Color.argb(170, 255, 244, 180));
        canvas.drawArc(cage, 205f, 105f, false, highlightPaint);
    }

    private void drawAxleAndCrank(Canvas canvas, RectF cage, float r, float seconds) {
        int gold = getResources().getColor(R.color.analog_cage_gold, getContext().getTheme());
        strokePaint.setColor(gold);
        strokePaint.setStrokeWidth(r * 0.11f);
        canvas.drawLine(cage.left - r * 0.18f, cage.centerY(),
                cage.right + r * 0.24f, cage.centerY(), strokePaint);
        fillPaint.setColor(adjustBrightness(gold, 0.72f));
        canvas.drawCircle(cage.centerX(), cage.centerY(), r * 0.13f, fillPaint);

        float pivotX = cage.right + r * 0.22f;
        float pivotY = cage.centerY();
        float angle = drawing ? seconds * 6.5f : -0.6f;
        float handleX = pivotX + (float) Math.cos(angle) * r * 0.62f;
        float handleY = pivotY + (float) Math.sin(angle) * r * 0.42f;
        strokePaint.setColor(gold);
        strokePaint.setStrokeWidth(r * 0.075f);
        canvas.drawLine(pivotX, pivotY, handleX, handleY, strokePaint);
        canvas.drawCircle(pivotX, pivotY, r * 0.11f, fillPaint);
        fillPaint.setColor(getResources().getColor(
                R.color.analog_handle_grip, getContext().getTheme()));
        canvas.drawCircle(handleX, handleY, r * 0.13f, fillPaint);

        if (drawing) drawHand(canvas, handleX, handleY, r, angle);
    }

    private void drawHand(Canvas canvas, float handX, float handY, float r, float angle) {
        int skin = getResources().getColor(R.color.analog_hand, getContext().getTheme());
        strokePaint.setColor(skin);
        strokePaint.setStrokeWidth(r * 0.22f);
        float armX = handX + r * 0.74f;
        float armY = handY + r * (0.42f + 0.08f * (float) Math.cos(angle));
        canvas.drawLine(handX, handY, armX, armY, strokePaint);
        fillPaint.setColor(skin);
        canvas.drawOval(handX - r * 0.17f, handY - r * 0.13f,
                handX + r * 0.17f, handY + r * 0.13f, fillPaint);
        fillPaint.setColor(getResources().getColor(
                R.color.analog_sleeve, getContext().getTheme()));
        canvas.drawCircle(armX, armY, r * 0.15f, fillPaint);
    }

    private void drawHistoryRack(Canvas canvas, float top, boolean landscape, long now) {
        int columns = landscape ? 10 : 5;
        int rows = landscape ? 1 : 2;
        float margin = getWidth() * 0.04f;
        float rackWidth = getWidth() - margin * 2f;
        float cellWidth = rackWidth / columns;
        float availableHeight = getHeight() - top - margin;
        float cellHeight = availableHeight / rows;
        float radius = Math.min(cellWidth, cellHeight) * 0.36f;

        fillPaint.setColor(getResources().getColor(
                R.color.analog_rack, getContext().getTheme()));
        canvas.drawRoundRect(margin, top, getWidth() - margin,
                getHeight() - margin, radius * 0.35f, radius * 0.35f, fillPaint);

        List<Integer> recent = getRecentHistory(now);
        for (int index = 0; index < recent.size(); index++) {
            int slot = index;
            int column = slot % columns;
            int row = slot / columns;
            float x = margin + cellWidth * (column + 0.5f);
            float y = top + cellHeight * (row + 0.5f);
            int number = recent.get(index);
            drawResultBall(canvas, x, y, radius, number);
        }

        if (resultNumber != null && ejectStartMs > 0L
                && now - ejectStartMs < EJECT_DURATION_MS) {
            drawEjectingBall(canvas, top, columns, rows, margin,
                    cellWidth, cellHeight, radius, now);
        }
    }

    private List<Integer> getRecentHistory(long now) {
        if (history.isEmpty()) return Collections.emptyList();
        int end = history.size();
        if (resultNumber != null && ejectStartMs > 0L
                && now - ejectStartMs < EJECT_DURATION_MS
                && history.get(history.size() - 1).equals(resultNumber)) {
            end--;
        }
        int start = Math.max(0, end - MAX_VISIBLE_HISTORY);
        return new ArrayList<>(history.subList(start, end));
    }

    private void drawEjectingBall(Canvas canvas, float rackTop, int columns, int rows,
                                  float margin, float cellWidth, float cellHeight,
                                  float radius, long now) {
        float progress = Math.min(1f,
                (now - ejectStartMs) / (float) EJECT_DURATION_MS);
        float eased = 1f - (float) Math.pow(1f - progress, 3);
        int totalAfter = Math.min(MAX_VISIBLE_HISTORY, history.size());
        int slot = MAX_VISIBLE_HISTORY - 1;
        if (totalAfter < MAX_VISIBLE_HISTORY) slot = totalAfter - 1;
        int column = Math.max(0, slot) % columns;
        int row = Math.max(0, slot) / columns;
        float endX = margin + cellWidth * (column + 0.5f);
        float endY = rackTop + cellHeight * (row + 0.5f);
        float startX = getWidth() * 0.45f;
        float startY = rackTop * 0.70f;
        float controlX = getWidth() * 0.60f;
        float controlY = rackTop * 0.86f;
        float oneMinus = 1f - eased;
        float x = oneMinus * oneMinus * startX
                + 2f * oneMinus * eased * controlX + eased * eased * endX;
        float y = oneMinus * oneMinus * startY
                + 2f * oneMinus * eased * controlY + eased * eased * endY;
        drawResultBall(canvas, x, y, radius * (0.75f + 0.25f * eased), resultNumber);
    }

    private void drawResultBall(Canvas canvas, float x, float y, float radius, int number) {
        int group = (number - 1) / 15;
        drawGlossyBall(canvas, x, y, radius, ballColors[group],
                letters[group] + " " + number, 0.46f);
    }

    private void drawGlossyBall(Canvas canvas, float x, float y, float radius,
                                int color, String label, float labelScale) {
        fillPaint.setColor(Color.argb(55, 0, 0, 0));
        canvas.drawOval(x - radius * 0.82f, y + radius * 0.72f,
                x + radius * 0.82f, y + radius * 1.02f, fillPaint);
        fillPaint.setColor(color);
        canvas.drawCircle(x, y, radius, fillPaint);
        fillPaint.setColor(Color.argb(210, 255, 255, 255));
        canvas.drawCircle(x, y, radius * 0.66f, fillPaint);
        highlightPaint.setColor(Color.argb(165, 255, 255, 255));
        highlightPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x - radius * 0.34f, y - radius * 0.36f,
                radius * 0.17f, highlightPaint);
        if (label != null) {
            textPaint.setColor(adjustBrightness(color, 0.62f));
            textPaint.setTextSize(radius * labelScale);
            float baseline = y - (textPaint.ascent() + textPaint.descent()) / 2f;
            canvas.drawText(label, x, baseline, textPaint);
        }
    }

    private void drawReadyMessage(Canvas canvas, float rackTop) {
        textPaint.setColor(getResources().getColor(
                R.color.analog_caption, getContext().getTheme()));
        textPaint.setTextSize(Math.min(getWidth(), getHeight()) * 0.04f);
        canvas.drawText(getResources().getString(R.string.analog_ready),
                getWidth() / 2f, rackTop + (getHeight() - rackTop) * 0.50f,
                textPaint);
    }

    private int adjustBrightness(int color, float factor) {
        return Color.rgb(
                Math.max(0, Math.min(255, (int) (Color.red(color) * factor))),
                Math.max(0, Math.min(255, (int) (Color.green(color) * factor))),
                Math.max(0, Math.min(255, (int) (Color.blue(color) * factor))));
    }
}
