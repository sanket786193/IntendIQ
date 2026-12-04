package com.incidentiq.user.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.application.result.UserSummaryResult;

/**
 * Inbound use case for administrative paginated user listing.
 */
public interface ListUsersUseCase {

    PagedResponse<UserSummaryResult> listUsers(int page, int size);
}
