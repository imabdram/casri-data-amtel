# Admin Website: Vercel Deployment

The first online web deliverable is the protected administrator website in `admin-web/`, deployed from this repository to Vercel. An operator-facing website is a later phase and is not part of the initial deployment.

## Suggested repository layout

Keep the Android app and both websites in the existing repository:

```text
casri-data-amtel/
  app/                 # Android application
  admin-web/            # Admin website
```

Each website should have its own `package.json`, framework configuration, and build scripts in its folder. The exact build settings depend on the framework selected for each site.

## Create the Vercel projects

**Current status (2026-12-16):** The `admin-web` Vercel project is created under the `sales-qardho` team, rooted at `admin-web/`, and connected to `imabdram/casri-data-amtel` on GitHub with `main` as the production branch. Production is deployed at `https://admin-web-two-flax.vercel.app` with production Neon settings, production migrations applied, and the first administrator bootstrapped. Preview uses Neon development settings. Operator creation now uses a 15-second auth-service timeout and a 25-second browser timeout, returns clear error responses, and cleans up a Better Auth user if the app mapping fails.

1. Push the repository to GitHub, GitLab, or Bitbucket and make sure the website folders are committed.
2. In Vercel, choose **Add New → Project** and import the repository.
3. Create the admin project and set **Root Directory** to `admin-web`.
4. Confirm the detected framework, install command, build command, and output directory expected by `admin-web/`.
5. Set the environment values described in `admin-web/README.md`, then deploy a Preview and verify authorization before Production.

## Deployments from Git

Connect each Vercel project to the same Git repository and choose the production branch, commonly `main`. Commits pushed to that branch trigger production deployments. Other branches and pull requests can create preview deployments, depending on each project's Git settings.

Configure **Ignored Build Step** if Android-only changes should skip the admin site build; verify with a preview deployment.

## Domains

Assign a domain to each Vercel project, for example:

- Admin: a dedicated admin subdomain such as `admin.example.com`

Add the domain under the corresponding Vercel project's **Settings → Domains**, then follow Vercel's DNS instructions at the domain provider. The two projects can use different domains or subdomains.

## Configuration and security

- Add environment variables separately in each Vercel project's **Settings → Environment Variables**. Use the relevant Development, Preview, and Production scopes.
- Never commit secrets, API keys, or production credentials to Git. Browser-side variables are visible to site visitors if the framework bundles them into client code; keep private credentials on a trusted server.
- The admin site should enforce authorization in its server/API layer. Hiding admin pages in the interface alone does not protect administrative data or actions.
- Vercel hosts the websites; it does not automatically provide a shared backend or connect the websites to the Android app's local database. Decide separately what backend and data access the sites need.

## Key point

Neon is the shared PostgreSQL and Managed Better Auth backend. Android and web clients call the protected Next.js API; neither client receives database credentials. Room remains the phone's local operating database. Keep development credentials in Vercel Preview and production credentials in Production only. Configure a trusted site origin before admin/operator setup. Admins set initial passwords; Better Auth hashes and stores them in Neon Auth. Users must change the initial password at first sign-in. No email sender is required. Android customer outbox/pull sync and WorkManager background sync are implemented and covered by local tests; cross-device, device-level, and production-build verification remain.

One Vercel project rooted at `admin-web/` is the first web deployment. The Android app remains in the repository and is not deployed to Vercel.
