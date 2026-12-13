package com.talha.invoicesnap.ui.chat;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.assistant.ChatEngine;
import com.talha.invoicesnap.assistant.ChatMessage;

import java.util.ArrayList;
import java.util.List;

public class ChatViewModel extends AndroidViewModel {

    private final MutableLiveData<List<ChatMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> thinking = new MutableLiveData<>(false);
    private final List<ChatMessage> list = new ArrayList<>();

    public ChatViewModel(@NonNull Application app) {
        super(app);
        ChatMessage welcome = new ChatMessage(false, app.getString(R.string.chat_welcome));
        welcome.welcome = true;
        list.add(welcome);
        messages.setValue(new ArrayList<>(list));
    }

    public LiveData<List<ChatMessage>> getMessages() {
        return messages;
    }

    public LiveData<Boolean> getThinking() {
        return thinking;
    }

    public void send(String question) {
        String q = question == null ? "" : question.trim();
        if (q.isEmpty() || Boolean.TRUE.equals(thinking.getValue())) {
            return;
        }
        List<ChatMessage> history = new ArrayList<>(list);
        list.add(new ChatMessage(true, q.length() > 500 ? q.substring(0, 500) : q));
        messages.setValue(new ArrayList<>(list));
        thinking.setValue(true);
        ChatEngine.get(getApplication()).ask(q, history, reply -> {
            list.add(reply);
            messages.setValue(new ArrayList<>(list));
            thinking.setValue(false);
        });
    }
}
