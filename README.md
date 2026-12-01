# DriveRadio FM

## Current release: 0.5 — diagnostic only

Radio controls are suspended following a report of audio loss with 0.4. This release is **not a verified audio fix**. Use the original radio for listening.

The diagnostic screen reads the installed Jancar APKs and shared Java archives as ZIP/DEX bytes. It does not start or bind vendor services, send broadcasts or Binder transactions, dynamically load vendor code, run shell commands, or modify hardware configuration. It does not automatically check for updates or transmit diagnostic results. The update menu remains available on request.

Tap **Leggi interfaccia audio**, then photograph page 1. The report shows package versions, discovered AIDL method declarations, descriptors, and transaction constants when readable. Missing results and conflicting definitions are explicitly reported. Knowing the metadata alone does not establish hardware compatibility.

Existing preferences are retained when upgrading in place. The 0.4 favorites screen is temporarily unavailable; no saved favorite data is deleted by 0.5. If the application was uninstalled, Android may already have removed its data.

CI checks the absence of vendor-control calls, exercises DEX metadata parsing against a compiled synthetic fixture, builds the APK, verifies the permanent signing certificate, and publishes versioned assets with SHA-256 checksums. No hardware behavior has been validated by these checks.
