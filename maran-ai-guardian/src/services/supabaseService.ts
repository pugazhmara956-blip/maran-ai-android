import { createClient, SupabaseClient } from '@supabase/supabase-js';
import { CallLog, NewCallLog } from '../types/index.js';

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

  /**
   * Inserts a new analyzed call log into the `call_logs` table.
   */
  async insertCallLog(entry: NewCallLog): Promise<CallLog> {
    if (!this.client) {
      throw new Error('Supabase client is not initialized. Please set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY.');
    }

    const { data, error } = await this.client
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

  /**
   * Fetches the latest call logs ordered by `created_at desc`.
   */
  async getRecentCallLogs(limit = 50): Promise<CallLog[]> {
    if (!this.client) {
      throw new Error('Supabase client is not initialized. Please set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY.');
    }

    const { data, error } = await this.client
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
}

export const supabaseService = new SupabaseService();
