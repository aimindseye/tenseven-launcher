# Security

Please report a vulnerability, or a request to remove third-party artwork, privately through GitHub:
**Security > Report a vulnerability** on https://github.com/aimindseye/tenseven-launcher (private vulnerability
reporting must be switched on under Settings > Code security). Do not open a public issue for it.

In scope: the launcher's handling of contacts, notifications and installed-app data, anything that could leak
what it reads off the phone, and the build and CI configuration. Out of scope: bugs in Android or in other
apps, and the SableOS operating system (report that to its own repository).

Tenseven has no server, account or network access, so there is no remote attack surface of its own; the
interesting issues are local ones (other apps reading its data, intents it accepts, permissions it holds).

## Events and tasks shared with other TenSeven apps

TenSeven Calendar and TenSeven Tasks serve the owner's events and tasks due to other TenSeven apps, such as Cosgrove,
through read-only providers guarded by `io.github.aimindseye.tenseven.permission.READ_AGENDA`, a `signature`
permission: only apps signed with the same TenSeven key can read them, and nothing can write. With a Work profile,
each app's Personal copy also asks its own Work copy for Work items over Android's connected work and personal apps
(`INTERACT_ACROSS_PROFILES`), only after TenSeven Spaces allows it and the owner approves it in Settings. The Work
copy's service is not exported and answers only its own app. Nothing is stored or sent off the phone. Details:
[docs/2.0/TENSEVEN_AGENDA.md](docs/2.0/TENSEVEN_AGENDA.md).
