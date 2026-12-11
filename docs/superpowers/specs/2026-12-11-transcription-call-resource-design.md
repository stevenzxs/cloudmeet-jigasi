# Transcription Call Resource Design

## Intent

Fix transcription call setup when the Jigasi XMPP account is used to handle an incoming Rayo dial request. `CallContext` must receive the base XMPP domain so that it generates the call resource required by `TranscriptionGatewaySession`.

## Goals and non-goals

- Goal: configure `DOMAIN_BASE` on the Jigasi XMPP account using the existing `JIGASI_DOMAIN_BASE` value with `XMPP_DOMAIN` fallback.
- Non-goals: add Java-side fallback behavior, change the SIP account, or change runtime secrets.
- No production configuration changes or deployment are included.

## Approaches

- **XMPP account template (selected):** add the same `DOMAIN_BASE` template expression used by the SIP account to the XMPP account. Smallest change and aligns with `RayoIqHandler`, which reads the receiving XMPP account.
- **Java fallback:** derive a domain when the account property is missing. Not selected because it broadens runtime behavior and is unnecessary when the deployment template can provide the expected account property.

## Constraints and implementation

Modify only `docker/rootfs/defaults/sip-communicator.properties`. Add `org.jitsi.jigasi.xmpp.acc.DOMAIN_BASE={{ .Env.JIGASI_DOMAIN_BASE | default .Env.XMPP_DOMAIN }}` to the XMPP account block. Preserve the existing SIP account property. Validate rendered/template content and run the repository's appropriate test/build check. No credential values may be printed or changed.
