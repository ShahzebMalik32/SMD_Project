package com.pennytrack.app;

import android.content.Context;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/** Shared ViewModel: fragments observe tick and reload whenever data changes. */
public class Bus extends ViewModel {
    public final MutableLiveData<Integer> tick = new MutableLiveData<>(0);

    public void changed(Context c) {
        Repo.get(c).checkNotifications();
        Integer v = tick.getValue();
        tick.setValue(v == null ? 1 : v + 1);
    }
}
