# Admin and User Websites: Vercel Deployment

This guide describes how to host two separate websites from the same Git repository: one for administrators and one for users. Each site is a separate Vercel project, while both projects connect to this repository.

## Suggested repository layout

Keep the Android app and both websites in the existing repository:

```text
casri-data-amtel/
  app/                 # Android application
  admin-web/            # Admin website
  user-web/             # User website
```

Each website should have its own `package.json`, framework configuration, and build scripts in its folder. The exact build settings depend on the framework selected for each site.

## Create the Vercel projects

1. Push the repository to GitHub, GitLab, or Bitbucket and make sure the website folders are committed.
2. In Vercel, choose **Add New → Project** and import the repository.
3. Create the admin project and set **Root Directory** to `admin-web`.
4. Create another Vercel project from the same repository and set **Root Directory** to `user-web`.
5. For each project, confirm the detected framework, install command, build command, and output directory. Vercel usually detects these from the framework and project configuration; use the settings expected by the app in that folder.
6. Deploy each project. Vercel will build each project from its configured root directory.

## Deployments from Git

Connect each Vercel project to the same Git repository and choose the production branch, commonly `main`. Commits pushed to that branch trigger production deployments. Other branches and pull requests can create preview deployments, depending on each project's Git settings.

Because both Vercel projects use the same repository, a change anywhere in the repository may cause both projects to be considered for a deployment. If desired, configure **Ignored Build Step** for each project so it skips a build when that site's folder has no relevant changes. Verify the behavior with a preview deployment before relying on it.

## Domains

Assign a domain to each Vercel project, for example:

- Admin: `admin.example.com`
- User site: `app.example.com` or `example.com`

Add the domain under the corresponding Vercel project's **Settings → Domains**, then follow Vercel's DNS instructions at the domain provider. The two projects can use different domains or subdomains.

## Configuration and security

- Add environment variables separately in each Vercel project's **Settings → Environment Variables**. Use the relevant Development, Preview, and Production scopes.
- Never commit secrets, API keys, or production credentials to Git. Browser-side variables are visible to site visitors if the framework bundles them into client code; keep private credentials on a trusted server.
- The admin site should enforce authorization in its server/API layer. Hiding admin pages in the interface alone does not protect administrative data or actions.
- Vercel hosts the websites; it does not automatically provide a shared backend or connect the websites to the Android app's local database. Decide separately what backend and data access the sites need.

## Key point

One repository is enough. Use two Vercel projects with different root directories so each site has its own deployment settings, URL, and environment variables. The Android app can remain in the repository without being deployed to Vercel.
