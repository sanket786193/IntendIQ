package com.incidentiq.service.infrastructure.credential;

import com.incidentiq.service.application.port.out.ServiceCredentialPolicyPort;
import org.springframework.stereotype.Component;

@Component
public class SecurityPropertiesCredentialPolicyAdapter implements ServiceCredentialPolicyPort {

    private final ServiceCredentialProperties credentialProperties;

    public SecurityPropertiesCredentialPolicyAdapter(ServiceCredentialProperties credentialProperties) {
        this.credentialProperties = credentialProperties;
    }

    @Override
    public int maxActivePerService() {
        return credentialProperties.getMaxActivePerService();
    }

    @Override
    public int defaultExpirationDays() {
        return credentialProperties.getDefaultExpirationDays();
    }

    @Override
    public int maxExpirationDays() {
        return credentialProperties.getMaxExpirationDays();
    }
}
