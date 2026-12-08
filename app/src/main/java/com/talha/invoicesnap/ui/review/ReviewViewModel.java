package com.talha.invoicesnap.ui.review;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CorrectionLog;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.InvoiceWithItems;
import com.talha.invoicesnap.data.LineItem;

import java.util.List;

public class ReviewViewModel extends AndroidViewModel {

    private final AppRepository repo;
    public final LiveData<List<Category>> categories;

    public ReviewViewModel(@NonNull Application app) {
        super(app);
        repo = AppRepository.get(app);
        categories = repo.observeCategories();
    }

    public void load(String id, AppRepository.Callback<InvoiceWithItems> cb) {
        repo.getFull(id, cb);
    }

    public void suggestCategory(String vendor, String rawText, AppRepository.Callback<String> cb) {
        repo.suggestCategory(vendor, rawText, cb);
    }

    public void suggestCategory(String vendor, String rawText, java.util.List<String> items,
                                AppRepository.Callback<String> cb) {
        repo.suggestCategory(vendor, rawText, items, cb);
    }

    public void findDuplicate(String vendor, double total, long date, String excludeId,
                              AppRepository.Callback<Invoice> cb) {
        repo.findDuplicate(vendor, total, date, excludeId, cb);
    }

    public void save(Invoice inv, List<LineItem> items, List<CorrectionLog> logs,
                     AppRepository.Callback<Boolean> cb) {
        repo.saveInvoice(inv, items, logs, cb);
    }
}
