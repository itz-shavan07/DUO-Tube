# Security Policy

Security is taken seriously. Please report suspected vulnerabilities responsibly so they can be assessed and addressed without exposing users.

## Supported versions

The latest stable Android release published on the [DUO Tube Releases page](https://github.com/itz-shavan07/DUO-Tube/releases) is the primary supported version for security fixes. Older versions may not receive fixes.

## Report privately

**Do not open a public issue for a suspected vulnerability.**

Use [GitHub's private vulnerability reporting](https://github.com/itz-shavan07/DUO-Tube/security/advisories/new) for this repository. If private reporting is unavailable, contact the repository maintainer through GitHub and avoid posting exploit details publicly.

Please include, when safe:

- A concise description of the issue.
- The affected version, component, or workflow.
- Reproduction steps and expected versus actual behavior.
- Potential impact.
- Any suggested mitigation.

Do not attach credentials, signing keys, private user data, or private media.

## Scope

In scope:

- DUO Tube Android application code and configuration.
- Repository automation, CI, APK build and release pipeline.
- Project-owned documentation or website assets that may create security risk.

Out of scope for this repository:

- Vulnerabilities in third-party websites or services.
- Upstream yt-dlp, NewPipe, Android, or other dependency vulnerabilities that should be reported to their respective projects (please still notify us if they materially affect DUO Tube).
- Issues requiring an already compromised or rooted device, unless they demonstrate a separate DUO Tube vulnerability.

## Response

The maintainer will review the report, attempt to validate it, and coordinate remediation and disclosure. Please allow time for investigation and avoid public disclosure before a fix or coordinated disclosure plan is agreed upon.
