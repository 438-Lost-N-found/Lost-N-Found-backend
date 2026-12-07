-- Restrict direct client access to the application users table.
-- User management and role authorization are handled by
-- the trusted Spring Boot backend.
-- This does not modify Supabase Auth (auth.users).

ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;

REVOKE ALL PRIVILEGES ON TABLE public.users
FROM PUBLIC, anon, authenticated;
