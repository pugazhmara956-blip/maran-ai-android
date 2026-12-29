import { Router, Request, Response } from 'express';
import { authenticateBearerToken } from '../middlewares/authMiddleware.js';
import { plannerService } from '../services/plannerService.js';
import { supabaseService } from '../services/supabaseService.js';
import { googleActionsService } from '../services/googleActionsService.js';
import {
  ActionStatus,
  EmailPayload,
  EventPayload,
  TaskPayload,
  NotePayload,
} from '../types/index.js';

export const agentRouter = Router();
export const actionsRouter = Router();
export const notesRouter = Router();

// Protect all actions, agent, and notes routes with Bearer token authentication
agentRouter.use(authenticateBearerToken);
actionsRouter.use(authenticateBearerToken);
notesRouter.use(authenticateBearerToken);

// ==========================================
// Agent / Planner Endpoints (/api/agent)
// ==========================================

/**
 * POST /api/agent/plan
 * Processes a user message through Gemini 3.5 Flash Lite + read-only context.
 * Inserts proposed actions into pending_actions with PENDING status.
 * NEVER executes write actions directly.
 */
agentRouter.post('/plan', async (req: Request, res: Response) => {
  const { message } = req.body;

  if (!message || typeof message !== 'string' || message.trim().length === 0) {
    res.status(400).json({
      success: false,
      error: 'Invalid request: "message" string field is required in request body.',
    });
    return;
  }

  try {
    const planResult = await plannerService.planActions(message.trim());
    res.status(200).json({
      success: true,
      reply: planResult.reply,
      actions: planResult.actions,
    });
  } catch (error) {
    console.error('[AgentRoute] Error generating plan:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to generate action plan.',
    });
  }
});

// ==========================================
// Approval Queue Endpoints (/api/actions)
// ==========================================

/**
 * GET /api/actions
 * Lists actions from the approval queue, optionally filtered by status (e.g. ?status=PENDING).
 */
actionsRouter.get('/', async (req: Request, res: Response) => {
  try {
    const statusQuery = req.query.status as string | undefined;
    const status = statusQuery ? (statusQuery.toUpperCase() as ActionStatus) : undefined;

    const actions = await supabaseService.getPendingActions(status);
    res.status(200).json({
      success: true,
      count: actions.length,
      data: actions,
    });
  } catch (error) {
    console.error('[ActionsRoute] Error listing actions:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to list pending actions.',
    });
  }
});

/**
 * POST /api/actions/:id/approve
 * Human-in-the-Loop gate: executes the staged action ONLY when explicitly approved by Maran.
 */
actionsRouter.post('/:id/approve', async (req: Request, res: Response) => {
  const id = req.params.id as string;

  try {
    const action = await supabaseService.getActionById(id);
    if (!action) {
      res.status(404).json({
        success: false,
        error: `Action with ID ${id} not found.`,
      });
      return;
    }

    if (action.status !== 'PENDING') {
      res.status(400).json({
        success: false,
        error: `Action ${id} cannot be approved because its current status is '${action.status}'.`,
      });
      return;
    }

    // Execute corresponding action according to its action_type
    let executionResult: Record<string, unknown> = {};

    try {
      switch (action.action_type) {
        case 'SEND_EMAIL': {
          const payload = action.payload as unknown as EmailPayload;
          executionResult = await googleActionsService.executeSendEmail(payload);
          break;
        }

        case 'DRAFT_EMAIL': {
          const payload = action.payload as unknown as EmailPayload;
          executionResult = await googleActionsService.executeDraftEmail(payload);
          break;
        }

        case 'CREATE_EVENT': {
          const payload = action.payload as unknown as EventPayload;
          executionResult = await googleActionsService.executeCreateEvent(payload);
          break;
        }

        case 'CREATE_TASK': {
          const payload = action.payload as unknown as TaskPayload;
          executionResult = await googleActionsService.executeCreateTask(payload);
          break;
        }

        case 'SAVE_NOTE': {
          const payload = action.payload as unknown as NotePayload;
          const note = await supabaseService.createNote({
            title: payload.title || action.title,
            content: payload.content || '',
            tags: payload.tags || [],
          });
          executionResult = { noteId: note.id, title: note.title };
          break;
        }

        default:
          throw new Error(`Unsupported action type: ${action.action_type}`);
      }

      // Mark as EXECUTED
      const updated = await supabaseService.updateActionStatus(id, 'EXECUTED', executionResult);

      res.status(200).json({
        success: true,
        status: 'EXECUTED',
        result: executionResult,
        action: updated,
      });
    } catch (execError: unknown) {
      const errMsg = execError instanceof Error ? execError.message : String(execError);
      console.error(`[ActionsRoute] Execution failed for action ${id}:`, execError);

      const failedAction = await supabaseService.updateActionStatus(id, 'FAILED', undefined, errMsg);

      res.status(500).json({
        success: false,
        status: 'FAILED',
        error: errMsg,
        action: failedAction,
      });
    }
  } catch (error) {
    console.error(`[ActionsRoute] Error processing approval for ${id}:`, error);
    res.status(500).json({
      success: false,
      error: 'Failed to process approval request.',
    });
  }
});

/**
 * POST /api/actions/:id/reject
 * Explicitly rejects and cancels a staged action.
 */
actionsRouter.post('/:id/reject', async (req: Request, res: Response) => {
  const id = req.params.id as string;

  try {
    const action = await supabaseService.getActionById(id);
    if (!action) {
      res.status(404).json({
        success: false,
        error: `Action with ID ${id} not found.`,
      });
      return;
    }

    if (action.status !== 'PENDING') {
      res.status(400).json({
        success: false,
        error: `Action ${id} cannot be rejected because its current status is '${action.status}'.`,
      });
      return;
    }

    const updated = await supabaseService.updateActionStatus(id, 'REJECTED');

    res.status(200).json({
      success: true,
      status: 'REJECTED',
      action: updated,
    });
  } catch (error) {
    console.error(`[ActionsRoute] Error rejecting action ${id}:`, error);
    res.status(500).json({
      success: false,
      error: 'Failed to reject action.',
    });
  }
});

// ==========================================
// Notes Endpoints (/api/notes)
// ==========================================

/**
 * GET /api/notes
 * Returns recent notes.
 */
notesRouter.get('/', async (req: Request, res: Response) => {
  try {
    const limit = Math.min(parseInt(String(req.query.limit || '50'), 10) || 50, 100);
    const notes = await supabaseService.getNotes(limit);
    res.status(200).json({
      success: true,
      count: notes.length,
      data: notes,
    });
  } catch (error) {
    console.error('[NotesRoute] Error fetching notes:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to fetch notes.',
    });
  }
});

/**
 * POST /api/notes
 * Directly creates a personal note.
 */
notesRouter.post('/', async (req: Request, res: Response) => {
  const { title, content, tags } = req.body;

  if (!title || !content) {
    res.status(400).json({
      success: false,
      error: 'Both "title" and "content" are required to create a note.',
    });
    return;
  }

  try {
    const note = await supabaseService.createNote({
      title: String(title),
      content: String(content),
      tags: Array.isArray(tags) ? tags.map(String) : [],
    });

    res.status(201).json({
      success: true,
      data: note,
    });
  } catch (error) {
    console.error('[NotesRoute] Error creating note:', error);
    res.status(500).json({
      success: false,
      error: 'Failed to create note.',
    });
  }
});

/**
 * DELETE /api/notes/:id
 * Deletes a note by ID.
 */
notesRouter.delete('/:id', async (req: Request, res: Response) => {
  const id = req.params.id as string;

  try {
    const success = await supabaseService.deleteNote(id);
    if (!success) {
      res.status(404).json({
        success: false,
        error: `Note ${id} not found or could not be deleted.`,
      });
      return;
    }

    res.status(200).json({
      success: true,
      message: `Note ${id} deleted successfully.`,
    });
  } catch (error) {
    console.error(`[NotesRoute] Error deleting note ${id}:`, error);
    res.status(500).json({
      success: false,
      error: 'Failed to delete note.',
    });
  }
});

export default actionsRouter;
