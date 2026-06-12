package com.example.rion;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private TextToSpeech textToSpeech;
    private TextView tvChatHistory;

    // Naye tools Background Mic ke liye
    private SpeechRecognizer speechRecognizer;
    private Intent speechRecognizerIntent;
    private boolean isListening = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvChatHistory = findViewById(R.id.tvChatHistory);
        Button btnStart = findViewById(R.id.btnStartRion);

        // TTS Setup
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(new Locale("en", "IN"));

                // Jab Rion bolna band kare, toh wapas sunna shuru kare
                textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                        runOnUiThread(() -> startListeningSilently());
                    }

                    @Override
                    public void onError(String utteranceId) {}
                });
            }
        });

        // Background Mic Setup
        setupSpeechRecognizer();

        // Button dabane par ab background mic chalu hoga
        btnStart.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            } else {
                tvChatHistory.append("System: Rion is Listening for 'Hey Rion'...\n\n");
                startListeningSilently();
            }
        });
    }

    private void setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());

        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) { isListening = true; }
            @Override
            public void onBeginningOfSpeech() {}
            @Override
            public void onRmsChanged(float rmsdB) {}
            @Override
            public void onBufferReceived(byte[] buffer) {}
            @Override
            public void onEndOfSpeech() { isListening = false; }

            @Override
            public void onError(int error) {
                isListening = false;
                // Agar phone ko kuch sunai nahi diya ya shor aaya, toh bina error diye wapas sunna shuru karo
                startListeningSilently();
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    String spokenText = matches.get(0).toLowerCase();

                    // Ab hum koi wake word check nahi kar rahe. Jo bhi suna, seedha screen par likho
                    tvChatHistory.append("Sagar: " + spokenText + "\n\n");

                    // Aur seedha Rion ko bhej do
                    sendToRion(spokenText);
                }
            }



            @Override
            public void onPartialResults(Bundle partialResults) {}
            @Override
            public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void startListeningSilently() {
        if (!isListening && speechRecognizer != null) {
            speechRecognizer.startListening(speechRecognizerIntent);
        }
    }

    private void sendToRion(String text) {
        try {
            // YAHAN APNA ASLI IP ADDRESS DAALO
            String ipAddress = "10.48.215.125";
            String encodedText = URLEncoder.encode(text, "UTF-8");
            String url = "http://" + ipAddress + ":8000/chat?user_input=" + encodedText;

            OkHttpClient client = new OkHttpClient();
            RequestBody body = RequestBody.create(MediaType.parse("text/plain"), "");
            Request request = new Request.Builder().url(url).post(body).build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() -> {
                        tvChatHistory.append("System: Server connect nahi ho pa raha.\n\n");
                        startListeningSilently(); // Error ke baad wapas mic on karo
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (response.isSuccessful() && response.body() != null) {
                        final String res = response.body().string();

                        runOnUiThread(() -> {
                            try {
                                JSONObject jsonObject = new JSONObject(res);
                                String cleanReply = jsonObject.getString("reply");
                                tvChatHistory.append("Rion: " + cleanReply + "\n\n");
                                // Aawaz sunao (Utterance ID pass kar rahe hain taaki pata chale kab bolna khatam hua)
                                textToSpeech.speak(cleanReply, TextToSpeech.QUEUE_FLUSH, null, "RionReply");
                            } catch (Exception e) {
                                tvChatHistory.append("Rion: " + res + "\n\n");
                                textToSpeech.speak(res, TextToSpeech.QUEUE_FLUSH, null, "RionReply");
                            }
                        });
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        super.onDestroy();
    }
}