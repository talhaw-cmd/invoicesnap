package com.talha.invoicesnap.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.assistant.ChatMessage;

import java.util.ArrayList;
import java.util.List;

/** Chat bubbles: user, bot (with tappable invoice chips) and a "thinking" bubble. */
public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface SourceListener {
        void onSourceClick(ChatMessage.Source source);
    }

    public interface ActionListener {
        void onAction(ChatMessage message);
    }

    private ActionListener actionListener;

    public void setActionListener(ActionListener l) {
        this.actionListener = l;
    }

    private static final int USER = 0;
    private static final int BOT = 1;

    private final List<ChatMessage> items = new ArrayList<>();
    private final SourceListener listener;
    private boolean thinking;

    public ChatAdapter(SourceListener listener) {
        this.listener = listener;
    }

    public void submit(List<ChatMessage> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setThinking(boolean thinking) {
        if (this.thinking != thinking) {
            this.thinking = thinking;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemCount() {
        return items.size() + (thinking ? 1 : 0);
    }

    @Override
    public int getItemViewType(int position) {
        if (position >= items.size()) {
            return BOT;
        }
        return items.get(position).fromUser ? USER : BOT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        int layout = viewType == USER ? R.layout.item_chat_user : R.layout.item_chat_bot;
        return new Holder(inf.inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Holder h = (Holder) holder;
        if (position >= items.size()) {
            h.text.setText(R.string.chat_thinking);
            if (h.sources != null) {
                h.sources.setVisibility(View.GONE);
            }
            if (h.action != null) {
                h.action.setVisibility(View.GONE);
            }
            return;
        }
        ChatMessage m = items.get(position);
        h.text.setText(m.text);
        if (h.action != null) {
            if (m.actionType == null) {
                h.action.setVisibility(View.GONE);
            } else {
                h.action.setText(m.actionLabel);
                h.action.setVisibility(View.VISIBLE);
                h.action.setOnClickListener(v -> {
                    if (actionListener != null) {
                        actionListener.onAction(m);
                    }
                });
            }
        }
        if (h.sources != null) {
            h.sources.removeAllViews();
            if (m.sources.isEmpty()) {
                h.sources.setVisibility(View.GONE);
            } else {
                h.sources.setVisibility(View.VISIBLE);
                for (ChatMessage.Source s : m.sources) {
                    Chip chip = (Chip) LayoutInflater.from(h.sources.getContext())
                            .inflate(R.layout.chip_assist, h.sources, false);
                    chip.setText(s.label);
                    chip.setOnClickListener(v -> listener.onSourceClick(s));
                    h.sources.addView(chip);
                }
            }
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView text;
        final ChipGroup sources;
        final com.google.android.material.button.MaterialButton action;

        Holder(View v) {
            super(v);
            text = v.findViewById(R.id.tvText);
            sources = v.findViewById(R.id.sources);
            action = v.findViewById(R.id.btnAction);
        }
    }
}
