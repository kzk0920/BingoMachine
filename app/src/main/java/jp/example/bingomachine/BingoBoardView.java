package jp.example.bingomachine;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.Collections;
import java.util.Set;

public class BingoBoardView extends View {
    private Set<Integer> drawnNumbers = Collections.emptySet();
    private Set<Integer> previewNumbers = Collections.emptySet();
    private boolean drawing;
    private int animationHead = -1;
    private Integer latestNumber;
    private boolean latestNumberVisible = true;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] baseColors;
    private final String[] bingoLetters;
    private final int headerBackgroundColor;
    private final boolean darkMode;

    public BingoBoardView(Context context) {
        this(context, null);
    }

    public BingoBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        linePaint.setColor(getResources().getColor(R.color.board_grid, context.getTheme()));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(getResources().getDimension(R.dimen.board_grid_width));
        headPaint.setColor(getResources().getColor(R.color.board_grid, context.getTheme()));
        headPaint.setStyle(Paint.Style.STROKE);
        headPaint.setStrokeWidth(getResources().getDimension(R.dimen.board_head_width));
        textPaint.setColor(getResources().getColor(R.color.board_grid, context.getTheme()));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        baseColors = new int[] {
                getResources().getColor(R.color.bingo_b, context.getTheme()),
                getResources().getColor(R.color.bingo_i, context.getTheme()),
                getResources().getColor(R.color.bingo_n, context.getTheme()),
                getResources().getColor(R.color.bingo_g, context.getTheme()),
                getResources().getColor(R.color.bingo_o, context.getTheme())
        };
        bingoLetters = getResources().getStringArray(R.array.bingo_letters);
        darkMode = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        headerBackgroundColor = getResources().getColor(
                darkMode
                        ? R.color.board_header_background_dark
                        : R.color.board_header_background_light,
                context.getTheme());
        setContentDescription(getResources().getString(R.string.board_content_description));
    }

    public void setDrawnNumbers(Set<Integer> numbers) {
        drawnNumbers = numbers;
        invalidate();
    }

    public void setPreviewNumbers(Set<Integer> numbers) {
        previewNumbers = numbers;
        invalidate();
    }

    public void setAnimationHead(int number) {
        animationHead = number;
        invalidate();
    }

    public void setDrawing(boolean value) {
        drawing = value;
        invalidate();
    }

    public void setLatestNumber(Integer number) {
        latestNumber = number;
        latestNumberVisible = true;
        invalidate();
    }

    public void setLatestNumberVisible(boolean visible) {
        latestNumberVisible = visible;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int columns = landscape ? 16 : 5;
        int rows = landscape ? 5 : 16;
        float cellWidth = getWidth() / (float) columns;
        float cellHeight = getHeight() / (float) rows;
        textPaint.setTextSize(Math.min(cellWidth, cellHeight) * 0.43f);

        drawHeaders(canvas, landscape, cellWidth, cellHeight);

        for (int number = 1; number <= 75; number++) {
            int group = (number - 1) / 15;
            int index = (number - 1) % 15;
            int column = landscape ? index + 1 : group;
            int row = landscape ? group : index + 1;
            float left = column * cellWidth;
            float top = row * cellHeight;
            RectF rect = new RectF(left, top, left + cellWidth, top + cellHeight);
            float brightness;
            if (drawing) {
                if (number == animationHead) {
                    brightness = 1.35f;
                } else if (previewNumbers.contains(number)) {
                    brightness = 0.82f;
                } else {
                    brightness = 0.30f;
                }
            } else if (latestNumber != null && number == latestNumber) {
                brightness = latestNumberVisible ? 1.15f : 0.48f;
            } else {
                brightness = drawnNumbers.contains(number) ? 1.15f : 0.48f;
            }
            fillPaint.setColor(adjustBrightness(baseColors[group], brightness));
            fillPaint.setStyle(Paint.Style.FILL);
            canvas.drawRect(rect, fillPaint);
            canvas.drawRect(rect, linePaint);
            if (drawing && number == animationHead) {
                float inset = headPaint.getStrokeWidth() / 2f;
                canvas.drawRect(left + inset, top + inset,
                        left + cellWidth - inset, top + cellHeight - inset, headPaint);
            }
            float baseline = rect.centerY() - (textPaint.ascent() + textPaint.descent()) / 2f;
            canvas.drawText(Integer.toString(number), rect.centerX(), baseline, textPaint);
        }
    }

    private void drawHeaders(Canvas canvas, boolean landscape,
                             float cellWidth, float cellHeight) {
        for (int group = 0; group < bingoLetters.length; group++) {
            int column = landscape ? 0 : group;
            int row = landscape ? group : 0;
            float left = column * cellWidth;
            float top = row * cellHeight;
            RectF rect = new RectF(left, top, left + cellWidth, top + cellHeight);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(headerBackgroundColor);
            canvas.drawRect(rect, fillPaint);
            canvas.drawRect(rect, linePaint);

            textPaint.setColor(getReadableHeaderColor(baseColors[group]));
            float baseline = rect.centerY()
                    - (textPaint.ascent() + textPaint.descent()) / 2f;
            canvas.drawText(bingoLetters[group], rect.centerX(), baseline, textPaint);
        }
        textPaint.setColor(getResources().getColor(
                R.color.board_grid, getContext().getTheme()));
    }

    private int getReadableHeaderColor(int baseColor) {
        if (darkMode) {
            return adjustBrightness(baseColor, 1.30f);
        }
        // 白系背景では特に黄色・緑を濃くし、十分なコントラストを確保する。
        return adjustBrightness(baseColor, 0.68f);
    }

    private int adjustBrightness(int color, float factor) {
        return Color.rgb(
                Math.max(0, Math.min(255, (int) (Color.red(color) * factor))),
                Math.max(0, Math.min(255, (int) (Color.green(color) * factor))),
                Math.max(0, Math.min(255, (int) (Color.blue(color) * factor)))
        );
    }
}
