package com.incidentiq.user.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class AccountDisabledException extends IncidentIqException {

    public AccountDisabledException(String message) {
        super(ErrorCode.ACCOUNT_DISABLED, message);
    }
}
