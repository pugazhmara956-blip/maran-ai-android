-- Supabase SQL Migration for MARAN AI Phase 2: The Guardian
-- Table: public.call_logs

-- 1. Create call_logs table
CREATE TABLE IF NOT EXISTS public.call_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller_number TEXT NOT NULL,
    caller_name TEXT,
    transcript TEXT,
    matter TEXT,
    urgency TEXT CHECK (urgency IN ('High', 'Medium', 'Low')) DEFAULT 'Medium',
    audio_recording_url TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 2. Create indices for fast query lookups by timestamp and caller
CREATE INDEX IF NOT EXISTS idx_call_logs_created_at ON public.call_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_call_logs_caller_number ON public.call_logs (caller_number);
CREATE INDEX IF NOT EXISTS idx_call_logs_urgency ON public.call_logs (urgency);

-- 3. Enable Row Level Security (RLS)
ALTER TABLE public.call_logs ENABLE ROW LEVEL SECURITY;

-- 4. RLS Policy for Service Role (used by Guardian backend)
-- Service role key automatically bypasses RLS in Supabase, but explicit policy ensures standard access
CREATE POLICY "Service role has full access to call_logs"
    ON public.call_logs
    FOR ALL
    TO service_role
    USING (true)
    WITH CHECK (true);

-- 5. Optional read policy for authenticated users (if Supabase Auth is enabled later)
CREATE POLICY "Authenticated users can read call logs"
    ON public.call_logs
    FOR SELECT
    TO authenticated
    USING (true);

COMMENT ON TABLE public.call_logs IS 'Stores summarized missed calls, transcripts, urgency levels, and audio URLs analyzed by MARAN AI Guardian';
