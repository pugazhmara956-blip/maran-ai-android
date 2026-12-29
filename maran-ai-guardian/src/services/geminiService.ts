import { z } from 'zod';
import { GeminiExtraction, UrgencyLevel } from '../types/index.js';

const GeminiExtractionSchema = z.object({
  caller_name: z.string().default('Unknown Caller'),
  transcript: z.string().default('No clear speech detected in recording.'),
  matter: z.string().default('Caller left a voicemail message without clear details.'),
  urgency: z.enum(['High', 'Medium', 'Low']).default('Medium'),
});

export class GeminiService {
  private apiKey: string;
  private model: string;

  constructor() {
    this.apiKey = process.env.GEMINI_API_KEY || '';
    this.model = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
  }

  /**
   * Downloads audio file from URL (supports HTTP Basic Auth for Exotel).
   */
  async downloadAudio(
    audioUrl: string,
    authHeader?: string
  ): Promise<{ buffer: Buffer; mimeType: string }> {
    const headers: Record<string, string> = {};
    if (authHeader) {
      headers['Authorization'] = authHeader;
    }

    const response = await fetch(audioUrl, { headers });
    if (!response.ok) {
      throw new Error(`Failed to download audio from ${audioUrl}: ${response.status} ${response.statusText}`);
    }

    const contentType = response.headers.get('content-type') || 'audio/mp3';
    let mimeType = contentType.split(';')[0].trim();
    if (!mimeType.startsWith('audio/')) {
      if (audioUrl.endsWith('.wav')) mimeType = 'audio/wav';
      else if (audioUrl.endsWith('.ogg')) mimeType = 'audio/ogg';
      else mimeType = 'audio/mp3';
    }

    const arrayBuffer = await response.arrayBuffer();
    return {
      buffer: Buffer.from(arrayBuffer),
      mimeType,
    };
  }

  /**
   * Transcribes and extracts structured metadata (caller_name, transcript, matter, urgency)
   * from voicemail audio in Tamil, Tanglish, or English.
   */
  async analyzeVoicemailAudio(
    audioBuffer: Buffer,
    mimeType: string
  ): Promise<GeminiExtraction> {
    const fallback: GeminiExtraction = {
      caller_name: 'Unknown Caller',
      transcript: 'Voice message recorded (audio analysis could not detect speech).',
      matter: 'Caller left a voicemail message.',
      urgency: 'Medium' as UrgencyLevel,
    };

    if (!this.apiKey) {
      console.warn('[GeminiService] Warning: GEMINI_API_KEY is not configured in environment variables.');
      return fallback;
    }

    try {
      const base64Audio = audioBuffer.toString('base64');
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${this.model}:generateContent?key=${this.apiKey}`;

      const promptText = `
You are an expert bilingual speech-to-text transcriber and personal intelligence assistant fluent in Tamil (தமிழ்), Tanglish (Tamil phrases written in Latin script), and Indian English.

Analyze the attached voicemail audio recording left by a caller for Maran.
Perform the following tasks:
1. "transcript": Transcribe the audio faithfully. If the caller spoke in Tamil or Tanglish, transcribe their exact spoken words.
2. "caller_name": Identify the caller's full or first name if mentioned in the call (e.g., "Maran, Kumar pesren", "I am Suresh from bank"). If not mentioned, return "Unknown Caller".
3. "matter": Summarize the primary reason or purpose of the call into 1-2 crisp, professional sentences in English or Tanglish.
4. "urgency": Classify the urgency as strictly one of: "High", "Medium", "Low".
   - "High": Emergencies, medical, urgent deadlines, critical banking/legal matters, or immediate callback required.
   - "Medium": Standard inquiries, meeting schedules, general personal/business questions, delivery queries.
   - "Low": Casual social greetings, non-urgent casual remarks, spam or promotional voice broadcasts.

Return ONLY a valid JSON object matching this structure:
{
  "caller_name": "string",
  "transcript": "string",
  "matter": "string",
  "urgency": "High" | "Medium" | "Low"
}
`.trim();

      const requestBody = {
        contents: [
          {
            role: 'user',
            parts: [
              {
                inlineData: {
                  mimeType: mimeType,
                  data: base64Audio,
                },
              },
              {
                text: promptText,
              },
            ],
          },
        ],
        generationConfig: {
          responseMimeType: 'application/json',
          temperature: 0.2,
        },
      };

      const response = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(requestBody),
      });

      if (!response.ok) {
        const errorText = await response.text();
        console.error(`[GeminiService] API Error (${response.status}):`, errorText);
        return fallback;
      }

      const responseJson = (await response.json()) as {
        candidates?: Array<{
          content?: {
            parts?: Array<{ text?: string }>;
          };
        }>;
      };

      const rawText = responseJson.candidates?.[0]?.content?.parts?.[0]?.text;
      if (!rawText) {
        console.warn('[GeminiService] No text candidate received from Gemini.');
        return fallback;
      }

      // Parse JSON from text
      const parsedJson = JSON.parse(rawText.trim());
      const validated = GeminiExtractionSchema.safeParse(parsedJson);

      if (validated.success) {
        return {
          caller_name: validated.data.caller_name || 'Unknown Caller',
          transcript: validated.data.transcript || 'No speech detected.',
          matter: validated.data.matter || 'Missed call received.',
          urgency: validated.data.urgency,
        };
      } else {
        console.warn('[GeminiService] Zod schema validation failed on output:', validated.error);
        return {
          caller_name: String(parsedJson.caller_name || 'Unknown Caller'),
          transcript: String(parsedJson.transcript || 'Speech transcribed with formatting issues.'),
          matter: String(parsedJson.matter || 'Caller left a voice message.'),
          urgency: (['High', 'Medium', 'Low'].includes(parsedJson.urgency) ? parsedJson.urgency : 'Medium') as UrgencyLevel,
        };
      }
    } catch (error) {
      console.error('[GeminiService] Exception in analyzeVoicemailAudio:', error);
      return fallback;
    }
  }
}

export const geminiService = new GeminiService();
