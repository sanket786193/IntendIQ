package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ResourceNotFoundException;

public class ProjectNotFoundException extends ResourceNotFoundException {

    public ProjectNotFoundException(String message) {
        super(message);
    }
}
