CREATE TABLE users(id TEXT PRIMARY KEY,email TEXT NOT NULL UNIQUE,password_hash TEXT NOT NULL,salt TEXT NOT NULL,duress_hash TEXT,duress_salt TEXT,recovery_hash TEXT NOT NULL,created_at INTEGER NOT NULL);
--> statement-breakpoint
CREATE TABLE devices(id TEXT NOT NULL,user_id TEXT NOT NULL REFERENCES users(id),public_key TEXT NOT NULL,label TEXT NOT NULL,trusted INTEGER NOT NULL DEFAULT 0,flagged INTEGER NOT NULL DEFAULT 0,context TEXT NOT NULL,last_seen INTEGER NOT NULL,PRIMARY KEY(id,user_id));
--> statement-breakpoint
CREATE TABLE flows(id TEXT PRIMARY KEY,user_id TEXT NOT NULL,device_id TEXT NOT NULL,public_key TEXT NOT NULL,label TEXT NOT NULL,context TEXT NOT NULL,band TEXT NOT NULL,steps TEXT NOT NULL,completed TEXT NOT NULL,reasons TEXT NOT NULL,nonce TEXT NOT NULL,expires_at INTEGER NOT NULL,state TEXT NOT NULL,version INTEGER NOT NULL DEFAULT 0,attempts INTEGER NOT NULL DEFAULT 0);
--> statement-breakpoint
CREATE TABLE sessions(id TEXT PRIMARY KEY,user_id TEXT NOT NULL,device_id TEXT NOT NULL,scope TEXT NOT NULL,created_at INTEGER NOT NULL,last_active INTEGER NOT NULL,revoked INTEGER NOT NULL DEFAULT 0);
--> statement-breakpoint
CREATE TABLE events(id TEXT PRIMARY KEY,user_id TEXT NOT NULL,device_id TEXT,session_id TEXT,type TEXT NOT NULL,band TEXT,detail TEXT NOT NULL,created_at INTEGER NOT NULL);
--> statement-breakpoint
CREATE TABLE items(id TEXT PRIMARY KEY,user_id TEXT NOT NULL,title TEXT NOT NULL,kind TEXT NOT NULL,mime TEXT NOT NULL,sensitive INTEGER NOT NULL,body TEXT NOT NULL,created_at INTEGER NOT NULL);
--> statement-breakpoint
CREATE TABLE limits(bucket TEXT PRIMARY KEY,count INTEGER NOT NULL,expires_at INTEGER NOT NULL);
--> statement-breakpoint
CREATE INDEX events_user_time ON events(user_id,created_at);
--> statement-breakpoint
CREATE INDEX sessions_user ON sessions(user_id,revoked);
