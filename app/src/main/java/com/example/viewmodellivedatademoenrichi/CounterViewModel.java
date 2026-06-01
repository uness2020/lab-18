package com.example.viewmodellivedatademoenrichi;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/**
 * ViewModel = survit automatiquement à la destruction/re-création de l'Activity.
 *
 * Android garde cette instance dans le ViewModelStore lié au LifecycleOwner
 * (Activity/Fragment). Même après onDestroy(), elle existe toujours.
 *
 * MutableLiveData  → modifiable (setValue / postValue) – utilisé seulement ici.
 * LiveData         → lecture seule exposée à l'Activity (bonne pratique).
 * setValue()       → à appeler depuis le thread principal.
 * postValue()      → à appeler depuis un thread background.
 */
public class CounterViewModel extends ViewModel {

    private final MutableLiveData<Integer> countLiveData = new MutableLiveData<>();

    public CounterViewModel() {
        countLiveData.setValue(0);
    }

    public void increment() {
        Integer current = countLiveData.getValue();
        if (current != null) {
            countLiveData.setValue(current + 1);
        }
    }

    public void decrement() {
        Integer current = countLiveData.getValue();
        if (current != null) {
            countLiveData.setValue(current - 1);
        }
    }

    public void reset() {
        countLiveData.setValue(0);
    }

    public LiveData<Integer> getCount() {
        return countLiveData;
    }

    // BONUS 1 : postValue depuis un thread background
    public void incrementFromBackground() {
        new Thread(() -> {
            Integer current = countLiveData.getValue();
            if (current != null) {
                countLiveData.postValue(current + 1);
            }
        }).start();
    }
}
