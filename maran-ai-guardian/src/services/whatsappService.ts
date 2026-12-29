import { CallLog } from '../types/index.js';

export class WhatsAppService {
  private token: string;
  private phoneNumberId: string;
  private recipientNumber: string;

  constructor() {
    this.token = process.env.WHATSAPP_TOKEN || '';
    this.phoneNumberId = process.env.WHATSAPP_PHONE_NUMBER_ID || '';
    this.recipientNumber = (process.env.MARAN_PHONE_NUMBER || '').replace(/[^0-9]/g, '');
  }

  /**
   * Sends a structured missed call alert to Maran via Meta WhatsApp Cloud API.
   */
  async sendCallSummaryAlert(callLog: CallLog): Promise<boolean> {
    if (!this.token || !this.phoneNumberId || !this.recipientNumber) {
      console.warn('[WhatsAppService] Missing WhatsApp credentials in environment. Alert skipped.');
      return false;
    }

    const urgencyEmoji = {
      High: '🔴 *HIGH*',
      Medium: '🟡 *MEDIUM*',
      Low: '🟢 *LOW*',
    }[callLog.urgency] || callLog.urgency;

    const messageBody = `📞 *Missed Call Summary*
*From:* ${callLog.caller_name || 'Unknown'} (${callLog.caller_number})
*Urgency:* ${urgencyEmoji}
*Matter:* ${callLog.matter || 'No summary available.'}
*Transcript:* ${callLog.transcript || 'No transcript available.'}
*Recording:* ${callLog.audio_recording_url || 'N/A'}`;

    const url = `https://graph.facebook.com/v21.0/${this.phoneNumberId}/messages`;

    try {
      const response = await fetch(url, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${this.token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          messaging_product: 'whatsapp',
          recipient_type: 'individual',
          to: this.recipientNumber,
          type: 'text',
          text: {
            preview_url: false,
            body: messageBody,
          },
        }),
      });

      if (!response.ok) {
        const errorText = await response.text();
        console.error(`[WhatsAppService] WhatsApp API failed (${response.status}):`, errorText);
        return false;
      }

      console.log(`[WhatsAppService] Missed call summary alert sent to ${this.recipientNumber}`);
      return true;
    } catch (error) {
      console.error('[WhatsAppService] Error sending WhatsApp message:', error);
      return false;
    }
  }
}

export const whatsappService = new WhatsAppService();
