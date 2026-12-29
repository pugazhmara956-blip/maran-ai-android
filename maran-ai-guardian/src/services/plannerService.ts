import { z } from 'zod';
import { googleActionsService } from './googleActionsService.js';
import { supabaseService } from './supabaseService.js';
import {
  ActionType,
  PendingAction,
  NewPendingAction,
  ActionPayload,
} from '../types/index.js';

const ProposedActionSchema = z.object({
  action_type: z.enum(['SEND_EMAIL', 'DRAFT_EMAIL', 'CREATE_EVENT', 'CREATE_TASK', 'SAVE_NOTE']),
  title: z.string().min(1),
  payload: z.record(z.unknown()),
});

const PlannerOutputSchema = z.object({
  reply: z.string().default('Sure, I have prepared this for your approval.'),
  proposed_actions: z.array(ProposedActionSchema).default([]),
});

export type PlannerOutput = z.infer<typeof PlannerOutputSchema>;

export class PlannerService {
  private apiKey: string;
  private model: string;

  constructor() {
    this.apiKey = process.env.GEMINI_API_KEY || '';
    this.model = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
  }

  /**
   * Plans actions from user message (English, Tamil, Tanglish) and schedules them in pending_actions.
   * NEVER executes write actions directly.
   */
  async planActions(userMessage: string): Promise<{ reply: string; actions: PendingAction[] }> {
    if (!this.apiKey) {
      console.warn('[PlannerService] Warning: GEMINI_API_KEY not configured.');
      return {
        reply: 'GEMINI_API_KEY is not configured on the server. Unable to analyze request.',
        actions: [],
      };
    }

    // 1. Gather read-only context
    const upcomingContext = await googleActionsService.getUpcomingContext();
    const nowIst = new Date().toLocaleString('en-US', { timeZone: 'Asia/Kolkata' });
    const nowIso = new Date().toISOString();

    const prompt = `
You are MARAN AI ("The Integrator"), an elite personal executive AI assistant for Maran.
You are fully fluent in Tamil (தமிழ்), Tanglish (Tamil in Latin letters, e.g. "nalaikku meeting schedule pannu", "Suresh ku mail anupu"), and Indian English.

CURRENT SYSTEM TIME (Asia/Kolkata):
- Local Time: ${nowIst}
- ISO 8601: ${nowIso}

READ-ONLY WORKSPACE CONTEXT:
Google Workspace Connected: ${upcomingContext.connected ? 'YES' : 'NO (Account not yet linked)'}
Recent Unread Emails:
${
  upcomingContext.unreadEmails.length > 0
    ? upcomingContext.unreadEmails.map((e) => `- From: ${e.from} | Subject: "${e.subject}" | Date: ${e.date}`).join('\n')
    : 'None'
}
Upcoming Calendar Events:
${
  upcomingContext.upcomingEvents.length > 0
    ? upcomingContext.upcomingEvents.map((ev) => `- Event: "${ev.summary}" at ${ev.start}${ev.location ? ` (${ev.location})` : ''}`).join('\n')
    : 'None'
}

CRITICAL RULES:
1. YOU ARE ONLY A PLANNER. You CANNOT directly execute or write to Gmail, Google Calendar, or Google Tasks.
2. Every external action you propose will be staged in an Approval Queue. Maran MUST review and tap "Approve" in the Android app before anything executes.
3. If the user message requests an action, formulate it into one of these strict action types:
   - "SEND_EMAIL": User wants to send an email immediately upon approval.
     payload: { "to": string, "subject": string, "body": string }
   - "DRAFT_EMAIL": User wants to draft an email or compose it into Gmail drafts.
     payload: { "to": string, "subject": string, "body": string }
   - "CREATE_EVENT": Schedule a meeting, call, or calendar event. Resolve relative days (e.g., "nalaikku" = tomorrow, "monday") into ISO 8601 strings.
     payload: { "summary": string, "start": string (ISO 8601), "end": string (ISO 8601), "location"?: string, "description"?: string }
   - "CREATE_TASK": To-do task or reminder item.
     payload: { "title": string, "due"?: string (ISO 8601 or YYYY-MM-DD), "notes"?: string }
   - "SAVE_NOTE": User wants to save a note, fact, reminder note, idea, or thought.
     payload: { "title": string, "content": string, "tags"?: string[] }

4. If the user message is conversational, asking a question, or about upcoming context, answer it in "reply" and return empty "proposed_actions": [].
5. Respond in the same language or tone (English, Tamil, or Tanglish) as the user.
6. Return STRICT JSON only, matching this exact schema:
{
  "reply": "Conversational reply explaining what you found or what actions have been prepared for approval.",
  "proposed_actions": [
    {
      "action_type": "SEND_EMAIL" | "DRAFT_EMAIL" | "CREATE_EVENT" | "CREATE_TASK" | "SAVE_NOTE",
      "title": "Short descriptive title, e.g. 'Draft Email to Suresh' or 'Team Standup Event'",
      "payload": { ... }
    }
  ]
}
`.trim();

    try {
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${this.model}:generateContent?key=${this.apiKey}`;
      const response = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [
            {
              role: 'user',
              parts: [{ text: prompt }, { text: `User Message: "${userMessage}"` }],
            },
          ],
          generationConfig: {
            temperature: 0.2,
            responseMimeType: 'application/json',
          },
        }),
      });

      if (!response.ok) {
        const errorText = await response.text();
        console.error(`[PlannerService] Gemini API returned ${response.status}:`, errorText);
        return {
          reply: `I encountered an issue connecting to Gemini AI (${response.status}). Please try again.`,
          actions: [],
        };
      }

      const resData = (await response.json()) as {
        candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
      };

      const rawJson = resData.candidates?.[0]?.content?.parts?.[0]?.text;
      if (!rawJson) {
        return {
          reply: 'I could not process the request at this time.',
          actions: [],
        };
      }

      let parsed: PlannerOutput;
      try {
        const cleanJson = rawJson.replace(/^```json\s*/i, '').replace(/```\s*$/i, '').trim();
        parsed = PlannerOutputSchema.parse(JSON.parse(cleanJson));
      } catch (parseErr) {
        console.error('[PlannerService] Failed to parse Gemini planner output:', parseErr, rawJson);
        return {
          reply: 'I understood your message but could not structure the actions properly.',
          actions: [],
        };
      }

      // 2. Persist proposed actions into pending_actions in Supabase with status PENDING
      const createdActions: PendingAction[] = [];
      for (const item of parsed.proposed_actions) {
        try {
          const newAction: NewPendingAction = {
            action_type: item.action_type as ActionType,
            title: item.title,
            payload: item.payload as ActionPayload,
            status: 'PENDING',
          };
          const saved = await supabaseService.createPendingAction(newAction);
          createdActions.push(saved);
        } catch (dbErr) {
          console.error('[PlannerService] Failed to insert pending action:', dbErr);
        }
      }

      return {
        reply: parsed.reply,
        actions: createdActions,
      };
    } catch (err) {
      console.error('[PlannerService] Unexpected error:', err);
      return {
        reply: 'An unexpected error occurred while planning actions.',
        actions: [],
      };
    }
  }
}

export const plannerService = new PlannerService();
