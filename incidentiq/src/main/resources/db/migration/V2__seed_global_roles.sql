-- Phase 02: Seed Global Platform Roles (ADMIN, USER)
-- No privileged administrator account or password is ever seeded in migrations.

INSERT INTO roles (id, name, description)
VALUES
    ('00000000-0000-0000-0000-000000000001', 'USER', 'Standard authenticated platform user'),
    ('00000000-0000-0000-0000-000000000002', 'ADMIN', 'Platform administrator with global administrative privileges')
ON CONFLICT (name) DO NOTHING;
