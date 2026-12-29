-- Supabase SQL Migration for MARAN AI Phase 3: The Integrator
-- Tables: public.google_tokens, public.pending_actions, public.notes

-- ============================================================
-- 1. Table: public.google_tokens
-- Securely stores encrypted OAuth2 refresh tokens for Google Workspace APIs
-- ============================================================
CREATE TABLE IF NOT EXISTS public.google_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_email TEXT UNIQUE NOT NULL,
    encrypted_refresh_token TEXT NOT NULL,
    scopes TEXT,
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_google_tokens_user_email ON public.google_tokens (user_email);
ALTER TABLE public.google_tokens ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Service role full access to google_tokens"
    ON public.google_tokens
    FOR ALL
    TO service_role
    USING (true)
    WITH CHECK (true);

-- ============================================================
-- 2. Table: public.pending_actions
-- Human-in-the-Loop approval queue for all external workspace actions
-- ============================================================
CREATE TABLE IF NOT EXISTS public.pending_actions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    action_type TEXT NOT NULL CHECK (action_type IN ('SEND_EMAIL', 'DRAFT_EMAIL', 'CREATE_EVENT', 'CREATE_TASK', 'SAVE_NOTE')),
    title TEXT NOT NULL,
    payload JSONB NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXECUTED', 'FAILED')) DEFAULT 'PENDING',
    execution_result JSONB,
    error_message TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    decided_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_pending_actions_status ON public.pending_actions (status);
CREATE INDEX IF NOT EXISTS idx_pending_actions_created_at ON public.pending_actions (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_pending_actions_type ON public.pending_actions (action_type);
ALTER TABLE public.pending_actions ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Service role full access to pending_actions"
    ON public.pending_actions
    FOR ALL
    TO service_role
    USING (true)
    WITH CHECK (true);

CREATE POLICY "Authenticated users can view pending_actions"
    ON public.pending_actions
    FOR SELECT
    TO authenticated
    USING (true);

-- ============================================================
-- 3. Table: public.notes
-- Personal encrypted notes store (replaces enterprise-only Google Keep API)
-- ============================================================
CREATE TABLE IF NOT EXISTS public.notes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    tags TEXT[],
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notes_created_at ON public.notes (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notes_title ON public.notes USING gin(to_tsvector('english', title || ' ' || content));
ALTER TABLE public.notes ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Service role full access to notes"
    ON public.notes
    FOR ALL
    TO service_role
    USING (true)
    WITH CHECK (true);

CREATE POLICY "Authenticated users can view notes"
    ON public.notes
    FOR SELECT
    TO authenticated
    USING (true);

COMMENT ON TABLE public.google_tokens IS 'Stores AES-256-GCM encrypted refresh tokens for Google Workspace APIs';
COMMENT ON TABLE public.pending_actions IS 'Approval queue for external actions requiring explicit human approval';
COMMENT ON TABLE public.notes IS 'Personal notes store managed by MARAN AI';
