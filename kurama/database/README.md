# database/

`schema.sql` holds the L2 long-term memory table and the L3 documents table. `backend/kurama/memory.py` loads it on startup.

Values are encrypted by the application before they are written. Move to SQLCipher or PostgreSQL when the deployment needs it.
