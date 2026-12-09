-- Phase 11: Targeted PostgreSQL partial & composite performance indexes for high-volume queries

-- Accelerate environment-filtered dashboard log volume and search queries
CREATE INDEX IF NOT EXISTS idx_log_events_project_env_occurred
    ON log_events (project_id, environment, occurred_at DESC, id DESC);

-- Partial index so dashboard error counts & error-rate aggregations skip INFO/DEBUG/TRACE rows
CREATE INDEX IF NOT EXISTS idx_log_events_project_errors_occurred
    ON log_events (project_id, occurred_at DESC)
    WHERE level IN ('ERROR', 'FATAL');

-- Partial index for active incident overview / open badge queries
CREATE INDEX IF NOT EXISTS idx_incidents_project_active_created
    ON incidents (project_id, created_at DESC, severity)
    WHERE status NOT IN ('RESOLVED', 'MERGED');

-- Partial index for incident MTTR / resolution reporting periods
CREATE INDEX IF NOT EXISTS idx_incidents_project_resolved_at
    ON incidents (project_id, resolved_at DESC)
    WHERE status = 'RESOLVED' AND resolved_at IS NOT NULL;

-- Partial index for unread user inbox badges and dropdown queries
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications (recipient_user_id, created_at DESC)
    WHERE read_status = 'UNREAD';
