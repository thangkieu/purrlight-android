# Purrlight website

A plain static site (no build step) served by a Cloudflare Worker with static assets, set up the same way as Purrdo's.
Everything the site serves is in `public/`: the homepage, `/privacy` and `/terms`.

## Deploy with Cloudflare Workers Builds (every push to main)

1. Cloudflare dashboard > Workers & Pages > Create > Import a repository.
2. Pick `thangkieu/purrlight-android` (the GitHub app needs access to it).
3. Settings:
   - Project name: `purrlight-site` (must match `name` in `wrangler.jsonc`)
   - Root directory: `website`
   - Build command: leave empty
   - Deploy command: `npx wrangler deploy`
4. The address `purrlight.purrspective.uk` is set in `wrangler.jsonc`, so the deploy adds it with its DNS record
   and certificate. If the deploy says the name already has a DNS record, delete that record and deploy again.

To deploy from a computer: `npm install`, `npx wrangler login`, `npm run deploy`. `npm run dev` serves it locally.

## Google consent screen

In Google Cloud console > Google Auth Platform > Branding:

- App name: `Purrlight`
- Application home page: `https://purrlight.purrspective.uk/`
- Privacy policy: `https://purrlight.purrspective.uk/privacy`
- Terms of service: `https://purrlight.purrspective.uk/terms`
- Authorised domain: `purrspective.uk`, verified in Google Search Console by an owner or editor of the Cloud project

A Cloud project has one consent screen, so a project shared with Purrdo shows one name and one set of links for both apps.

## Keeping it true

The privacy policy describes what the code does today: `DriveBackup.kt`, `Backup.kt`, `Settings.kt`, the manifest and
the backup rules. When one of those changes what is stored or sent, change the policy and its date in the same pull request.
