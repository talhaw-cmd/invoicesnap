package com.talha.invoicesnap.ui.onboarding;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.ActivityOnboardingBinding;
import com.talha.invoicesnap.databinding.ItemOnboardingBinding;
import com.talha.invoicesnap.ui.auth.LoginActivity;
import com.talha.invoicesnap.util.PrefsManager;

public class OnboardingActivity extends AppCompatActivity {

    private static final int[] ICONS = {R.drawable.ic_camera, R.drawable.ic_ai, R.drawable.ic_chart};
    private static final int[] TITLES = {R.string.onb_title_1, R.string.onb_title_2, R.string.onb_title_3};
    private static final int[] DESCS = {R.string.onb_desc_1, R.string.onb_desc_2, R.string.onb_desc_3};

    private ActivityOnboardingBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.pager.setAdapter(new PageAdapter());
        buildDots();
        updateUi(0);

        b.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateUi(position);
            }
        });
        b.btnSkip.setOnClickListener(v -> finishOnboarding());
        b.btnNext.setOnClickListener(v -> {
            int p = b.pager.getCurrentItem();
            if (p < ICONS.length - 1) {
                b.pager.setCurrentItem(p + 1, true);
            } else {
                finishOnboarding();
            }
        });
    }

    private void buildDots() {
        b.dots.removeAllViews();
        int size = (int) (8 * getResources().getDisplayMetrics().density);
        int margin = (int) (4 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < ICONS.length; i++) {
            View dot = new View(this);
            dot.setBackgroundResource(R.drawable.bg_dot);
            dot.getBackground().mutate().setTint(getColor(R.color.primary));
            ViewGroup.MarginLayoutParams lp = new ViewGroup.MarginLayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            b.dots.addView(dot, lp);
        }
    }

    private void updateUi(int position) {
        for (int i = 0; i < b.dots.getChildCount(); i++) {
            b.dots.getChildAt(i).setAlpha(i == position ? 1f : 0.25f);
        }
        boolean last = position == ICONS.length - 1;
        b.btnNext.setText(last ? R.string.get_started : R.string.next);
        b.btnSkip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);
    }

    private void finishOnboarding() {
        new PrefsManager(this).setOnboardingDone(true);
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }

    private static class PageAdapter extends RecyclerView.Adapter<PageAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemOnboardingBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            h.b.icon.setImageResource(ICONS[position]);
            h.b.title.setText(TITLES[position]);
            h.b.desc.setText(DESCS[position]);
        }

        @Override
        public int getItemCount() {
            return ICONS.length;
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemOnboardingBinding b;

            VH(ItemOnboardingBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
