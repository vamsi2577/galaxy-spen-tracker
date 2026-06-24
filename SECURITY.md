# Security Policy

## Reporting a vulnerability

If you discover a security issue, please **do not open a public issue**. Instead,
use GitHub's private vulnerability reporting:

1. Go to the **Security** tab of this repository.
2. Click **"Report a vulnerability"**.

Please include steps to reproduce and the affected version. You can expect an
initial response within a reasonable time, and coordinated disclosure once a fix
is available.

## Scope & data handling

- The app has **no backend** and transmits no user data. Location history is stored
  only in the on-device database.
- No secrets (API keys, keystores) are required to build or run the app. Anything
  sensitive belongs in `local.properties` or CI secrets, both of which are
  git-ignored / never committed.

## Supported versions

Only the latest release on the `main` branch is supported with security fixes.
