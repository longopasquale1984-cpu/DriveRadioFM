# Jancar FM startup — verified findings and remaining blocker

Source: user-provided `DriveRadio-Jancar.zip`, exported from the actual head unit. No vendor APK or decompiled source is included in this repository.

- Radio: `com.jancar.radio`, version `1.6.8.70afce0.202509301702.rk3326`, versionCode 168. APK SHA-256 `7739ec856981730be4eb4e7746223700d2babf3b596427d5c9f6cd4c22f1aaad`.
- Services: `com.jancar.services`, version `3.0.0.rk3326.d8225aee.20251018`, versionCode 300. APK SHA-256 `d320e5c5a0897dc7c48202f3dac76313f4652b27cc7824931acc273b5e2a028e`.

## Device-verified baseline

The user verified audible tuning through the exported original FmService intent while the OEM radio was already running. The working flow is OEM radio, Home, DriveRadio. Do not remove or reimplement this baseline.

Direct IRadio setFreq changed the service readback without changing audible RF tuning. Opening IRadio and invoking its unMute did not produce standalone audio. Successful Binder replies and getter values must not be presented as evidence of audible playback.

## APK inspection

1. `com.jancar.services.radio.RadioService` implements both IRadio mute and unMute with empty bodies. Transaction 29 returns without unmuting the original native FM backend. Do not repeat the 0.10 experiment.
2. The actual inner FM implementation is `com.jancar.radio.FmService`. Its Binder is a local ServiceBinder exposing a Java getService method, not a remote AIDL interface for play/resume. Do not invent Binder transaction IDs for it.
3. Original FmService accepts the reviewed frequency intent and next/previous/off actions. Its onStartCommand does not provide an explicit play/resume action. The receiver declared in the manifest handles boot/package replacement, not a general external FM start command. Do not spoof system boot broadcasts.
4. FmService powerUp initially mutes the native backend. Its subsequent setFreq only unmutes in the appropriate playback state. App_Radio initially sets mRadioPlayStatus to -1; resume sets it to 0 and fixes the native FM opening. The application resumes this local backend from its RadioManager callback and activity lifecycle.
5. App_Radio.onServiceConnected only automatically opens the Jancar radio when its own application is top. RadioMainActivity.onStart opens its RadioManager; local FmService connection/resume is also coordinated with foreground application state. Starting the exported service alone is not equivalent to this lifecycle.
6. SDK IVIAudio.Channel.RADIO is 11 and IVIMedia.Type.RADIO is 1. These are different domains. Neither is sufficient to activate the original local FM service. Do not send arbitrary channel/switchAudioTo calls.
7. RadioMainActivity is singleInstance. Android makeTaskLaunchBehind does not support singleInstance or singleTask. Therefore it cannot be used to promise zero visibility of this particular OEM activity. Reference: https://developer.android.com/reference/android/app/ActivityOptions#makeTaskLaunchBehind()
8. The services media layer has clients/callbacks and can request app closure, but this does not create a verified headless resume path into the OEM local FM backend.

## User requirement and status

Only DriveRadio may ever be visible. Opening DriveRadio must start FM without another button; explicit exit must stop FM. Home or opening another application must not count as exit. No CANBus, MCU, firmware, system/boot setting changes. No brief visible OEM activity, and no silently substituting an assisted launch for this requirement.

No verified headless cold-start path meeting these requirements has been identified in the inspected exported interfaces. This is a technical blocker, not solved by another diagnostic APK. Do not publish a claimed fix or ask for another series of screenshots. Do not modify/re-sign the OEM APK or require system privileges without separately explaining the change in scope and obtaining a decision.

An assisted foreground initialization is a different product behavior and has not been accepted as a substitute for the strict visibility requirement. Overlay masking or launching then quickly restoring DriveRadio would likewise require explaining that initialization still involves the OEM activity; they cannot be claimed to be a pure service-only startup.
