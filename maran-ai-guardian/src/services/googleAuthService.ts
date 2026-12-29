import { google } from 'googleapis';
import type { OAuth2Client } from 'google-auth-library';
import { supabaseService } from './supabaseService.js';
import { encryptToken, decryptToken } from '../utils/crypto.js';

export const GOOGLE_SCOPES = [
  'https://www.googleapis.com/auth/gmail.readonly',
  'https://www.googleapis.com/auth/gmail.compose',
  'https://www.googleapis.com/auth/calendar.events',
  'https://www.googleapis.com/auth/tasks',
  'https://www.googleapis.com/auth/userinfo.email',
];

export class GoogleAuthService {
  private clientId: string;
  private clientSecret: string;
  private redirectUri: string;

  constructor() {
    this.clientId = process.env.GOOGLE_CLIENT_ID || '';
    this.clientSecret = process.env.GOOGLE_CLIENT_SECRET || '';
    this.redirectUri = process.env.GOOGLE_REDIRECT_URI || '';
  }

  createOAuth2Client(): OAuth2Client {
    if (!this.clientId || !this.clientSecret || !this.redirectUri) {
      throw new Error(
        'Google OAuth credentials missing. Ensure GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, and GOOGLE_REDIRECT_URI are set.'
      );
    }
    return new google.auth.OAuth2(this.clientId, this.clientSecret, this.redirectUri);
  }

  /**
   * Generates Google OAuth2 consent screen URL with offline access to retrieve a refresh token.
   */
  getAuthorizationUrl(): string {
    const oauth2Client = this.createOAuth2Client();
    return oauth2Client.generateAuthUrl({
      access_type: 'offline',
      prompt: 'consent',
      scope: GOOGLE_SCOPES,
    });
  }

  /**
   * Handles the OAuth2 redirect callback code, encrypts refresh token, and stores in database.
   */
  async handleCallback(code: string): Promise<{ email: string }> {
    const oauth2Client = this.createOAuth2Client();
    const { tokens } = await oauth2Client.getToken(code);
    oauth2Client.setCredentials(tokens);

    // Retrieve user email to index the token
    const oauth2 = google.oauth2({ version: 'v2', auth: oauth2Client });
    const userInfo = await oauth2.userinfo.get();
    const userEmail = userInfo.data.email;

    if (!userEmail) {
      throw new Error('Unable to retrieve Google user email from OAuth callback.');
    }

    if (!tokens.refresh_token) {
      // Check if we already have an existing refresh token for this user
      const existing = await supabaseService.getGoogleRefreshToken(userEmail);
      if (!existing) {
        throw new Error(
          'No refresh token returned by Google. Revoke app permissions in Google Account security settings and reconnect.'
        );
      }
      return { email: userEmail };
    }

    const encryptedToken = encryptToken(tokens.refresh_token);
    const scopesStr = (tokens.scope || GOOGLE_SCOPES.join(' ')).trim();

    await supabaseService.saveGoogleRefreshToken(userEmail, encryptedToken, scopesStr);

    return { email: userEmail };
  }

  /**
   * Returns an authenticated OAuth2Client configured with the decrypted refresh token.
   */
  async getAuthenticatedClient(email?: string): Promise<OAuth2Client> {
    const tokenRecord = await supabaseService.getGoogleRefreshToken(email);
    if (!tokenRecord) {
      throw new Error('No Google Workspace account connected. Please authenticate via /api/auth/google.');
    }

    const decryptedRefreshToken = decryptToken(tokenRecord.encrypted_refresh_token);
    const oauth2Client = this.createOAuth2Client();
    oauth2Client.setCredentials({
      refresh_token: decryptedRefreshToken,
    });

    return oauth2Client;
  }

  /**
   * Checks whether Google Workspace is currently connected.
   */
  async getAuthStatus(): Promise<{ connected: boolean; email?: string }> {
    try {
      const record = await supabaseService.getGoogleRefreshToken();
      if (!record) {
        return { connected: false };
      }
      return { connected: true, email: record.user_email };
    } catch {
      return { connected: false };
    }
  }
}

export const googleAuthService = new GoogleAuthService();
