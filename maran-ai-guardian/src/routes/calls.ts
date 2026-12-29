import { Router, Request, Response } from 'express';
import { supabaseService } from '../services/supabaseService.js';

const router = Router();

/**
 * Middleware to verify shared API_AUTH_TOKEN via Bearer header.
 */
function authenticateBearerToken(req: Request, res: Response, next: () => void): void {
  const expectedToken = process.env.API_AUTH_TOKEN;

  // If no auth token is configured, log warning but allow request (or reject if strict)
  if (!expectedToken) {
    console.warn('[Auth] Warning: API_AUTH_TOKEN is not set in environment variables. Access is unprotected.');
    return next();
  }

  const authHeader = req.headers['authorization'];
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    res.status(401).json({
      success: false,
      error: 'Unauthorized: Missing or malformed Authorization header. Expected Bearer <token>.',
    });
    return;
  }

  const token = authHeader.substring(7).trim();
  if (token !== expectedToken.trim()) {
    res.status(403).json({
      success: false,
      error: 'Forbidden: Invalid API authorization token.',
    });
    return;
  }

  next();
}

/**
 * GET /api/calls
 * Returns latest 50 call logs ordered by created_at desc.
 */
router.get('/', authenticateBearerToken, async (req: Request, res: Response) => {
  try {
    const limit = Math.min(parseInt(String(req.query.limit || '50'), 10) || 50, 100);
    const logs = await supabaseService.getRecentCallLogs(limit);

    res.status(200).json({
      success: true,
      count: logs.length,
      data: logs,
    });
  } catch (error) {
    console.error('[CallsRoute] Error retrieving call logs:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to retrieve call logs.',
    });
  }
});

export default router;
