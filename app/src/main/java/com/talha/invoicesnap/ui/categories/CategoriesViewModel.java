package com.talha.invoicesnap.ui.categories;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.util.DateUtil;

import java.util.List;

public class CategoriesViewModel extends AndroidViewModel {

    private final AppRepository repo;
    public final LiveData<List<Category>> categories;
    public final LiveData<List<CategoryTotal>> totals;

    public CategoriesViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        categories = repo.observeCategories();
        totals = repo.observeCategoryTotals(0L, DateUtil.farFuture());
    }

    public void save(Category c) {
        repo.upsertCategory(c, null);
    }

    public void delete(Category c) {
        repo.deleteCategory(c, null);
    }
}
