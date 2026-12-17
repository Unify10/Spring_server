package com.unify.onyak.domain.medications.error.exception;

import com.unify.onyak.domain.medications.error.MedicationCheckErrorCode;
import com.unify.onyak.global.error.CustomException;

public class CheckBeforeStartException extends CustomException {
    public CheckBeforeStartException() {
        super(MedicationCheckErrorCode.CHECK_BEFORE_START);
    }
}
