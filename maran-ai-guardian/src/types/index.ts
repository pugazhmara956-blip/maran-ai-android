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
