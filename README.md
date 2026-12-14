# টুনি (Tuni) — Native Android Bengali Voice Companion

**Tuni (টুনি)** is a native Kotlin & Jetpack Compose (Material 3) Android companion app designed for Tanvir, rebuilt from the original web/Capacitor repository while preserving its core features, Bengali NLP rules, and personal workflows.

## Key Features
- **Bengali Voice Recognition & Speech (`SpeechRecognizer` + `TextToSpeech`)**: Wake word detection (`"টুনি"`), always-listening toggle, female-preferred Bengali voice synthesis with pitch and speed controls, plus synthesized `AudioTrack` wake/success/sleep chimes.
- **26+ Offline Bengali NLP Rules**: Phonebook dialer (`ACTION_DIAL`), WhatsApp & SMS (`ACTION_SENDTO`), Google Play Store app lookup, Facebook/YouTube/Telegram/Imo/Instagram/Messenger/TikTok/Maps/Search/ChatGPT/Gemini intents, Bengali calculator, live battery level, real camera flashlight toggle (`CameraManager`), Bengali date & time, countdown reminders, and strict privacy & password secrecy rules.
- **Multimodal Tools**:
  - **টুনির চোখ (Camera Vision)**: Live CameraX preview with front/back camera switching and prompt presets.
  - **বার্তা, স্ক্রিনশট ও ভয়েস পড়া (Message Reader)**: Paste text, pick screenshots via zero-permission Android Photo Picker, pick audio files, or receive shared text/images/audio via Android `ACTION_SEND`.
  - **Direct Voice Recording**: `MediaRecorder` audio note capture.
- **Smart Call Receiver Preview**: Interactive call-answering preview with spoken responses and Lalpur address guidance.
- **Phonebook, Chat History, Notes & Password Vault**: Persisted locally via Room Database and DataStore Preferences, protected by an optional password lock gate.

## AI Features Notice
Generative AI capabilities (open-ended chat, songwriting, poetry, live vision analysis, audio transcription, incoming message summarization, and caller Q&A) are routed through `AiRepository` (`PlaceholderAiRepository`) and currently return clearly labeled sample responses because Firebase setup was declined. Enabling Firebase AI Logic allows connecting those endpoints to live Gemini models.
