package com.abdullahalmaksud.okkhor;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.function.Consumer;

final class Dictation implements RecognitionListener {
    private final Ui ui;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    private final Consumer<String> output, done;
    private final boolean continuous;
    private SpeechRecognizer recognizer;

    static boolean available(Context context) {
        return Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    Dictation(Ui ui, boolean continuous, Consumer<String> output, Consumer<String> done) {
        this.ui = ui;
        this.continuous = continuous;
        this.output = output;
        this.done = done;
    }

    void start(Context context, String language) {
        if (Build.VERSION.SDK_INT < 31 || !available(context)) {
            done.accept(ui.str(R.string.voice_unavailable));
            return;
        }
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        try {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
            recognizer.setRecognitionListener(this);
            main.postDelayed(() -> done.accept(ui.str(R.string.voice_ended)), 60_000);
            listen();
        } catch (UnsupportedOperationException | SecurityException e) {
            done.accept(ui.str(R.string.mic_unavailable));
        }
    }

    private void listen() {
        if (recognizer == null) return;
        try { recognizer.startListening(intent); }
        catch (SecurityException denied) { done.accept(ui.str(R.string.mic_required)); }
    }

    void stop() {
        main.removeCallbacksAndMessages(null);
        SpeechRecognizer active = recognizer;
        recognizer = null;
        if (active != null) {
            active.cancel();
            active.destroy();
        }
    }

    @Override public void onResults(Bundle results) {
        if (recognizer == null) return;
        var phrases = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (phrases != null && !phrases.isEmpty()) output.accept(phrases.get(0) + " ");
        if (continuous) main.postDelayed(this::listen, 250);
        else done.accept("");
    }

    @Override public void onError(int error) {
        if (recognizer == null) return;
        done.accept(switch (error) {
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    ui.str(R.string.model_missing);
            case SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    ui.str(R.string.no_speech);
            default -> ui.str(R.string.voice_error);
        });
    }

    @Override public void onReadyForSpeech(Bundle extras) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float level) {}
    @Override public void onBufferReceived(byte[] buffer) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle results) {}
    @Override public void onEvent(int event, Bundle data) {}
}
