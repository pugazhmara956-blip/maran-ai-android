export type UrgencyLevel = 'High' | 'Medium' | 'Low';

export interface CallLog {
  id: string;
  caller_number: string;
  caller_name: string | null;
  transcript: string | null;
  matter: string | null;
  urgency: UrgencyLevel;
  audio_recording_url: string | null;
  created_at: string;
}

export type NewCallLog = Omit<CallLog, 'id' | 'created_at'>;

export interface GeminiExtraction {
  caller_name: string;
  transcript: string;
  matter: string;
  urgency: UrgencyLevel;
}

export interface ExotelWebhookPayload {
  CallSid?: string;
  From?: string;
  CallFrom?: string;
  To?: string;
  CallTo?: string;
  RecordingUrl?: string;
  recording_url?: string;
  RecordingDuration?: string;
  DialCallDuration?: string;
  [key: string]: unknown;
}

// ==========================================
// Phase 3: The Integrator Types
// ==========================================

export type ActionType =
  | 'SEND_EMAIL'
  | 'DRAFT_EMAIL'
  | 'CREATE_EVENT'
  | 'CREATE_TASK'
  | 'SAVE_NOTE';

export type ActionStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'EXECUTED'
  | 'FAILED';

export interface EmailPayload {
  to: string;
  subject: string;
  body: string;
}

export interface EventPayload {
  summary: string;
  start: string; // ISO 8601 or YYYY-MM-DDTHH:mm:ss
  end: string;
  location?: string;
  description?: string;
}

export interface TaskPayload {
  title: string;
  due?: string; // RFC 3339 date string
  notes?: string;
}

export interface NotePayload {
  title: string;
  content: string;
  tags?: string[];
}

export type ActionPayload = EmailPayload | EventPayload | TaskPayload | NotePayload | Record<string, unknown>;

export interface PendingAction {
  id: string;
  action_type: ActionType;
  title: string;
  payload: ActionPayload;
  status: ActionStatus;
  execution_result?: Record<string, unknown> | null;
  error_message?: string | null;
  created_at: string;
  decided_at?: string | null;
}

export type NewPendingAction = Omit<PendingAction, 'id' | 'created_at' | 'decided_at' | 'execution_result' | 'error_message'>;

export interface Note {
  id: string;
  title: string;
  content: string;
  tags: string[] | null;
  created_at: string;
  updated_at: string;
}

export type NewNote = Omit<Note, 'id' | 'created_at' | 'updated_at'>;

export interface GoogleTokenRecord {
  id: string;
  user_email: string;
  encrypted_refresh_token: string;
  scopes: string;
  updated_at: string;
}
