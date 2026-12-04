package com.incidentiq.user.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class AccountLockedException extends IncidentIqException {

    public AccountLockedException(String message) {
        super(ErrorCode.ACCOUNT_LOCKED, message);
    }
}
