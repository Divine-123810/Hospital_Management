package org.example.healthcare.dto.request;

public final class PasswordRules {

    public static final String PATTERN = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    public static final String MESSAGE = "Password must be 8-72 characters and contain at least one letter and one digit";

    public static final String PHONE = "^\\+?[0-9]{10,15}$";
    public static final String PHONE_MESSAGE = "Phone must be 10-15 digits, optionally starting with +";

    private PasswordRules() {
    }
}
