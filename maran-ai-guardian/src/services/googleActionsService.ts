import { google } from 'googleapis';
import { googleAuthService } from './googleAuthService.js';
import { EmailPayload, EventPayload, TaskPayload } from '../types/index.js';

export class GoogleActionsService {
  /**
   * Helper to construct RFC 2822 formatted raw email and base64url-encode it for Gmail API.
   */
  private makeBase64UrlEmail(to: string, subject: string, body: string): string {
    const utf8Subject = `=?utf-8?B?${Buffer.from(subject).toString('base64')}?=`;
    const messageParts = [
      `To: ${to}`,
      'Content-Type: text/plain; charset=utf-8',
      'MIME-Version: 1.0',
      `Subject: ${utf8Subject}`,
      '',
      body,
    ];
    const message = messageParts.join('\r\n');

    return Buffer.from(message)
      .toString('base64')
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');
  }

  /**
   * Sends an email via Gmail API v1.
   */
  async executeSendEmail(payload: EmailPayload): Promise<{ messageId: string; threadId?: string }> {
    const auth = await googleAuthService.getAuthenticatedClient();
    const gmail = google.gmail({ version: 'v1', auth });

    const raw = this.makeBase64UrlEmail(payload.to, payload.subject, payload.body);

    const res = await gmail.users.messages.send({
      userId: 'me',
      requestBody: { raw },
    });

    return {
      messageId: res.data.id || '',
      threadId: res.data.threadId || undefined,
    };
  }

  /**
   * Creates an email draft via Gmail API v1 without sending.
   */
  async executeDraftEmail(payload: EmailPayload): Promise<{ draftId: string; messageId?: string }> {
    const auth = await googleAuthService.getAuthenticatedClient();
    const gmail = google.gmail({ version: 'v1', auth });

    const raw = this.makeBase64UrlEmail(payload.to, payload.subject, payload.body);

    const res = await gmail.users.drafts.create({
      userId: 'me',
      requestBody: {
        message: { raw },
      },
    });

    return {
      draftId: res.data.id || '',
      messageId: res.data.message?.id || undefined,
    };
  }

  /**
   * Creates an event on the user's primary Google Calendar (default timezone: Asia/Kolkata).
   */
  async executeCreateEvent(payload: EventPayload): Promise<{ eventId: string; htmlLink?: string }> {
    const auth = await googleAuthService.getAuthenticatedClient();
    const calendar = google.calendar({ version: 'v3', auth });

    const defaultTimeZone = 'Asia/Kolkata';

    // Ensure valid ISO date format
    const startDateTime = payload.start.includes('T') ? payload.start : `${payload.start}T09:00:00`;
    const endDateTime = payload.end.includes('T') ? payload.end : `${payload.end}T10:00:00`;

    const res = await calendar.events.insert({
      calendarId: 'primary',
      requestBody: {
        summary: payload.summary,
        description: payload.description,
        location: payload.location,
        start: {
          dateTime: new Date(startDateTime).toISOString(),
          timeZone: defaultTimeZone,
        },
        end: {
          dateTime: new Date(endDateTime).toISOString(),
          timeZone: defaultTimeZone,
        },
      },
    });

    return {
      eventId: res.data.id || '',
      htmlLink: res.data.htmlLink || undefined,
    };
  }

  /**
   * Creates a task in Google Tasks API v1.
   */
  async executeCreateTask(payload: TaskPayload): Promise<{ taskId: string; title: string }> {
    const auth = await googleAuthService.getAuthenticatedClient();
    const tasks = google.tasks({ version: 'v1', auth });

    const res = await tasks.tasks.insert({
      tasklist: '@default',
      requestBody: {
        title: payload.title,
        notes: payload.notes,
        due: payload.due ? new Date(payload.due).toISOString() : undefined,
      },
    });

    return {
      taskId: res.data.id || '',
      title: res.data.title || payload.title,
    };
  }

  /**
   * Read-only context aggregator: fetches up to 5 unread email subjects and next 5 calendar events.
   */
  async getUpcomingContext(): Promise<{
    connected: boolean;
    unreadEmails: Array<{ id: string; subject: string; from: string; date: string }>;
    upcomingEvents: Array<{ id: string; summary: string; start: string; location?: string }>;
  }> {
    try {
      const auth = await googleAuthService.getAuthenticatedClient();
      const gmail = google.gmail({ version: 'v1', auth });
      const calendar = google.calendar({ version: 'v3', auth });

      // 1. Fetch unread emails
      const emailListRes = await gmail.users.messages.list({
        userId: 'me',
        q: 'is:unread',
        maxResults: 5,
      });

      const emailItems = emailListRes.data.messages || [];
      const unreadEmails = await Promise.all(
        emailItems.map(async (msg) => {
          try {
            const detail = await gmail.users.messages.get({
              userId: 'me',
              id: msg.id!,
              format: 'metadata',
              metadataHeaders: ['Subject', 'From', 'Date'],
            });
            const headers = detail.data.payload?.headers || [];
            const subject = headers.find((h) => h.name?.toLowerCase() === 'subject')?.value || '(No Subject)';
            const from = headers.find((h) => h.name?.toLowerCase() === 'from')?.value || 'Unknown';
            const date = headers.find((h) => h.name?.toLowerCase() === 'date')?.value || '';
            return { id: msg.id!, subject, from, date };
          } catch {
            return { id: msg.id!, subject: 'Email item', from: 'Unknown', date: '' };
          }
        })
      );

      // 2. Fetch upcoming calendar events
      const now = new Date();
      const eventsRes = await calendar.events.list({
        calendarId: 'primary',
        timeMin: now.toISOString(),
        maxResults: 5,
        singleEvents: true,
        orderBy: 'startTime',
      });

      const upcomingEvents = (eventsRes.data.items || []).map((ev) => ({
        id: ev.id || '',
        summary: ev.summary || '(Untitled Event)',
        start: ev.start?.dateTime || ev.start?.date || '',
        location: ev.location || undefined,
      }));

      return {
        connected: true,
        unreadEmails,
        upcomingEvents,
      };
    } catch (error) {
      console.warn('[GoogleActionsService] Unable to fetch upcoming context:', error);
      return {
        connected: false,
        unreadEmails: [],
        upcomingEvents: [],
      };
    }
  }
}

export const googleActionsService = new GoogleActionsService();
