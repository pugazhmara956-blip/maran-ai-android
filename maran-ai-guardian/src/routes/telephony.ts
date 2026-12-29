import { Router, Request, Response } from 'express';
import { geminiService } from '../services/geminiService.js';
import { supabaseService } from '../services/supabaseService.js';
import { whatsappService } from '../services/whatsappService.js';

const router = Router();

/**
 * POST /api/telephony/incoming-call
 * Returns Exotel-compatible XML greeting and starts recording the caller's message.
 */
router.post('/incoming-call', (req: Request, res: Response) => {
  const publicBaseUrl = (process.env.PUBLIC_BASE_URL || '').replace(/\/$/, '');
  const callbackUrl = `${publicBaseUrl}/api/telephony/process-speech`;
  const greetingAudioUrl = process.env.EXOTEL_GREETING_AUDIO_URL;

  res.setHeader('Content-Type', 'application/xml; charset=utf-8');

  // Greeting element: either <Play> audio file or <Say> Tamil voice prompt
  const greetingElement = greetingAudioUrl && greetingAudioUrl.trim() !== ''
    ? `<Play>${escapeXml(greetingAudioUrl.trim())}</Play>`
    : `<Say>வணக்கம். மாறன் இப்போது அழைப்பை ஏற்க இயலவில்லை. பீப் ஒலிக்கு பின் உங்கள் பெயரை மற்றும் அவசர செய்தியை கூறுங்கள்.</Say>`;

  const exotelXml = `<?xml version="1.0" encoding="UTF-8"?>
<Response>
    ${greetingElement}
    <Record action="${escapeXml(callbackUrl)}" method="POST" maxLength="30" timeout="3" finishOnKey="#" />
</Response>`;

  res.status(200).send(exotelXml);
});

/**
 * POST /api/telephony/process-speech
 * Exotel callback webhook containing the recording URL and caller's phone number.
 * Immediately returns 200 OK to prevent telephony timeout, then processes audio asynchronously.
 */
router.post('/process-speech', (req: Request, res: Response) => {
  // Exotel sends data via POST form body or GET query parameters
  const callerNumber = String(
    req.body?.From ||
    req.body?.CallFrom ||
    req.body?.from ||
    req.query?.From ||
    req.query?.CallFrom ||
    'Unknown Caller'
  ).trim();

  const recordingUrl = String(
    req.body?.RecordingUrl ||
    req.body?.recording_url ||
    req.body?.RecordingURL ||
    req.query?.RecordingUrl ||
    req.query?.recording_url ||
    ''
  ).trim();

  console.log(`[Telephony] Received speech webhook for caller: ${callerNumber}, recording: ${recordingUrl}`);

  // Return immediate 200 OK so telephony provider does not hang or timeout
  res.setHeader('Content-Type', 'application/xml; charset=utf-8');
  res.status(200).send('<?xml version="1.0" encoding="UTF-8"?><Response/>');

  // Asynchronous background processing
  if (!recordingUrl) {
    console.warn('[Telephony] No recording URL provided in webhook payload. Skipping transcription.');
    return;
  }

  // Run in background without awaiting to keep response immediate
  (async () => {
    try {
      console.log(`[Telephony] Processing voicemail audio from ${recordingUrl}...`);

      // Prepare Basic Auth if Exotel SID & Token are configured
      let authHeader: string | undefined;
      const exotelSid = process.env.EXOTEL_SID;
      const exotelToken = process.env.EXOTEL_TOKEN;
      if (exotelSid && exotelToken) {
        authHeader = `Basic ${Buffer.from(`${exotelSid}:${exotelToken}`).toString('base64')}`;
      }

      // 1. Download audio file
      const { buffer, mimeType } = await geminiService.downloadAudio(recordingUrl, authHeader);
      console.log(`[Telephony] Downloaded ${buffer.length} bytes (${mimeType})`);

      // 2. Transcribe and extract metadata via Gemini
      const extraction = await geminiService.analyzeVoicemailAudio(buffer, mimeType);
      console.log(`[Telephony] Gemini extraction complete:`, extraction);

      // 3. Persist to Supabase call_logs
      const savedCallLog = await supabaseService.insertCallLog({
        caller_number: callerNumber,
        caller_name: extraction.caller_name,
        transcript: extraction.transcript,
        matter: extraction.matter,
        urgency: extraction.urgency,
        audio_recording_url: recordingUrl,
      });
      console.log(`[Telephony] Call log saved to Supabase (id: ${savedCallLog.id})`);

      // 4. Send instant alert via WhatsApp
      await whatsappService.sendCallSummaryAlert(savedCallLog);
    } catch (err) {
      console.error('[Telephony] Background voicemail processing failed:', err);
    }
  })();
});

function escapeXml(unsafe: string): string {
  return unsafe.replace(/[<>&'"]/g, (c) => {
    switch (c) {
      case '<': return '&lt;';
      case '>': return '&gt;';
      case '&': return '&amp;';
      case '\'': return '&apos;';
      case '"': return '&quot;';
      default: return c;
    }
  });
}

export default router;
