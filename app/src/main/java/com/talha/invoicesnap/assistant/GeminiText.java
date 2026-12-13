package com.talha.invoicesnap.assistant;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.talha.invoicesnap.ai.GeminiExtractor;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Text-only Gemini call through Firebase AI Logic (same setup as the invoice extractor). */
public class GeminiText {

    private final GenerativeModelFutures model;

    public GeminiText() {
        GenerativeModel gm = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(GeminiExtractor.MODEL_NAME);
        model = GenerativeModelFutures.from(gm);
    }

    /** Blocking. Call from a background thread. */
    public String generate(String prompt) throws Exception {
        Content content = new Content.Builder().addText(prompt).build();
        ListenableFuture<GenerateContentResponse> future = model.generateContent(content);
        GenerateContentResponse response = future.get(40, TimeUnit.SECONDS);
        String text = response.getText();
        if (text == null || text.trim().isEmpty()) {
            throw new IOException("Empty response from Gemini");
        }
        return text;
    }
}
