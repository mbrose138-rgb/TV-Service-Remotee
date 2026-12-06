# TV Service Remote (RoseStudios)

Small Android app that turns a phone with an IR blaster into a Samsung TV remote, with one-tap key sequences:

- **Open service menu (UK/EU):** INFO → MENU → MUTE → POWER
- **Open service menu (US models):** MUTE → 1 → 8 → 2 → POWER
- **Reset PIN to 0000:** MUTE → 8 → 2 → 4 → POWER

Every key is sent like a real Samsung remote: the full frame twice per tap (adjustable 1–4), one frame every 108 ms, and the arrows, volume and channel keys repeat while held.

It also has a full remote (power, source, menu, info, arrows, OK, return, exit, volume, channels and 0–9) and an adjustable gap between key presses (150–1500 ms, 400 ms default).

Put the TV in standby (red light on) before running a sequence.

Requires a phone with an IR transmitter (`ConsumerIrManager`). Uses the Samsung32 protocol, address 0x07, 38 kHz.

Every push to `main` builds the APK with GitHub Actions and publishes it under **Releases**.
