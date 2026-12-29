import { Request, Response, NextFunction } from 'express';

/**
 * Middleware to verify shared API_AUTH_TOKEN via Authorization: Bearer <token>
 */
export function authenticateBearerToken(req: Request, res: Response, next: NextFunction): void {
  const expectedToken = process.env.API_AUTH_TOKEN;

  if (!expectedToken) {
    console.warn('[AuthMiddleware] Warning: API_AUTH_TOKEN is not set in environment variables. Access is unprotected.');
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
