package com.talha.invoicesnap.ui.chat;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.assistant.ChatMessage;
import com.talha.invoicesnap.databinding.ActivityChatBinding;
import com.talha.invoicesnap.ui.detail.InvoiceDetailActivity;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.ArrayList;

/** RAG chat screen with typed and voice input. */
public class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding b;
    private ChatViewModel vm;
    private PrefsManager prefs;
    private ChatAdapter adapter;

    private final ActivityResultLauncher<Intent> voiceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> text = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (text != null && !text.isEmpty()) {
                        vm.send(text.get(0));
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        prefs = new PrefsManager(this);
        vm = new ViewModelProvider(this).get(ChatViewModel.class);

        b.toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new ChatAdapter(source -> startActivity(new Intent(this, InvoiceDetailActivity.class)
                .putExtra(InvoiceDetailActivity.EXTRA_ID, source.invoiceId)));
        adapter.setActionListener(m -> {
            if (ChatMessage.ACTION_SALE.equals(m.actionType)) {
                startActivity(new Intent(this, com.talha.invoicesnap.ui.sales.SalesInvoiceActivity.class)
                        .putExtra(com.talha.invoicesnap.ui.sales.SalesInvoiceActivity.EXTRA_DRAFT, m.actionData));
            } else if (ChatMessage.ACTION_SHARE.equals(m.actionType)) {
                com.talha.invoicesnap.ui.smart.ReminderDialog.share(this, m.actionData);
            }
        });
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        b.rvChat.setLayoutManager(lm);
        b.rvChat.setAdapter(adapter);

        vm.getMessages().observe(this, list -> {
            adapter.submit(list);
            b.rvChat.scrollToPosition(adapter.getItemCount() - 1);
        });
        vm.getThinking().observe(this, t -> {
            boolean on = Boolean.TRUE.equals(t);
            adapter.setThinking(on);
            b.btnSend.setEnabled(!on);
            b.rvChat.scrollToPosition(adapter.getItemCount() - 1);
        });

        int[] suggestions = {R.string.chat_sug_1, R.string.chat_sug_2, R.string.chat_sug_3, R.string.chat_sug_4};
        for (int res : suggestions) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_assist, b.suggestions, false);
            chip.setText(res);
            chip.setOnClickListener(v -> vm.send(getString(res)));
            b.suggestions.addView(chip);
        }

        b.btnSend.setOnClickListener(v -> sendTyped());
        b.etInput.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendTyped();
                return true;
            }
            return false;
        });

        updateLangButton();
        b.btnLang.setOnClickListener(v -> {
            prefs.setVoiceLang("ur-PK".equals(prefs.getVoiceLang()) ? "en-US" : "ur-PK");
            updateLangButton();
        });
        b.btnMic.setOnClickListener(v -> startVoice());
    }

    private void sendTyped() {
        String q = b.etInput.getText() == null ? "" : b.etInput.getText().toString();
        if (!q.trim().isEmpty()) {
            b.etInput.setText("");
            vm.send(q);
        }
    }

    private void updateLangButton() {
        b.btnLang.setText("ur-PK".equals(prefs.getVoiceLang()) ? R.string.chat_lang_ur : R.string.chat_lang_en);
    }

    private void startVoice() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.getVoiceLang())
                .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.chat_voice_prompt));
        try {
            voiceLauncher.launch(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.chat_voice_unavailable, Toast.LENGTH_LONG).show();
        }
    }
}
