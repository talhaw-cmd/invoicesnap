package com.talha.invoicesnap.ui.budgets;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Budget;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.util.DateUtil;

import java.util.List;

public class BudgetsViewModel extends AndroidViewModel {

    public final LiveData<List<Category>> categories;
    public final LiveData<List<Budget>> budgets;
    public final LiveData<List<CategoryTotal>> spent;
    private final AppRepository repo;

    public BudgetsViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        categories = repo.observeCategories();
        budgets = repo.observeBudgets();
        spent = repo.observeCategoryTotals(DateUtil.startOfMonth(), DateUtil.endOfMonth());
    }

    public void setBudget(String categoryId, double limit, AppRepository.Callback<Boolean> cb) {
        repo.setBudget(categoryId, limit, cb);
    }
}
