package com.talha.invoicesnap.ui.main;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.util.DateUtil;

import java.util.List;

public class DashboardViewModel extends AndroidViewModel {

    public final LiveData<Double> monthTotal;
    public final LiveData<Integer> monthCount;
    public final LiveData<List<CategoryTotal>> categoryTotals;
    public final LiveData<List<Invoice>> recent;
    public final LiveData<List<Category>> categories;

    public DashboardViewModel(@NonNull Application app) {
        super(app);
        AppRepository repo = AppRepository.get(app);
        long from = DateUtil.startOfMonth();
        long to = DateUtil.endOfMonth();
        monthTotal = repo.observeTotal(from, to);
        monthCount = repo.observeCount(from, to);
        categoryTotals = repo.observeCategoryTotals(from, to);
        recent = repo.observeRecent();
        categories = repo.observeCategories();
    }
}
