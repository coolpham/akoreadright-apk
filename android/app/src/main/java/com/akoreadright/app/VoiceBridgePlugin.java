package com.akoreadright.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;

@CapacitorPlugin(name = "VoiceBridge")
public class VoiceBridgePlugin extends Plugin {
    private SpeechRecognizer recognizer;
    private boolean shouldRun = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @PluginMethod
    public void startContinuous(PluginCall call) {
        if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.RECORD_AUDIO}, 1001);
            call.reject("RECORD_AUDIO permission requested");
            return;
        }
        shouldRun = true;
        mainHandler.post(() -> {
            initRecognizer();
            beginListenSession();
        });
        call.resolve();
    }

    @PluginMethod
    public void stopContinuous(PluginCall call) {
        shouldRun = false;
        mainHandler.post(() -> {
            if (recognizer != null) {
                try { recognizer.stopListening(); recognizer.cancel(); recognizer.destroy(); } catch (Exception ignored) {}
                recognizer = null;
            }
        });
        call.resolve();
    }

    private void initRecognizer() {
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(getContext());
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}

            @Override
            public void onError(int error) {
                if (shouldRun) {
                    mainHandler.postDelayed(() -> { if (shouldRun) beginListenSession(); }, 350);
                }
            }

            @Override
            public void onResults(Bundle results) {
                emitBundle(results, "finalResult");
                if (shouldRun) {
                    mainHandler.postDelayed(() -> { if (shouldRun) beginListenSession(); }, 250);
                }
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                emitBundle(partialResults, "partialResult");
            }

            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void emitBundle(Bundle b, String eventName) {
        if (b == null) return;
        ArrayList<String> list = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list != null && !list.isEmpty()) {
            JSObject data = new JSObject();
            data.put("text", list.get(0));
            notifyListeners(eventName, data);
        }
    }

    private void beginListenSession() {
        if (!shouldRun || recognizer == null) return;
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            mainHandler.postDelayed(() -> { if (shouldRun) beginListenSession(); }, 500);
        }
    }
}
