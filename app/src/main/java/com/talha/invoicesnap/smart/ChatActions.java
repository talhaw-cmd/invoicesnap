package com.talha.invoicesnap.smart;

import android.content.Context;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.assistant.ChatMessage;
import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.data.PartyStat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Lets the chat do things, not only answer: "Ali ko 5 soap 200 mein bech do" prepares a draft sales
 * invoice, "Ali ko reminder bhejo" writes a payment reminder. Gemini only turns the sentence into
 * fields; the app itself looks up the customer and amounts, and nothing is saved without the user.
 */
public final class ChatActions {

    private static final Pattern SALE = Pattern.compile(
            "(?i)\\b(bech|becho|beche|bechna|sell|sold|sale|invoice\\s*bana|bill\\s*bana|create\\s*(an?\\s*)?(invoice|bill)|make\\s*(an?\\s*)?(invoice|bill))");
    private static final Pattern REMIND = Pattern.compile(
            "(?i)(remind|yaad\\s*dahani|tagaza|paise\\s*mang|paisay\\s*mang|payment\\s*mang)");

    private ChatActions() {
    }

    /** Returns a reply when the sentence is a command, or null so the normal question flow continues. Blocking. */
    public static ChatMessage tryHandle(Context app, String question) {
        boolean sale = SALE.matcher(question).find();
        boolean remind = REMIND.matcher(question).find();
        if (!sale && !remind) {
            return null;
        }
        if (!AiText.available(app)) {
            return new ChatMessage(false, app.getString(R.string.chat_action_need_ai));
        }
        JSONObject o;
        try {
            String raw = AiText.generate(app,
                    "Read the shopkeeper's sentence (English, Urdu or Roman Urdu) and return ONLY one JSON object, no markdown: "
                            + "{\"intent\":\"sale\" or \"reminder\" or \"none\", \"customer\":string or null, "
                            + "\"items\":[{\"name\":string,\"qty\":number,\"price\":number or null}]}. "
                            + "intent sale = the user wants to create a sales invoice for a customer; "
                            + "reminder = the user wants a payment reminder sent to a customer (items empty); "
                            + "none = anything else, including questions. price is the unit price only if the user said it. "
                            + "Never invent values.\nSentence: " + question);
            String json = AiText.jsonObject(raw);
            if (json == null) {
                return null;
            }
            o = new JSONObject(json);
        } catch (Exception e) {
            return null;
        }
        String intent = o.optString("intent", "none");
        String customer = o.isNull("customer") ? "" : o.optString("customer", "").trim();
        if ("sale".equals(intent)) {
            return sale(app, o, customer);
        }
        if ("reminder".equals(intent)) {
            return reminder(app, customer);
        }
        return null;
    }

    private static ChatMessage sale(Context app, JSONObject o, String customer) {
        JSONArray items = o.optJSONArray("items");
        if (items == null || items.length() == 0) {
            return new ChatMessage(false, app.getString(R.string.chat_action_not_understood));
        }
        StringBuilder sb = new StringBuilder(app.getString(R.string.chat_action_sale_ready)).append('\n');
        if (!customer.isEmpty()) {
            sb.append(customer).append('\n');
        }
        for (int i = 0; i < items.length() && i < 20; i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) {
                continue;
            }
            double qty = it.optDouble("qty", 1);
            sb.append("• ").append(it.optString("name", "?")).append(" x").append(qty == Math.floor(qty) ? String.valueOf((long) qty) : String.valueOf(qty));
            if (!it.isNull("price") && it.optDouble("price", 0) > 0) {
                sb.append(" @ ").append(String.format(Locale.US, "%,.0f", it.optDouble("price")));
            }
            sb.append('\n');
        }
        ChatMessage m = new ChatMessage(false, sb.toString().trim());
        m.actionType = ChatMessage.ACTION_SALE;
        m.actionLabel = app.getString(R.string.chat_action_open_sale);
        m.actionData = o.toString();
        return m;
    }

    private static ChatMessage reminder(Context app, String customer) {
        AppDatabase db = AppDatabase.get(app);
        String uid = AppRepository.get(app).uid();
        PartyStat best = null;
        String q = customer.toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            for (PartyStat p : db.partyDao().statsSync(uid, Party.CUSTOMER)) {
                String n = p.name == null ? "" : p.name.toLowerCase(Locale.ROOT);
                if (n.equals(q) || n.contains(q) || q.contains(n) && !n.isEmpty()) {
                    best = p;
                    break;
                }
            }
        }
        if (best == null) {
            return new ChatMessage(false, app.getString(R.string.chat_action_no_customer));
        }
        if (best.outstanding <= 0) {
            return new ChatMessage(false, app.getString(R.string.chat_action_no_dues, best.name));
        }
        long due = 0;
        String no = "";
        List<Invoice> unpaid = db.invoiceDao().unpaidSync(uid, 200);
        for (Invoice i : unpaid) {
            if (best.id.equals(i.partyId) && Invoice.TYPE_SALES.equals(i.type)) {
                if (due == 0 || (i.dueDate > 0 && i.dueDate < due)) {
                    due = i.dueDate;
                    no = i.invoiceNo;
                }
            }
        }
        ReminderDrafter.Facts f = ReminderDrafter.facts(app, best.name, best.outstanding, due, no);
        String text = ReminderDrafter.draft(app, f, ReminderDrafter.ROMAN);
        String cur = f.currency;
        ChatMessage m = new ChatMessage(false, app.getString(R.string.chat_action_reminder_ready, best.name,
                Analytics.money(cur, best.outstanding)) + "\n\n" + text);
        m.actionType = ChatMessage.ACTION_SHARE;
        m.actionLabel = app.getString(R.string.chat_action_share_reminder);
        m.actionData = text;
        return m;
    }
}
