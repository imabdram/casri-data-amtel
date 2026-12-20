-- Account suspension is tracked on app.account_members.status, which every access
-- check reads. app.accounts.status was never read or written, so remove it.
ALTER TABLE app.accounts DROP COLUMN IF EXISTS status;
