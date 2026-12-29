import { Router, Request, Response } from 'express';
import { googleAuthService } from '../services/googleAuthService.js';
import { authenticateBearerToken } from '../middlewares/authMiddleware.js';

const router = Router();

/**
 * GET /api/auth/google
 * Initiates Google OAuth2 consent flow and redirects to Google.
 */
router.get('/google', (req: Request, res: Response) => {
  try {
    const authUrl = googleAuthService.getAuthorizationUrl();
    res.redirect(authUrl);
  } catch (error) {
    console.error('[AuthRoute] Failed to generate Google authorization URL:', error);
    res.status(500).send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>MARAN AI - Auth Error</title>
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0f172a; color: #f8fafc; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 16px; }
            .card { background: #1e293b; border-radius: 16px; padding: 32px; max-width: 480px; width: 100%; border: 1px solid #ef4444; }
            h2 { color: #ef4444; margin-top: 0; }
            p { color: #cbd5e1; line-height: 1.6; }
            code { background: #0f172a; padding: 4px 8px; border-radius: 6px; font-size: 13px; color: #fca5a5; display: block; margin-top: 12px; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>⚠️ Google OAuth Configuration Missing</h2>
            <p>Ensure <code>GOOGLE_CLIENT_ID</code>, <code>GOOGLE_CLIENT_SECRET</code>, and <code>GOOGLE_REDIRECT_URI</code> are properly configured in server environment variables.</p>
          </div>
        </body>
      </html>
    `);
  }
});

/**
 * GET /api/auth/google/callback
 * Handles OAuth2 redirect from Google, encrypts refresh token, stores in Supabase,
 * and displays an attractive success UI.
 */
router.get('/google/callback', async (req: Request, res: Response) => {
  const code = req.query.code as string;
  const errorParam = req.query.error as string;

  if (errorParam) {
    console.error('[AuthRoute] Google OAuth returned error parameter:', errorParam);
    res.status(400).send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>Google Auth Cancelled</title>
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0f172a; color: #f8fafc; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 16px; }
            .card { background: #1e293b; border-radius: 16px; padding: 32px; max-width: 480px; width: 100%; border: 1px solid #f59e0b; }
            h2 { color: #f59e0b; margin-top: 0; }
            p { color: #cbd5e1; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>Access Not Granted</h2>
            <p>Google OAuth flow was cancelled or declined: <strong>${escapeHtml(errorParam)}</strong>.</p>
            <p>You can close this tab and retry from the MARAN AI app.</p>
          </div>
        </body>
      </html>
    `);
    return;
  }

  if (!code) {
    res.status(400).send('Missing authorization code in query parameters.');
    return;
  }

  try {
    const { email } = await googleAuthService.handleCallback(code);

    res.status(200).send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>MARAN AI - Google Workspace Connected</title>
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <style>
            body {
              font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
              background: #090d16;
              color: #f8fafc;
              display: flex;
              align-items: center;
              justify-content: center;
              min-height: 100vh;
              margin: 0;
              padding: 20px;
            }
            .card {
              background: #131b2e;
              border: 1px solid #22c55e;
              border-radius: 20px;
              padding: 36px 32px;
              max-width: 460px;
              width: 100%;
              text-align: center;
              box-shadow: 0 20px 40px rgba(0,0,0,0.4);
            }
            .icon {
              font-size: 52px;
              margin-bottom: 12px;
            }
            h1 {
              color: #22c55e;
              font-size: 24px;
              margin: 0 0 12px;
            }
            p {
              color: #94a3b8;
              font-size: 15px;
              line-height: 1.6;
              margin: 0 0 24px;
            }
            .badge {
              display: inline-block;
              background: #1e293b;
              color: #38bdf8;
              padding: 8px 16px;
              border-radius: 9999px;
              font-weight: 600;
              font-size: 14px;
              margin-bottom: 24px;
              border: 1px solid #334155;
            }
            .instructions {
              background: #0f172a;
              border-radius: 12px;
              padding: 16px;
              text-align: left;
              font-size: 13px;
              color: #cbd5e1;
            }
            .instructions ul {
              margin: 8px 0 0;
              padding-left: 20px;
            }
            .instructions li {
              margin-bottom: 6px;
            }
          </style>
        </head>
        <body>
          <div class="card">
            <div class="icon">✨</div>
            <h1>Workspace Connected!</h1>
            <p>MARAN AI is now authenticated with your Google Workspace.</p>
            <div class="badge">${escapeHtml(email)}</div>
            <div class="instructions">
              <strong>Active Capabilities:</strong>
              <ul>
                <li>Gmail: Read unread messages & compose drafts/emails</li>
                <li>Google Calendar: Check schedule & stage events</li>
                <li>Google Tasks: Create to-do actions</li>
                <li>Human-in-the-Loop: Zero writes without your explicit approval</li>
              </ul>
            </div>
            <p style="margin-top: 24px; font-size: 14px; color: #64748b;">
              You can safely close this browser window and return to the MARAN AI Android app.
            </p>
          </div>
        </body>
      </html>
    `);
  } catch (err: unknown) {
    const errorMsg = err instanceof Error ? err.message : String(err);
    console.error('[AuthRoute] Callback exchange failed:', err);

    res.status(500).send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>MARAN AI - Connection Failed</title>
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0f172a; color: #f8fafc; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 16px; }
            .card { background: #1e293b; border-radius: 16px; padding: 32px; max-width: 480px; width: 100%; border: 1px solid #ef4444; }
            h2 { color: #ef4444; margin-top: 0; }
            p { color: #cbd5e1; }
            code { background: #0f172a; padding: 8px 12px; border-radius: 6px; font-size: 13px; color: #fca5a5; display: block; word-break: break-all; margin: 12px 0; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>⚠️ Connection Failed</h2>
            <p>Failed to exchange Google OAuth authorization code:</p>
            <code>${escapeHtml(errorMsg)}</code>
            <p>Please check your server logs or try connecting again from the app.</p>
          </div>
        </body>
      </html>
    `);
  }
});

/**
 * GET /api/auth/google/status
 * Returns connection state and email for currently linked Google account.
 */
router.get('/google/status', authenticateBearerToken, async (req: Request, res: Response) => {
  try {
    const status = await googleAuthService.getAuthStatus();
    res.status(200).json({
      success: true,
      data: status,
    });
  } catch (error) {
    console.error('[AuthRoute] Error checking auth status:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to verify Google Workspace connection status.',
    });
  }
});

function escapeHtml(str: string): string {
  return str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}

export default router;
