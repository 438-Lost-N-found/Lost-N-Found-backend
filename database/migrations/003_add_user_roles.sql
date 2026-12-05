-- Add application-level roles to users
ALTER TABLE public.users
ADD COLUMN IF NOT EXISTS role VARCHAR(10)
NOT NULL DEFAULT 'USER'
CHECK (role IN ('USER', 'ADMIN'));
