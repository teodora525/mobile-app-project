package com.example.recipeapp.core.util;

import android.text.TextUtils;
import android.util.Patterns;

import java.util.regex.Pattern;

public final class ValidationUtils {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9._]{3,24}$");

    private ValidationUtils() {
    }

    public static boolean isValidEmail(String email) {
        return !TextUtils.isEmpty(email) && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static boolean isValidUsername(String username) {
        return !TextUtils.isEmpty(username) && USERNAME_PATTERN.matcher(username.trim()).matches();
    }

    /**
     * Lozinka mora imati najmanje 8 karaktera, bar jedno veliko slovo, jedno malo slovo i jednu cifru.
     */
    public static String validatePassword(String password) {
        if (TextUtils.isEmpty(password) || password.length() < 8) {
            return "Lozinka mora imati najmanje 8 karaktera.";
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c)) hasDigit = true;
        }
        if (!hasUpper || !hasLower || !hasDigit) {
            return "Lozinka mora sadržati veliko slovo, malo slovo i cifru.";
        }
        return null;
    }
}
