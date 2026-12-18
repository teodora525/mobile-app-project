package com.example.recipeapp.core.util;

public interface ResultCallback<T> {
    void onSuccess(T data);
    void onError(String message);
}
