package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.TransferProjectOwnershipCommand;

public interface TransferProjectOwnershipUseCase {

    void transferOwnership(TransferProjectOwnershipCommand command);
}
