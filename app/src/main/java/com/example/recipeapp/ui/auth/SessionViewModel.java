package com.example.recipeapp.ui.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.AuthRepository;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.domain.model.User;

/**
 * Activity-scoped ViewModel koji drži trenutno prijavljenog korisnika tokom sesije.
 */
public class SessionViewModel extends ViewModel {
    private final AuthRepository authRepository = new AuthRepository();
    private final UserRepository userRepository = new UserRepository();

    private final MutableLiveData<User> currentUser = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    public LiveData<User> getCurrentUser() {
        return currentUser;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public void refreshSession() {
        if (!authRepository.isLoggedIn()) {
            currentUser.setValue(null);
            return;
        }
        String uid = authRepository.getCurrentUserId();
        if (uid == null) {
            currentUser.setValue(null);
            return;
        }
        loading.setValue(true);
        userRepository.getUserById(uid, new ResultCallback<User>() {
            @Override
            public void onSuccess(User data) {
                loading.postValue(false);
                currentUser.postValue(data);
            }

            @Override
            public void onError(String message) {
                loading.postValue(false);
                currentUser.postValue(null);
            }
        });
    }

    public void setCurrentUser(User user) {
        currentUser.setValue(user);
    }

    public void logout() {
        authRepository.logout();
        currentUser.setValue(null);
    }
}
