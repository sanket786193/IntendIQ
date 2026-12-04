package com.incidentiq.project.domain.exception;

import com.incidentiq.common.exception.ResourceNotFoundException;

public class ProjectMemberNotFoundException extends ResourceNotFoundException {

    public ProjectMemberNotFoundException(String message) {
        super(message);
    }
}
