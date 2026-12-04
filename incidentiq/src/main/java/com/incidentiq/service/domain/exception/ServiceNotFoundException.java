package com.incidentiq.service.domain.exception;

import com.incidentiq.common.exception.ResourceNotFoundException;

public class ServiceNotFoundException extends ResourceNotFoundException {

    public ServiceNotFoundException(String message) {
        super(message);
    }
}
