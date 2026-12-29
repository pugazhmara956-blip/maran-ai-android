import express, { Request, Response } from 'express';
import cors from 'cors';
import dotenv from 'dotenv';
import telephonyRouter from './routes/telephony.js';
import callsRouter from './routes/calls.js';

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
    service: 'MARAN AI Guardian Voice Agent',
    version: '2.0.0',
    timestamp: new Date().toISOString(),
  });
});

// Mount Feature Routers
app.use('/api/telephony', telephonyRouter);
app.use('/api/calls', callsRouter);

// Root Welcome Endpoint
app.get('/', (req: Request, res: Response) => {
  res.status(200).json({
    name: 'MARAN AI - The Guardian Backend',
    description: 'Missed-call AI voice agent powered by Gemini 3.5 Flash Lite, Exotel, and Supabase',
    endpoints: {
      health: 'GET /health',
      incomingCall: 'POST /api/telephony/incoming-call',
      processSpeech: 'POST /api/telephony/process-speech',
      callLogs: 'GET /api/calls',
    },
  });
});

// Start Server
app.listen(port, () => {
  console.log(`=========================================`);
  console.log(`🛡️ MARAN AI Guardian Backend Running`);
  console.log(`📡 Listening on Port: ${port}`);
  console.log(`🤖 Model: ${process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite'}`);
  console.log(`🌐 Public Base URL: ${process.env.PUBLIC_BASE_URL || 'http://localhost:' + port}`);
  console.log(`=========================================`);
});

export default app;
