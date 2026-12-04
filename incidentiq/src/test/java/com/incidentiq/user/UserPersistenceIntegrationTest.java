package com.incidentiq.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.user.domain.model.UserStatus;
import com.incidentiq.user.infrastructure.persistence.entity.RoleEntity;
import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataRoleRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(PostgresTestcontainersConfiguration.class)
class UserPersistenceIntegrationTest {

    @Autowired
    private SpringDataUserRepository userRepository;

    @Autowired
    private SpringDataRoleRepository roleRepository;

    @Test
    void flywaySeedsRolesAndEnforcesUniqueEmailConstraint() {
        RoleEntity userRole = roleRepository.findByName("USER").orElseThrow();
        RoleEntity adminRole = roleRepository.findByName("ADMIN").orElseThrow();
        assertThat(userRole.getName()).isEqualTo("USER");
        assertThat(adminRole.getName()).isEqualTo("ADMIN");

        Instant now = Instant.now();
        UserEntity first = new UserEntity(
                UUID.randomUUID(), "Jane", "Doe", "dup@example.com",
                "$argon2id$hash", UserStatus.ACTIVE, null, now, now
        );
        first.addRole(userRole, now);
        userRepository.saveAndFlush(first);

        UserEntity duplicate = new UserEntity(
                UUID.randomUUID(), "Jane2", "Doe2", "dup@example.com",
                "$argon2id$hash", UserStatus.ACTIVE, null, now, now
        );
        duplicate.addRole(userRole, now);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
