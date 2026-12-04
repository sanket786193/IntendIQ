package com.incidentiq.user.application.port.in;

import com.incidentiq.user.application.result.UserProfileResult;
import com.incidentiq.user.domain.model.UserId;

/**
 * Inbound use case for retrieving the currently authenticated user's profile.
 */
public interface GetCurrentUserUseCase {

    UserProfileResult getCurrentUser(UserId userId);
}
