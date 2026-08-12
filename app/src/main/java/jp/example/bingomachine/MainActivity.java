package jp.example.bingomachine;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.speech.tts.TextToSpeech;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final String KEY_HISTORY = "history";
    private static final String KEY_DRAWING = "drawing";
    private static final String KEY_ANALOG_MODE = "analog_mode";
    private static final String PREFERENCES_NAME = "bingo_session";
    private static final String PREFERENCE_HISTORY = "persistent_history";
    private static final String PREFERENCE_DRAWING = "persistent_drawing";
    private static final String PREFERENCE_ANALOG_MODE = "persistent_analog_mode";

    private BingoBoardView board;
    private AnalogBingoView analogView;
    private RadioButton digitalModeButton;
    private RadioButton analogModeButton;
    private Button toggleButton;
    private Button historyButton;
    private Button resetButton;
    private final BingoDrawEngine drawEngine = new BingoDrawEngine();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new MersenneTwisterRandom();
    private boolean drawing;
    private boolean analogMode;
    private boolean latestNumberVisible = true;
    private final ArrayList<Integer> animationSequence = new ArrayList<>();
    private int animationIndex;
    private SoundPool soundPool;
    private int drawLoopSoundId;
    private int drawCompleteSoundId;
    private int analogLoopSoundId;
    private int analogEjectSoundId;
    private int drawLoopStreamId;
    private boolean soundsLoaded;
    private int loadedSoundCount;
    private TextToSpeech textToSpeech;
    private boolean textToSpeechReady;
    private Integer pendingSpeechNumber;
    private SharedPreferences preferences;

    private final Runnable blinkTask = new Runnable() {
        @Override
        public void run() {
            if (drawing || drawEngine.getHistory().isEmpty()) return;
            latestNumberVisible = !latestNumberVisible;
            board.setLatestNumberVisible(latestNumberVisible);
            handler.postDelayed(this,
                    getResources().getInteger(R.integer.latest_number_blink_interval_ms));
        }
    };

    private final Runnable previewTask = new Runnable() {
        @Override
        public void run() {
            if (!drawing) return;
            if (animationSequence.isEmpty() || animationIndex >= animationSequence.size()) {
                prepareAnimationSequence();
            }

            int head = animationSequence.get(animationIndex);
            Set<Integer> trailAndSparks = new HashSet<>();
            for (int offset = 1; offset <= 5; offset++) {
                int trailIndex = animationIndex - offset;
                if (trailIndex >= 0) {
                    trailAndSparks.add(animationSequence.get(trailIndex));
                }
            }
            while (trailAndSparks.size() < 8) {
                int spark = 1 + random.nextInt(75);
                if (spark != head) trailAndSparks.add(spark);
            }

            board.setAnimationHead(head);
            board.setPreviewNumbers(trailAndSparks);
            animationIndex++;
            handler.postDelayed(this,
                    getResources().getInteger(R.integer.draw_animation_interval_ms));
        }
    };

    private void prepareAnimationSequence() {
        animationSequence.clear();
        animationSequence.addAll(drawEngine.createAnimationSequence());
        animationIndex = 0;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE);
        initializeSounds();
        textToSpeech = new TextToSpeech(this, this);
        restorePersistentState();
        if (savedInstanceState != null) {
            ArrayList<Integer> savedHistory = savedInstanceState.getIntegerArrayList(KEY_HISTORY);
            drawEngine.restoreHistory(savedHistory);
            drawing = savedInstanceState.getBoolean(KEY_DRAWING, false);
            analogMode = savedInstanceState.getBoolean(KEY_ANALOG_MODE, false);
        }

        board = new BingoBoardView(this);
        board.setDrawnNumbers(new HashSet<>(drawEngine.getHistory()));
        board.setDrawing(drawing);
        if (!drawEngine.getHistory().isEmpty()) {
            List<Integer> history = drawEngine.getHistory();
            board.setLatestNumber(history.get(history.size() - 1));
        }

        analogView = new AnalogBingoView(this);
        analogView.setHistory(drawEngine.getHistory());
        analogView.setDrawing(drawing);
        if (!drawing && !drawEngine.getHistory().isEmpty()) {
            List<Integer> history = drawEngine.getHistory();
            analogView.restoreResult(history.get(history.size() - 1));
        }

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        modeGroup.setGravity(Gravity.CENTER);
        digitalModeButton = new RadioButton(this);
        digitalModeButton.setId(View.generateViewId());
        digitalModeButton.setText(R.string.mode_digital);
        configureTvFocus(digitalModeButton);
        analogModeButton = new RadioButton(this);
        analogModeButton.setId(View.generateViewId());
        analogModeButton.setText(R.string.mode_analog);
        configureTvFocus(analogModeButton);
        modeGroup.addView(digitalModeButton);
        modeGroup.addView(analogModeButton);
        (analogMode ? analogModeButton : digitalModeButton).setChecked(true);
        modeGroup.setOnCheckedChangeListener((group, checkedId) ->
                setAnalogMode(checkedId == analogModeButton.getId()));

        toggleButton = new Button(this);
        toggleButton.setId(View.generateViewId());
        configureTvFocus(toggleButton);
        toggleButton.setOnClickListener(view -> toggleDrawing());
        historyButton = new Button(this);
        historyButton.setId(View.generateViewId());
        configureTvFocus(historyButton);
        historyButton.setOnClickListener(view -> showHistory());
        resetButton = new Button(this);
        resetButton.setId(View.generateViewId());
        configureTvFocus(resetButton);
        resetButton.setText(R.string.reset_button);
        resetButton.setOnClickListener(view -> showResetConfirmation());

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setClipChildren(false);
        controls.setClipToPadding(false);
        int controlVerticalPadding = getResources().getDimensionPixelSize(
                R.dimen.tv_control_vertical_padding);
        controls.setPadding(0, controlVerticalPadding, 0, controlVerticalPadding);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int buttonMargin = getResources().getDimensionPixelSize(
                R.dimen.tv_control_button_margin);
        buttonParams.setMargins(buttonMargin, 0, buttonMargin, 0);
        controls.addView(toggleButton, buttonParams);
        controls.addView(historyButton, new LinearLayout.LayoutParams(buttonParams));
        controls.addView(resetButton, new LinearLayout.LayoutParams(buttonParams));
        digitalModeButton.setNextFocusRightId(analogModeButton.getId());
        digitalModeButton.setNextFocusDownId(toggleButton.getId());
        analogModeButton.setNextFocusLeftId(digitalModeButton.getId());
        analogModeButton.setNextFocusDownId(historyButton.getId());
        toggleButton.setNextFocusUpId(digitalModeButton.getId());
        toggleButton.setNextFocusRightId(historyButton.getId());
        historyButton.setNextFocusUpId(analogModeButton.getId());
        historyButton.setNextFocusLeftId(toggleButton.getId());
        historyButton.setNextFocusRightId(resetButton.getId());
        resetButton.setNextFocusUpId(analogModeButton.getId());
        resetButton.setNextFocusLeftId(historyButton.getId());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int screenPadding = getResources().getDimensionPixelSize(R.dimen.screen_padding);
        root.setPadding(screenPadding, screenPadding, screenPadding, screenPadding);
        root.addView(modeGroup, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(board, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(analogView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(controls, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        updateModeVisibility();

        refreshControls();
        toggleButton.requestFocus();
        if (drawing) {
            handler.post(previewTask);
            playDrawLoop();
        } else {
            startLatestNumberBlink();
        }
    }

    private void toggleDrawing() {
        if (drawing) stopDrawing(); else startDrawing();
    }

    private void startDrawing() {
        if (drawEngine.isComplete()) return;
        handler.removeCallbacks(blinkTask);
        latestNumberVisible = true;
        board.setLatestNumberVisible(true);
        drawing = true;
        savePersistentState();
        prepareAnimationSequence();
        board.setDrawing(true);
        analogView.setDrawing(true);
        refreshControls();
        handler.removeCallbacks(previewTask);
        handler.post(previewTask);
        playDrawLoop();
    }

    private void stopDrawing() {
        handler.removeCallbacks(previewTask);
        stopDrawLoop();
        Integer selectedNumber = drawEngine.drawNext();
        drawing = false;
        board.setDrawing(false);
        analogView.setDrawing(false);
        board.setAnimationHead(-1);
        board.setPreviewNumbers(Collections.emptySet());
        board.setDrawnNumbers(new HashSet<>(drawEngine.getHistory()));
        if (!drawEngine.getHistory().isEmpty()) {
            List<Integer> history = drawEngine.getHistory();
            board.setLatestNumber(history.get(history.size() - 1));
        }
        analogView.setHistory(drawEngine.getHistory());
        analogView.showResult(selectedNumber);
        savePersistentState();
        refreshControls();
        startLatestNumberBlink();
        playDrawComplete();
        int speechDelay = getResources().getInteger(analogMode
                ? R.integer.analog_eject_speech_delay_ms
                : R.integer.digital_complete_speech_delay_ms);
        handler.postDelayed(() -> speakDrawResult(selectedNumber), speechDelay);
    }

    private void setAnalogMode(boolean value) {
        if (analogMode == value) return;
        analogMode = value;
        savePersistentState();
        updateModeVisibility();
        if (drawing) {
            stopDrawLoop();
            playDrawLoop();
        }
    }

    private void updateModeVisibility() {
        if (board == null || analogView == null) return;
        board.setVisibility(analogMode ? View.GONE : View.VISIBLE);
        analogView.setVisibility(analogMode ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) return;
        int languageStatus = textToSpeech.setLanguage(Locale.JAPAN);
        textToSpeechReady = languageStatus != TextToSpeech.LANG_MISSING_DATA
                && languageStatus != TextToSpeech.LANG_NOT_SUPPORTED;
        textToSpeech.setSpeechRate(0.9f);
        textToSpeech.setPitch(1.0f);
        textToSpeech.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build());
        if (textToSpeechReady && pendingSpeechNumber != null) {
            Integer number = pendingSpeechNumber;
            pendingSpeechNumber = null;
            speakDrawResult(number);
        }
    }

    private void speakDrawResult(Integer number) {
        if (number == null) return;
        if (!textToSpeechReady) {
            pendingSpeechNumber = number;
            return;
        }
        String[] letters = getResources().getStringArray(R.array.bingo_letters);
        String letter = letters[(number - 1) / 15];
        String speech = getString(R.string.draw_result_speech, letter, number);
        Bundle speechParameters = new Bundle();
        speechParameters.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,
                getResources().getFraction(R.fraction.speech_volume, 1, 1));
        textToSpeech.speak(speech, TextToSpeech.QUEUE_FLUSH,
                speechParameters, "bingo-result-" + number);
    }

    private void initializeSounds() {
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(audioAttributes)
                .build();
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status != 0) return;
            loadedSoundCount++;
            soundsLoaded = loadedSoundCount == 4;
            if (soundsLoaded && drawing) playDrawLoop();
        });
        drawLoopSoundId = soundPool.load(this, R.raw.draw_loop, 1);
        drawCompleteSoundId = soundPool.load(this, R.raw.draw_complete, 1);
        analogLoopSoundId = soundPool.load(this, R.raw.analog_rattle_loop, 1);
        analogEjectSoundId = soundPool.load(this, R.raw.analog_ball_eject, 1);
    }

    private void playDrawLoop() {
        if (!soundsLoaded || drawLoopStreamId != 0) return;
        int soundId = analogMode ? analogLoopSoundId : drawLoopSoundId;
        float volume = getResources().getFraction(analogMode
                ? R.fraction.analog_draw_volume
                : R.fraction.digital_draw_volume, 1, 1);
        drawLoopStreamId = soundPool.play(soundId,
                volume, volume, 1, -1, 1.0f);
    }

    private void stopDrawLoop() {
        if (drawLoopStreamId == 0) return;
        soundPool.stop(drawLoopStreamId);
        drawLoopStreamId = 0;
    }

    private void playDrawComplete() {
        if (!soundsLoaded) return;
        int soundId = analogMode ? analogEjectSoundId : drawCompleteSoundId;
        float volume = getResources().getFraction(
                R.fraction.draw_complete_volume, 1, 1);
        soundPool.play(soundId,
                volume, volume, 2, 0, 1.0f);
    }

    private void startLatestNumberBlink() {
        handler.removeCallbacks(blinkTask);
        if (drawing || drawEngine.getHistory().isEmpty()) return;
        latestNumberVisible = true;
        board.setLatestNumberVisible(true);
        handler.postDelayed(blinkTask,
                getResources().getInteger(R.integer.latest_number_blink_interval_ms));
    }

    private void refreshControls() {
        toggleButton.setText(drawing ? R.string.draw_stop : R.string.draw_start);
        toggleButton.setEnabled(drawing || !drawEngine.isComplete());
        historyButton.setText(getString(
                R.string.history_button, drawEngine.getHistory().size()));
    }

    private void showResetConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.reset_title)
                .setMessage(R.string.reset_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.reset_confirm,
                        (dialog, which) -> resetSession())
                .show();
    }

    private void resetSession() {
        handler.removeCallbacks(previewTask);
        handler.removeCallbacks(blinkTask);
        stopDrawLoop();
        if (textToSpeechReady) textToSpeech.stop();
        pendingSpeechNumber = null;
        drawing = false;
        analogMode = false;
        drawEngine.reset();
        animationSequence.clear();
        animationIndex = 0;
        latestNumberVisible = true;

        board.setDrawing(false);
        board.setAnimationHead(-1);
        board.setPreviewNumbers(Collections.emptySet());
        board.setDrawnNumbers(Collections.emptySet());
        board.setLatestNumber(null);
        analogView.setDrawing(false);
        analogView.setHistory(Collections.emptyList());
        analogView.restoreResult(null);
        digitalModeButton.setChecked(true);
        updateModeVisibility();
        refreshControls();
        savePersistentState();
        toggleButton.requestFocus();
    }

    private void restorePersistentState() {
        String encodedHistory = preferences.getString(PREFERENCE_HISTORY, "");
        ArrayList<Integer> restoredHistory = new ArrayList<>();
        if (encodedHistory != null && !encodedHistory.isEmpty()) {
            for (String value : encodedHistory.split(",")) {
                try {
                    restoredHistory.add(Integer.parseInt(value));
                } catch (NumberFormatException ignored) {
                    restoredHistory.clear();
                    break;
                }
            }
        }
        try {
            drawEngine.restoreHistory(restoredHistory);
        } catch (IllegalArgumentException ignored) {
            drawEngine.reset();
        }
        drawing = preferences.getBoolean(PREFERENCE_DRAWING, false)
                && !drawEngine.isComplete();
        analogMode = preferences.getBoolean(PREFERENCE_ANALOG_MODE, false);
    }

    private void savePersistentState() {
        StringBuilder encodedHistory = new StringBuilder();
        for (int number : drawEngine.getHistory()) {
            if (encodedHistory.length() > 0) encodedHistory.append(',');
            encodedHistory.append(number);
        }
        preferences.edit()
                .putString(PREFERENCE_HISTORY, encodedHistory.toString())
                .putBoolean(PREFERENCE_DRAWING, drawing)
                .putBoolean(PREFERENCE_ANALOG_MODE, analogMode)
                .commit();
    }

    private void configureTvFocus(View view) {
        view.setFocusable(true);
        view.setFocusableInTouchMode(false);
        view.setOnFocusChangeListener((focusedView, hasFocus) -> {
            float focusedScale = getResources().getFraction(
                    R.fraction.tv_focused_scale, 1, 1);
            focusedView.animate()
                    .scaleX(hasFocus ? focusedScale : 1.0f)
                    .scaleY(hasFocus ? focusedScale : 1.0f)
                    .setDuration(120L)
                    .start();
            focusedView.setAlpha(hasFocus ? 1.0f : 0.82f);
        });
    }

    private void showHistory() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(
                getResources().getDimensionPixelSize(R.dimen.history_horizontal_padding),
                getResources().getDimensionPixelSize(R.dimen.history_top_padding),
                getResources().getDimensionPixelSize(R.dimen.history_horizontal_padding),
                getResources().getDimensionPixelSize(R.dimen.history_bottom_padding));

        RadioGroup radioGroup = new RadioGroup(this);
        radioGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton orderDrawn = new RadioButton(this);
        orderDrawn.setText(R.string.history_order_drawn);
        orderDrawn.setId(View.generateViewId());
        orderDrawn.setChecked(true);
        RadioButton orderNumber = new RadioButton(this);
        orderNumber.setText(R.string.history_order_number);
        orderNumber.setId(View.generateViewId());
        radioGroup.addView(orderDrawn);
        radioGroup.addView(orderNumber);

        TableLayout historyTable = new TableLayout(this);
        historyTable.setStretchAllColumns(true);
        updateHistoryTable(historyTable, false);
        radioGroup.setOnCheckedChangeListener((group, checkedId) ->
                updateHistoryTable(historyTable, checkedId == orderNumber.getId()));

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(historyTable);
        container.addView(radioGroup);
        container.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.history_title)
                .setView(container)
                .setPositiveButton(R.string.close, null)
                .create();
        dialog.setOnShowListener(value -> Objects.requireNonNull(dialog.getWindow()).setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels
                        * getResources().getFraction(
                                R.fraction.history_dialog_height, 1, 1))));
        dialog.show();
    }

    private void updateHistoryTable(TableLayout table, boolean sorted) {
        table.removeAllViews();
        List<Integer> values = sorted
                ? drawEngine.getSortedHistory()
                : drawEngine.getHistory();
        if (values.isEmpty()) {
            TextView emptyView = createHistoryCell(
                    getString(R.string.history_empty), false, Gravity.START);
            table.addView(emptyView, new TableLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }

        table.addView(createHistoryRow(
                getString(R.string.history_table_position),
                getString(R.string.history_table_number), true));
        String[] letters = getResources().getStringArray(R.array.bingo_letters);
        for (int index = 0; index < values.size(); index++) {
            int number = values.get(index);
            String bingoNumber = getString(R.string.history_number_format,
                    letters[(number - 1) / 15], number);
            table.addView(createHistoryRow(
                    Integer.toString(index + 1), bingoNumber, false));
        }
    }

    private TableRow createHistoryRow(String position, String bingoNumber,
                                      boolean header) {
        TableRow row = new TableRow(this);
        if (header) {
            row.setBackgroundColor(getResources().getColor(
                    R.color.history_table_header, getTheme()));
        }
        row.addView(createHistoryCell(position, header, Gravity.CENTER));
        row.addView(createHistoryCell(bingoNumber, header, Gravity.CENTER));
        return row;
    }

    private TextView createHistoryCell(String text, boolean header, int gravity) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(R.dimen.history_text_size));
        cell.setGravity(gravity);
        cell.setTypeface(null, header
                ? android.graphics.Typeface.BOLD
                : android.graphics.Typeface.NORMAL);
        GradientDrawable border = new GradientDrawable();
        border.setColor(Color.TRANSPARENT);
        border.setStroke(
                getResources().getDimensionPixelSize(
                        R.dimen.history_table_divider_width),
                getResources().getColor(
                        R.color.history_table_divider, getTheme()));
        cell.setBackground(border);
        cell.setPadding(
                getResources().getDimensionPixelSize(
                        R.dimen.history_table_cell_horizontal_padding),
                getResources().getDimensionPixelSize(
                        R.dimen.history_table_cell_vertical_padding),
                getResources().getDimensionPixelSize(
                        R.dimen.history_table_cell_horizontal_padding),
                getResources().getDimensionPixelSize(
                        R.dimen.history_table_cell_vertical_padding));
        return cell;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        savePersistentState();
        outState.putIntegerArrayList(KEY_HISTORY, new ArrayList<>(drawEngine.getHistory()));
        outState.putBoolean(KEY_DRAWING, drawing);
        outState.putBoolean(KEY_ANALOG_MODE, analogMode);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onPause() {
        savePersistentState();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(previewTask);
        handler.removeCallbacks(blinkTask);
        stopDrawLoop();
        soundPool.release();
        textToSpeech.stop();
        textToSpeech.shutdown();
        super.onDestroy();
    }

}
