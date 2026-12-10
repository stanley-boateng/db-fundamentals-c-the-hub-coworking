package com.amalitech.hub;

/** Input checks shared by the records, so each rule is written once. */
final class Require {

    private Require() {
    }

    static void text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    static void positive(int value, String field) {
        if (value < 1) {
            throw new IllegalArgumentException(field + " must be positive, was " + value);
        }
    }

    static void positiveIfPresent(Integer value, String field) {
        if (value != null) {
            positive(value, field);
        }
    }
}
