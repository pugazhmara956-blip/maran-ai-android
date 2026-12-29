import { createClient, SupabaseClient } from '@supabase/supabase-js';
import {
  CallLog,
  NewCallLog,
  GoogleTokenRecord,
  PendingAction,
  NewPendingAction,
  ActionStatus,
  Note,
  NewNote,
} from '../types/index.js';

export class SupabaseService {
  private client: SupabaseClient | null = null;

  constructor() {
    const supabaseUrl = process.env.SUPABASE_URL;
    const supabaseKey = process.env.SUPABASE_SERVICE_ROLE_KEY;

    if (supabaseUrl && supabaseKey) {
      this.client = createClient(supabaseUrl, supabaseKey, {
        auth: {
          autoRefreshToken: false,
          persistSession: false,
        },
      });
    } else {
      console.warn('[SupabaseService] SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY not configured.');
    }
  }

  private ensureClient(): SupabaseClient {
    if (!this.client) {
      throw new Error('Supabase client is not initialized. Please set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY.');
    }
    return this.client;
  }

  // ==========================================
  // Call Logs (Phase 2)
  // ==========================================

  async insertCallLog(entry: NewCallLog): Promise<CallLog> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('call_logs')
      .insert([entry])
      .select()
      .single();

    if (error) {
      console.error('[SupabaseService] Error inserting call log:', error);
      throw error;
    }
    return data as CallLog;
  }

  async getRecentCallLogs(limit = 50): Promise<CallLog[]> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('call_logs')
      .select('*')
      .order('created_at', { ascending: false })
      .limit(limit);

    if (error) {
      console.error('[SupabaseService] Error fetching call logs:', error);
      throw error;
    }
    return (data || []) as CallLog[];
  }

  // ==========================================
  // Google Tokens (Phase 3)
  // ==========================================

  async saveGoogleRefreshToken(
    email: string,
    encryptedRefreshToken: string,
    scopes: string
  ): Promise<void> {
    const client = this.ensureClient();
    const { error } = await client
      .from('google_tokens')
      .upsert(
        {
          user_email: email,
          encrypted_refresh_token: encryptedRefreshToken,
          scopes: scopes,
          updated_at: new Date().toISOString(),
        },
        { onConflict: 'user_email' }
      );

    if (error) {
      console.error('[SupabaseService] Error saving google refresh token:', error);
      throw error;
    }
  }

  async getGoogleRefreshToken(email?: string): Promise<GoogleTokenRecord | null> {
    const client = this.ensureClient();
    let query = client.from('google_tokens').select('*');

    if (email) {
      query = query.eq('user_email', email);
    } else {
      query = query.order('updated_at', { ascending: false }).limit(1);
    }

    const { data, error } = await query;
    if (error) {
      console.error('[SupabaseService] Error retrieving google token:', error);
      return null;
    }

    return (data && data.length > 0 ? data[0] : null) as GoogleTokenRecord | null;
  }

  // ==========================================
  // Pending Actions / Approval Queue (Phase 3)
  // ==========================================

  async createPendingAction(action: NewPendingAction): Promise<PendingAction> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('pending_actions')
      .insert([action])
      .select()
      .single();

    if (error) {
      console.error('[SupabaseService] Error creating pending action:', error);
      throw error;
    }
    return data as PendingAction;
  }

  async getPendingActions(status?: ActionStatus): Promise<PendingAction[]> {
    const client = this.ensureClient();
    let query = client
      .from('pending_actions')
      .select('*')
      .order('created_at', { ascending: false });

    if (status) {
      query = query.eq('status', status);
    }

    const { data, error } = await query;
    if (error) {
      console.error('[SupabaseService] Error listing pending actions:', error);
      throw error;
    }
    return (data || []) as PendingAction[];
  }

  async getActionById(id: string): Promise<PendingAction | null> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('pending_actions')
      .select('*')
      .eq('id', id)
      .single();

    if (error) {
      console.error(`[SupabaseService] Error fetching action by id ${id}:`, error);
      return null;
    }
    return data as PendingAction;
  }

  async updateActionStatus(
    id: string,
    status: ActionStatus,
    result?: Record<string, unknown>,
    errorMessage?: string
  ): Promise<PendingAction> {
    const client = this.ensureClient();
    const updatePayload: Record<string, unknown> = {
      status,
      decided_at: new Date().toISOString(),
    };

    if (result !== undefined) {
      updatePayload.execution_result = result;
    }
    if (errorMessage !== undefined) {
      updatePayload.error_message = errorMessage;
    }

    const { data, error } = await client
      .from('pending_actions')
      .update(updatePayload)
      .eq('id', id)
      .select()
      .single();

    if (error) {
      console.error(`[SupabaseService] Error updating action status for ${id}:`, error);
      throw error;
    }
    return data as PendingAction;
  }

  // ==========================================
  // Notes (Phase 3)
  // ==========================================

  async createNote(note: NewNote): Promise<Note> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('notes')
      .insert([note])
      .select()
      .single();

    if (error) {
      console.error('[SupabaseService] Error creating note:', error);
      throw error;
    }
    return data as Note;
  }

  async getNotes(limit = 50): Promise<Note[]> {
    const client = this.ensureClient();
    const { data, error } = await client
      .from('notes')
      .select('*')
      .order('created_at', { ascending: false })
      .limit(limit);

    if (error) {
      console.error('[SupabaseService] Error listing notes:', error);
      throw error;
    }
    return (data || []) as Note[];
  }

  async deleteNote(id: string): Promise<boolean> {
    const client = this.ensureClient();
    const { error } = await client.from('notes').delete().eq('id', id);

    if (error) {
      console.error(`[SupabaseService] Error deleting note ${id}:`, error);
      return false;
    }
    return true;
  }
}

export const supabaseService = new SupabaseService();
