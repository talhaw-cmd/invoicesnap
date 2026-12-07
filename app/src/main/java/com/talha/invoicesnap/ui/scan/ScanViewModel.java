package com.talha.invoicesnap.ui.scan;

import android.app.Application;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.talha.invoicesnap.ai.ExtractionResult;
import com.talha.invoicesnap.ai.ExtractionService;

public class ScanViewModel extends AndroidViewModel {

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<ExtractionResult> result = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public ScanViewModel(@NonNull Application app) {
        super(app);
    }

    private final MutableLiveData<java.util.List<ExtractionResult>> multi = new MutableLiveData<>();

    public LiveData<java.util.List<ExtractionResult>> getMulti() {
        return multi;
    }

    public void extractMany(Bitmap bitmap) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        loading.setValue(true);
        ExtractionService.get(getApplication()).extractMany(bitmap, new ExtractionService.MultiListener() {
            @Override
            public void onSuccess(java.util.List<ExtractionResult> results) {
                loading.setValue(false);
                multi.setValue(results);
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                error.setValue(message);
            }
        });
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<ExtractionResult> getResult() {
        return result;
    }

    public LiveData<String> getError() {
        return error;
    }

    /** Clears one-shot events after the UI has handled them. */
    public void consume() {
        result.setValue(null);
        multi.setValue(null);
        error.setValue(null);
    }

    public void extract(Bitmap bitmap) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        loading.setValue(true);
        ExtractionService.get(getApplication()).extract(bitmap, new ExtractionService.Listener() {
            @Override
            public void onSuccess(ExtractionResult r) {
                loading.setValue(false);
                result.setValue(r);
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                error.setValue(message);
            }
        });
    }
}
