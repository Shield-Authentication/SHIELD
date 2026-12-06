CREATE TABLE authenticator_pins(user_id TEXT PRIMARY KEY REFERENCES users(id),pin_hash TEXT NOT NULL,salt TEXT NOT NULL,failures INTEGER NOT NULL DEFAULT 0,locked_until INTEGER NOT NULL DEFAULT 0,updated_at INTEGER NOT NULL);
--> statement-breakpoint
