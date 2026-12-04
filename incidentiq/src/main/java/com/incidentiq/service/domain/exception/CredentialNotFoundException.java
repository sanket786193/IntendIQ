package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ResourceNotFoundException;

public class CredentialNotFoundException extends ResourceNotFoundException {

    public CredentialNotFoundException(String message) {
        super(message);
    }
}
