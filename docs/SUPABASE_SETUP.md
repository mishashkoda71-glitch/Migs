# Supabase setup for Migs

This project uses a custom username/password API implemented as a Supabase Edge Function. It deliberately does not use Supabase Auth email/password because Migs accounts must not require an email address.

## 1. Create a Supabase project

Create a project in the Supabase dashboard. Choose a strong database password and keep it private.

## 2. Apply the database migration

Open **SQL Editor** and run the complete contents of:
`supabase/migrations/20261223000100_initial_schema.sql`

The tables have RLS enabled and direct access for `anon` and `authenticated` revoked. The Edge Function uses the service-role key server-side.

## 3. Deploy the Edge Function

Install the Supabase CLI on a trusted computer, log in, link the project, and set these function secrets:

- `MIGS_TOKEN_SECRET`: a random secret of at least 32 characters. Generate it locally; never put it in GitHub or the Android app.
- Supabase supplies `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` to Edge Functions automatically.

Deploy function `migs-api` from `supabase/functions/migs-api`.

The function has JWT verification disabled at the platform gateway because it uses its own HMAC-signed Migs session token. The function itself verifies that token before every protected operation. Do not remove that verification.

## 4. Android app configuration

The Android app will need only:
- the project URL (public endpoint);
- the public anon/publishable key (not a secret).

It must never contain the service-role key or `MIGS_TOKEN_SECRET`.

## API endpoints

- `POST /functions/v1/migs-api/auth/register`
- `POST /functions/v1/migs-api/auth/login`
- `GET /functions/v1/migs-api/me`
- `POST /functions/v1/migs-api/conversations/direct`
- `POST /functions/v1/migs-api/conversations/{id}/messages`
- `GET /functions/v1/migs-api/conversations/{id}/messages?after={cursor}&limit=50`

All protected endpoints require `Authorization: Bearer <Migs access token>`.

## Security status and limitations

This is an initial backend foundation, not a production-ready public messenger. Before public launch add automated security tests, rate limiting and abuse controls, token revocation/refresh, account deletion, operational monitoring, and a reviewed recovery flow. The initial session token expires after seven days. The function currently uses bcrypt password hashes and HMAC-signed tokens. HTTPS is provided by Supabase endpoints.

The initial API supports direct text conversations only. It does not provide end-to-end encryption, groups, channels, attachments, push notifications, or calls.
