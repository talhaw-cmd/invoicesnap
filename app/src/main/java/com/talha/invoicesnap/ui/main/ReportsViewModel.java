package com.talha.invoicesnap.ui.main;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.util.DateUtil;

import java.util.List;

public class ReportsViewModel extends AndroidViewModel {

    public static final int PERIOD_MONTH = 0;
    public static final int PERIOD_30_DAYS = 1;
    public static final int PERIOD_YEAR = 2;
    public static final int PERIOD_ALL = 3;

    private final AppRepository repo;
    private final MutableLiveData<long[]> range = new MutableLiveData<>(rangeFor(PERIOD_MONTH));
    private int period = PERIOD_MONTH;

    public final LiveData<Double> total;
    public final LiveData<Integer> count;
    public final LiveData<List<CategoryTotal>> categoryTotals;
    public final LiveData<List<Category>> categories;

    public ReportsViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        total = Transformations.switchMap(range, r -> repo.observeTotal(r[0], r[1]));
        count = Transformations.switchMap(range, r -> repo.observeCount(r[0], r[1]));
        categoryTotals = Transformations.switchMap(range, r -> repo.observeCategoryTotals(r[0], r[1]));
        categories = repo.observeCategories();
    }

    public int getPeriod() {
        return period;
    }

    public void setPeriod(int p) {
        period = p;
        range.setValue(rangeFor(p));
    }

    public void loadForExport(AppRepository.Callback<List<Invoice>> cb) {
        long[] r = range.getValue();
        repo.getInvoicesBetween(r[0], r[1], cb);
    }

    private static long[] rangeFor(int p) {
        switch (p) {
            case PERIOD_30_DAYS:
                return new long[]{DateUtil.daysAgo(30), DateUtil.farFuture()};
            case PERIOD_YEAR:
                return new long[]{DateUtil.startOfYear(), DateUtil.farFuture()};
            case PERIOD_ALL:
                return new long[]{0L, DateUtil.farFuture()};
            case PERIOD_MONTH:
            default:
                return new long[]{DateUtil.startOfMonth(), DateUtil.endOfMonth()};
        }
    }
}
