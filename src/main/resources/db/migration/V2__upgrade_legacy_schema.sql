-- Existing Hibernate-created schemas are baselined at V1 and enter here.
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS timezone varchar(64) NOT NULL DEFAULT 'UTC',
    ADD COLUMN IF NOT EXISTS notify_race boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS notify_quali boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS notify_sprint boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS favorite_driver_number integer,
    ADD COLUMN IF NOT EXISTS favorite_team varchar(64),
    ADD COLUMN IF NOT EXISTS reminder_minutes_before integer NOT NULL DEFAULT 15;

ALTER TABLE notification_log
    ADD COLUMN IF NOT EXISTS chat_id bigint NOT NULL DEFAULT 0,
    DROP CONSTRAINT IF EXISTS uk_notification_session_kind;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'users'::regclass AND conname = 'uk_users_chat_id'
    ) THEN
        ALTER TABLE users ADD CONSTRAINT uk_users_chat_id UNIQUE (chat_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'notification_log'::regclass AND conname = 'uk_notification_session_kind_chat'
    ) THEN
        ALTER TABLE notification_log ADD CONSTRAINT uk_notification_session_kind_chat
            UNIQUE (session_key, kind, chat_id);
    END IF;
END
$$;
