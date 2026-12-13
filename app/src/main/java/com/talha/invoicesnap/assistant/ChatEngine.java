package com.talha.invoicesnap.assistant;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.util.NetworkUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Hybrid RAG chat: retrieve (facts pack + matching invoices + help chunks) then ask Gemini to
 * answer from that context. If the phone is offline, Gemini is switched off in Settings, or the
 * call fails, a local answerer responds from the same retrieved context.
 */
public class ChatEngine {

    public interface Callback {
        void onReply(ChatMessage reply);
    }

    private static volatile ChatEngine instance;

    private final Context app;
    private final Executor io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private KnowledgeBase kb;

    private ChatEngine(Context context) {
        this.app = context.getApplicationContext();
    }

    public static ChatEngine get(Context context) {
        if (instance == null) {
            synchronized (ChatEngine.class) {
                if (instance == null) {
                    instance = new ChatEngine(context);
                }
            }
        }
        return instance;
    }

    private synchronized KnowledgeBase kb() {
        if (kb == null) {
            StringBuilder sb = new StringBuilder();
            try (InputStream in = app.getAssets().open("help_kb.txt");
                 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            } catch (Exception ignored) {
                // An empty knowledge base only disables app-help answers.
            }
            kb = new KnowledgeBase(sb.toString());
        }
        return kb;
    }

    /** {@code history} is a snapshot of earlier messages (the new question is not in it). */
    public void ask(String question, List<ChatMessage> history, Callback cb) {
        List<ChatMessage> snapshot = new ArrayList<>(history);
        io.execute(() -> {
            ChatMessage reply;
            try {
                reply = answer(question, snapshot);
            } catch (Exception e) {
                reply = new ChatMessage(false, app.getString(R.string.chat_error));
            }
            ChatMessage r = reply;
            main.post(() -> cb.onReply(r));
        });
    }

    private static volatile long lastSync = 0L;

    /** Pushes unsynced changes and pulls anything missing from the cloud, at most once a minute. */
    private void refreshFromCloud() {
        long now = System.currentTimeMillis();
        if (now - lastSync < 60_000L) {
            return;
        }
        lastSync = now;
        try {
            AppRepository repo = AppRepository.get(app);
            repo.syncPendingBlocking();
            repo.restoreBlocking();
        } catch (Exception e) {
            android.util.Log.w("ChatEngine", "refresh before answering failed", e);
        }
    }

    private static String reasonOf(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        String m = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        m = m.replace('\n', ' ').trim();
        return m.length() > 200 ? m.substring(0, 200) + "..." : m;
    }

    private ChatMessage answer(String question, List<ChatMessage> history) {
        boolean online = NetworkUtil.isOnline(app);
        if (online) {
            refreshFromCloud();
        }
        ChatMessage action = com.talha.invoicesnap.smart.ChatActions.tryHandle(app, question);
        if (action != null) {
            return action;
        }
        ChatContext ctx = ContextBuilder.build(app, kb(), question);
        boolean geminiOn = new PrefsManager(app).isUseGemini();
        ChatMessage msg = null;
        String why = null;
        if (!geminiOn) {
            why = app.getString(R.string.chat_why_gemini_off);
        } else if (!online) {
            why = app.getString(R.string.chat_why_no_internet);
        } else {
            try {
                String text = new GeminiText().generate(PromptBuilder.build(ctx, history, question));
                msg = new ChatMessage(false, TextCleaner.plain(text));
            } catch (Exception e) {
                android.util.Log.w("ChatEngine", "Gemini call failed", e);
                String reason = reasonOf(e);
                why = reason.toLowerCase(java.util.Locale.ROOT).contains("app check")
                        ? app.getString(R.string.chat_why_app_check)
                        : app.getString(R.string.chat_why_gemini_failed, reason);
            }
        }
        if (msg == null) {
            msg = new ChatMessage(false, why + "\n\n" + LocalAnswerer.answer(ctx));
            msg.offline = true;
        }
        for (com.talha.invoicesnap.data.Invoice inv : ctx.related) {
            if (msg.sources.size() >= 4) {
                break;
            }
            String v = inv.vendorName == null || inv.vendorName.isEmpty() ? "?" : inv.vendorName;
            msg.sources.add(new ChatMessage.Source(inv.id, v + " · " + com.talha.invoicesnap.util.DateUtil.formatIso(inv.date)));
        }
        return msg;
    }
}
