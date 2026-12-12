# Transcriber MUC Presence Design

## Intent

Make Jicofo recognize transcription-only Jigasi sessions as transcribers. Jicofo reads the `features` extension from the MUC member presence, while the current Jigasi call to `addSupportedFeature` only registers a service-discovery feature.

## Goals and constraints

- Add `<features xmlns="jabber:client"><feature var="http://jitsi.org/protocol/transcriber"/></features>` to the MUC join presence for transcription sessions only.
- Leave ordinary SIP Jigasi presence unchanged.
- Keep Jigasi's pinned 2019 XMPP-extension dependency and Smack/Jitsi protocol versions unchanged; use its existing `AbstractPacketExtension` API to represent nested XML.
- Add regression tests that assert both the emitted XML shape and the session-specific behavior.
- Local source and tests only. No release, production deployment, container rebuild, or meeting-data cleanup.

## Approaches

1. **Generic extension using existing packet-extension base (selected):** Build the exact nested presence XML with small `AbstractPacketExtension` subclasses and attach it before MUC join. This avoids changing old protocol dependencies and keeps the patch narrow.
2. **Upgrade typed XMPP extension dependency:** Adopt `FeaturesExtension`/`FeatureExtension` from a newer library. Rejected for this fix because it expands compatibility risk across the older Jigasi/Smack stack.

## Design

Construct the outer `features` extension in the `jabber:client` namespace and a nested `feature` extension in the same namespace, setting its `var` attribute to the transcriber feature URI. Use the dependency's `AbstractPacketExtension.addChildExtension` and `setAttribute` APIs, not Smack's flat `DefaultExtensionElement`. Attach the outer extension to the transcription session's `ChatRoomJabberImpl` before `joinAs`, alongside the existing Nick and Region extensions. Keep the existing service-discovery registration unless verification proves it is redundant; this change addresses MUC presence specifically.

Tests should exercise the extension's serialized XML and ensure the transcription-session predicate includes the presence extension only for `TranscriptionGatewaySession`, not `SipGatewaySession`. Run focused and full Jigasi tests, then inspect the diff. If the pinned `AbstractPacketExtension` API cannot represent the required nested XML, stop and report the incompatibility rather than silently changing dependencies or protocol versions.

## Out of scope

Jicofo changes, production changes, publishing/deploying Jigasi, credential rotation, and unrelated transcription failures.
