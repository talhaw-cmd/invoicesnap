package com.talha.invoicesnap.ui.main;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.LineItem;

import java.util.List;

public class InvoicesViewModel extends AndroidViewModel {

    private final AppRepository repo;
    private final MutableLiveData<String[]> filter = new MutableLiveData<>(new String[]{"", null, null, "0"});

    public final LiveData<List<Invoice>> invoices;
    public final LiveData<List<Category>> categories;

    public InvoicesViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        invoices = Transformations.switchMap(filter, f -> repo.observeInvoices(f[0], f[1], f[2], "1".equals(f[3])));
        categories = repo.observeCategories();
    }

    public void setQuery(String q) {
        String[] f = filter.getValue();
        filter.setValue(new String[]{q == null ? "" : q.trim(), f[1], f[2], f[3]});
    }

    public void setCategory(String categoryId) {
        String[] f = filter.getValue();
        filter.setValue(new String[]{f[0], categoryId, f[2], f[3]});
    }

    /** type: null (all), PURCHASE or SALES. */
    public void setType(String type, boolean unpaidOnly) {
        String[] f = filter.getValue();
        filter.setValue(new String[]{f[0], f[1], type, unpaidOnly ? "1" : "0"});
    }

    public void delete(Invoice inv, AppRepository.Callback<List<LineItem>> cb) {
        repo.deleteInvoice(inv, cb);
    }

    public void restore(Invoice inv, List<LineItem> items) {
        repo.saveInvoice(inv, items, null, null);
    }
}
