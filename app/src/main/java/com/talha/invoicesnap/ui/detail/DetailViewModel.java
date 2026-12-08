package com.talha.invoicesnap.ui.detail;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.LineItem;

import java.util.List;

public class DetailViewModel extends AndroidViewModel {

    private final AppRepository repo;
    public final LiveData<List<Category>> categories;

    public DetailViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        categories = repo.observeCategories();
    }

    public LiveData<Invoice> invoice(String id) {
        return repo.observeInvoice(id);
    }

    public LiveData<List<LineItem>> items(String id) {
        return repo.observeItems(id);
    }

    public void delete(Invoice inv, AppRepository.Callback<List<LineItem>> cb) {
        repo.deleteInvoice(inv, cb);
    }
}
