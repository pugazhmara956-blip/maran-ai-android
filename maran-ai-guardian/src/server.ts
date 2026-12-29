import express, { Request, Response } from 'express';
import cors from 'cors';
import dotenv from 'dotenv';
import telephonyRouter from './routes/telephony.js';
import callsRouter from './routes/calls.js';
import authRouter from './routes/auth.js';
import { actionsRouter, agentRouter, notesRouter } from './routes/actions.js';

// Load environment variables
dotenv.config();

const app = express();
const port = parseInt(process.env.PORT || '3000', 10);

// Global Middlewares
app.use(cors());

// Parse standard JSON payloads
app.use(express.json());

// Parse application/x-www-form-urlencoded (critical for telephony webhooks like Exotel)
app.use(express.urlencoded({ extended: true }));

// Health Check Endpoint
app.get('/health', (req: Request, res: Response) => {
  res.status(200).json({
    status: 'healthy',
    service: 'MARAN AI Guardian & Integrator Backend',
    version: '3.0.0',
    timestamp: new Date().toISOString(),
  });
});

// Mount Feature Routers
app.use('/api/telephony', telephonyRouter);
app.use('/api/calls', callsRouter);
app.use('/api/auth', authRouter);
app.use('/api/actions', actionsRouter);
app.use('/api/agent', agentRouter);
app.use('/api/notes', notesRouter);

// Root Welcome Endpoint
app.get('/', (req: Request, res: Response) => {
  res.status(200).json({
    name: 'MARAN AI - The Guardian & Integrator Backend',
    description: 'Autonomous voice agent, Google Workspace integrator & Human-in-the-Loop approval system powered by Gemini 3.5 Flash Lite',
    version: '3.0.0',
    endpoints: {
      health: 'GET /health',
      // Phase 2 Telephony
      incomingCall: 'POST /api/telephony/incoming-call',
      processSpeech: 'POST /api/telephony/process-speech',
      callLogs: 'GET /api/calls',
      // Phase 3 Google Workspace & Approvals
      googleAuth: 'GET /api/auth/google',
      googleAuthCallback: 'GET /api/auth/google/callback',
      googleAuthStatus: 'GET /api/auth/google/status',
      agentPlan: 'POST /api/agent/plan',
      listActions: 'GET /api/actions?status=PENDING',
      approveAction: 'POST /api/actions/:id/approve',
      rejectAction: 'POST /api/actions/:id/reject',
      listNotes: 'GET /api/notes',
      createNote: 'POST /api/notes',
      deleteNote: 'DELETE /api/notes/:id',
    },
  });
});

// Start Server
app.listen(port, () => {
  console.log(`=========================================`);
  console.log(`🛡️ MARAN AI Guardian & Integrator Backend Running`);
  console.log(`📡 Listening on Port: ${port}`);
  console.log(`🤖 Model: ${process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite'}`);
  console.log(`🌐 Public Base URL: ${process.env.PUBLIC_BASE_URL || 'http://localhost:' + port}`);
  console.log(`=========================================`);
});

export default app;
