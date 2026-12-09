package com.talha.invoicesnap.ui.vendors;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.VendorStat;

import java.util.List;

public class VendorsViewModel extends AndroidViewModel {

    public final LiveData<List<VendorStat>> vendors;

    public VendorsViewModel(@NonNull Application app) {
        super(app);
        vendors = AppRepository.get(app).observeVendors();
    }
}
