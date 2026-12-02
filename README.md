# DriveRadio FM 0.10 — experimental independent audio activation

User-verified baseline: OEM FmService tuning works and audio persists after switching from the original radio via Home. Starting DriveRadio alone does not produce audio.

0.10 adds a separate user-triggered startup test: bind only the Jancar RadioService with BIND_AUTO_CREATE, verify its IRadio descriptor, send open(callback, actual app package) then unMute. Stop is an explicit close request, never sent on Activity stop/destroy. No automatic startup, reconnect or retry. Application-context session keeps no Activity reference. The original assisted path remains available after releasing the test session; return from the original app using HOME, not Back.

Installed file metadata must exactly match getFreq 4, getBand 6, open 1, close 2, unMute 29 and the 30 void callback transactions observed on the user's unit. Callback notifications are acknowledged but never translated into outgoing commands. No volume/source/band/zone/MCU/CANBus or firmware commands, dynamic vendor code loading or system-setting changes.

The startup sequence is based on the primary open-source implementation at https://github.com/kapi21/OpenRadioFM/blob/main/app/src/main/java/com/example/openradiofm/data/source/JancarIviEngine.java (init/tryOpenRadio) and its IRadio/IRadioCallback declarations. No MainService startup is added: the experiment targets only RadioService. Its effectiveness on this RK3326 firmware is unverified. A completed Binder call or callback does not prove audible audio.

Use Avvio autonomo (prova) with the original radio closed, then report whether audio starts. Ferma prova FM may stop FM audio; it releases this test before using Apri radio originale. Activity navigation does not close the session. A blocked synchronous vendor call cannot be cancelled; UI remains responsive but serializes further session calls. There is no foreground service, so background/process-death behavior is not yet validated. Existing favorite data is retained. The successful 0.8 tuning and 0.6 getter paths are maintained.

Build: tools/build_apk.py compiles this framework-only app with the preinstalled SDK (aapt2, javac, d8, zipalign, apksigner) without resolving Maven dependencies. It reads package/version/SDK settings from app/build.gradle and uses the existing persistent keystore. Test fixtures are excluded from app sources.
