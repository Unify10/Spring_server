package com.unify.onyak.domain.users.auth.error.exception;

import com.unify.onyak.domain.users.auth.error.AuthErrorCode;
import com.unify.onyak.global.error.CustomException;

public class EmailSendLimitExceededException extends CustomException {
    public EmailSendLimitExceededException() {
        super(AuthErrorCode.AUTH_TOO_MANY_REQUESTS);
    }
}
