package com.talha.invoicesnap.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.talha.invoicesnap.util.NetworkUtil;
import com.talha.invoicesnap.util.SyncScheduler;

/**
 * Context-registered BroadcastReceiver (registered in MainActivity.onStart, removed in onStop).
 * Listens for connectivity changes: when internet comes back it pushes pending invoices to
 * Firestore, and it tells the screen to show or hide the "offline" banner.
 */
public class NetworkChangeReceiver extends BroadcastReceiver {

    public interface Listener {
        void onConnectivityChanged(boolean online);
    }

    private final Listener listener;

    public NetworkChangeReceiver(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        boolean online = NetworkUtil.isOnline(context);
        if (online) {
            SyncScheduler.syncNow(context);
        }
        if (listener != null) {
            listener.onConnectivityChanged(online);
        }
    }
}
