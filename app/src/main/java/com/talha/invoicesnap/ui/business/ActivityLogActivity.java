package com.talha.invoicesnap.ui.business;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.ActivityLog;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.databinding.ActivityListBinding;
import com.talha.invoicesnap.ui.common.RowAdapter;
import com.talha.invoicesnap.util.DateUtil;

/** Read-only history of what happened in the business (sales, payments, stock changes...). */
public class ActivityLogActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.toolbar.setTitle(R.string.activity_log);
        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.fabAdd.setVisibility(View.GONE);
        b.tvEmpty.setText(R.string.no_activity);

        RowAdapter<ActivityLog> adapter = new RowAdapter<>((a, title, sub, right, rightSub, row) -> {
            title.setText(a.description);
            sub.setText(a.action);
            right.setText(DateUtil.format(a.createdAt));
            rightSub.setVisibility(View.GONE);
        });
        b.rv.setLayoutManager(new LinearLayoutManager(this));
        b.rv.setAdapter(adapter);
        BizRepository.get(this).observeActivity().observe(this, list -> {
            adapter.setItems(list);
            b.tvEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
