ALTER TABLE user_profiles ADD COLUMN email_notifications_enabled_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_user_profiles_employee_id ON user_profiles (employee_id);
