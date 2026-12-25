CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email TEXT NOT NULL,
    username TEXT NOT NULL CHECK (username ~ '^[A-Za-z0-9_]{3,30}$'),
    password_hash TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_users_email_lower ON users (LOWER(email));
CREATE UNIQUE INDEX idx_users_username_lower ON users (LOWER(username));

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash TEXT NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_refresh_tokens_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

CREATE TABLE calendars (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name TEXT NOT NULL CHECK (BTRIM(name) <> ''),
    time_zone TEXT NOT NULL DEFAULT 'Asia/Kolkata',
    color TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (id, owner_user_id)
);

CREATE INDEX idx_calendars_owner ON calendars (owner_user_id);

CREATE TABLE calendar_memberships (
    calendar_id UUID NOT NULL REFERENCES calendars(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role TEXT NOT NULL CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (calendar_id, user_id)
);

CREATE INDEX idx_calendar_memberships_user
    ON calendar_memberships (user_id, calendar_id);

CREATE TABLE events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id UUID NOT NULL REFERENCES calendars(id) ON DELETE CASCADE,
    created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    name TEXT NOT NULL CHECK (BTRIM(name) <> ''),
    details TEXT,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    remind_before_minutes INTEGER CHECK (remind_before_minutes IS NULL OR remind_before_minutes >= 0),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_events_positive_duration CHECK (ends_at > starts_at),
    UNIQUE (id, calendar_id)
);

CREATE INDEX idx_events_calendar_start_active
    ON events (calendar_id, starts_at)
    WHERE archived_at IS NULL;

CREATE INDEX idx_events_active_name_trgm
    ON events USING GIN (name gin_trgm_ops)
    WHERE archived_at IS NULL;

CREATE INDEX idx_events_created_by_user ON events (created_by_user_id);

CREATE TABLE tasks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id UUID NOT NULL REFERENCES calendars(id) ON DELETE CASCADE,
    created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    event_id UUID,
    name TEXT NOT NULL CHECK (BTRIM(name) <> ''),
    description TEXT,
    deadline_at TIMESTAMPTZ,
    remind_before_minutes INTEGER CHECK (remind_before_minutes IS NULL OR remind_before_minutes >= 0),
    priority SMALLINT NOT NULL CHECK (priority BETWEEN 1 AND 3),
    status TEXT NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tasks_event_calendar
        FOREIGN KEY (event_id, calendar_id)
        REFERENCES events(id, calendar_id)
        ON DELETE SET NULL (event_id),
    UNIQUE (id, calendar_id)
);

CREATE INDEX idx_tasks_calendar_deadline_active
    ON tasks (calendar_id, deadline_at)
    WHERE archived_at IS NULL;

CREATE INDEX idx_tasks_event
    ON tasks (event_id)
    WHERE event_id IS NOT NULL;

CREATE INDEX idx_tasks_created_by_user ON tasks (created_by_user_id);

CREATE TABLE links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id UUID REFERENCES tasks(id) ON DELETE CASCADE,
    event_id UUID REFERENCES events(id) ON DELETE CASCADE,
    label TEXT,
    url TEXT NOT NULL CHECK (BTRIM(url) <> ''),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_links_exactly_one_parent
        CHECK ((task_id IS NOT NULL) <> (event_id IS NOT NULL))
);

CREATE INDEX idx_links_task ON links (task_id) WHERE task_id IS NOT NULL;
CREATE INDEX idx_links_event ON links (event_id) WHERE event_id IS NOT NULL;

CREATE TABLE tags (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id UUID NOT NULL REFERENCES calendars(id) ON DELETE CASCADE,
    name TEXT NOT NULL CHECK (BTRIM(name) <> ''),
    color TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (id, calendar_id)
);

CREATE UNIQUE INDEX idx_tags_calendar_name_lower
    ON tags (calendar_id, LOWER(name));

CREATE TABLE task_tags (
    calendar_id UUID NOT NULL,
    task_id UUID NOT NULL,
    tag_id UUID NOT NULL,
    PRIMARY KEY (task_id, tag_id),
    FOREIGN KEY (task_id, calendar_id)
        REFERENCES tasks(id, calendar_id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id, calendar_id)
        REFERENCES tags(id, calendar_id) ON DELETE CASCADE
);

CREATE INDEX idx_task_tags_tag ON task_tags (tag_id, task_id);

CREATE TABLE event_tags (
    calendar_id UUID NOT NULL,
    event_id UUID NOT NULL,
    tag_id UUID NOT NULL,
    PRIMARY KEY (event_id, tag_id),
    FOREIGN KEY (event_id, calendar_id)
        REFERENCES events(id, calendar_id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id, calendar_id)
        REFERENCES tags(id, calendar_id) ON DELETE CASCADE
);

CREATE INDEX idx_event_tags_tag ON event_tags (tag_id, event_id);

CREATE TABLE reminder_jobs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id UUID REFERENCES tasks(id) ON DELETE CASCADE,
    event_id UUID REFERENCES events(id) ON DELETE CASCADE,
    scheduled_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'CLAIMED', 'COMPLETED', 'FAILED', 'CANCELLED')),
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    lease_expires_at TIMESTAMPTZ,
    lease_token UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_reminder_jobs_source
        CHECK ((task_id IS NOT NULL) <> (event_id IS NOT NULL)),
    CONSTRAINT chk_reminder_jobs_lease
        CHECK ((status = 'CLAIMED' AND lease_expires_at IS NOT NULL AND lease_token IS NOT NULL)
            OR (status <> 'CLAIMED' AND lease_expires_at IS NULL AND lease_token IS NULL))
);

CREATE INDEX idx_reminder_jobs_pending ON reminder_jobs (scheduled_at)
    WHERE status = 'PENDING';
CREATE INDEX idx_reminder_jobs_claim_expiry ON reminder_jobs (lease_expires_at)
    WHERE status = 'CLAIMED';
CREATE INDEX idx_reminder_jobs_user ON reminder_jobs (user_id);
CREATE INDEX idx_reminder_jobs_task ON reminder_jobs (task_id) WHERE task_id IS NOT NULL;
CREATE INDEX idx_reminder_jobs_event ON reminder_jobs (event_id) WHERE event_id IS NOT NULL;
CREATE UNIQUE INDEX idx_reminder_jobs_active_task ON reminder_jobs (task_id)
    WHERE task_id IS NOT NULL AND status IN ('PENDING', 'CLAIMED');
CREATE UNIQUE INDEX idx_reminder_jobs_active_event ON reminder_jobs (event_id)
    WHERE event_id IS NOT NULL AND status IN ('PENDING', 'CLAIMED');

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reminder_job_id UUID NOT NULL UNIQUE REFERENCES reminder_jobs(id) ON DELETE CASCADE,
    task_id UUID REFERENCES tasks(id) ON DELETE CASCADE,
    event_id UUID REFERENCES events(id) ON DELETE CASCADE,
    message TEXT NOT NULL CHECK (BTRIM(message) <> ''),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ,
    CONSTRAINT chk_notifications_source
        CHECK ((task_id IS NOT NULL) <> (event_id IS NOT NULL))
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;
CREATE INDEX idx_notifications_task ON notifications (task_id) WHERE task_id IS NOT NULL;
CREATE INDEX idx_notifications_event ON notifications (event_id) WHERE event_id IS NOT NULL;
