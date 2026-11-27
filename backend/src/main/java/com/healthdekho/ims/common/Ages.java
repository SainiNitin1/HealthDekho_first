package com.healthdekho.ims.common;

import java.time.LocalDate;
import java.time.Period;

public final class Ages {

    private Ages() {
    }

    /** Completed years between the date of birth and the given date. */
    public static int at(LocalDate dateOfBirth, LocalDate onDate) {
        return Period.between(dateOfBirth, onDate).getYears();
    }
}
