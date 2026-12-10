package com.talha.invoicesnap.ui.accuracy;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.FieldAccuracy;

import java.util.List;

public class AccuracyViewModel extends AndroidViewModel {

    public final LiveData<List<FieldAccuracy>> accuracy;

    public AccuracyViewModel(@NonNull Application app) {
        super(app);
        accuracy = AppRepository.get(app).observeAccuracy();
    }
}
