package com.healthdekho.ims.recommendation;

import java.util.Locale;

public enum Suitability {
    HIGH,
    MEDIUM,
    LOW;

    /** Reads a label written by the model; anything unrecognised becomes MEDIUM. */
    public static Suitability parseOrMedium(String label) {
        if (label == null) {
            return MEDIUM;
        }
        try {
            return valueOf(label.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return MEDIUM;
        }
    }
}
