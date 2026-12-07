# Test credentials (preview only)
Panel sign-in is Emergent-managed Clerk, Google only. No passwords are seeded.
- Real admin: mehmet52bay@gmail.com (ADMIN_EMAIL) – becomes admin on first verified Google sign-in.
- Clerk dev test users (created through the Clerk backend API, roles set in `users` collection, env=preview):
  - admin+clerk_test@example.com – role admin
  - member+clerk_test@example.com – role member (no panel access)
- Signed-in API/UI testing: `cd /app/backend && /root/.venv/bin/python tests/panel_check.py` (mints session tokens, runs 27 checks, writes a one-time sign-in ticket to /root/ticket for `window.Clerk.client.signIn.create({strategy:"ticket", ticket})`).
- Requests to the preview URL need a non-default User-Agent (python-urllib is blocked with 403/1010).
