CREATE SCHEMA IF NOT EXISTS notifications;

CREATE TABLE notifications.notification_log (
    id UUID PRIMARY KEY,
    payment_id UUID NOT NULL,
    type VARCHAR(64) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
