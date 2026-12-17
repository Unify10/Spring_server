package com.unify.onyak.domain.users.auth.error.exception;

import com.unify.onyak.domain.users.auth.error.AuthErrorCode;
import com.unify.onyak.global.error.CustomException;

public class LoginAttemptsExceededException extends CustomException {
    public LoginAttemptsExceededException() {
        super(AuthErrorCode.AUTH_LOGIN_ATTEMPTS_EXCEEDED);
    }
}
