# NENOWA (Android)

Native Android rewrite of the **NENOWA — More Than Social** creator platform using **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase Authentication (Google Sign-In via Credential Manager)**, and **Cloud Firestore**.

## Features Ported
- **Onboarding & Auth**: Hero onboarding screen with Google Sign-In (`CredentialManager` + `GetSignInWithGoogleOption`) and silent auto sign-in.
- **Social Feed & Stories**: Admin-controlled dynamic hero banner, announcement banner, 24h stories creator & viewer, quick composer, filter tabs (`For You`, `Following`, `Videos`, `Music`), reactions picker, live comments sheet, bookmarks/saved, share-to-chat, and starter catalog seeder.
- **Explore & Discovery**: Global search across creators, posts, and trending hashtags; follow/unfollow and direct messaging.
- **Create Post**: Composer for `text`, `photo`, `video`, `music`, and `link` posts with visibility controls, hashtag extraction, and Android Photo Picker preview.
- **Messaging**: Real-time direct and group chats, public group discovery/join, emoji & sticker packs, replies, reactions, pin/star/edit/delete, archive/mute, abuse reports, and atomic view-once text messages.
- **Ecosystem**: Communities, Opportunities, Learning, Events, and Marketplace listings with join/shortlist/enroll/RSVP and pending-provider order creation.
- **Profile, Settings & Creator Studio**: Profile stats, edit profile & privacy toggles, sign out, and Creator Studio content manager/KPIs.
- **Admin Control Center**: Blue-accented admin dashboard with Pages Visibility toggles, Hero Banner editor, user verification/suspension, content moderation, sticker pack publisher, reports queue, orders management, broadcast notifications, platform settings, and immutable audit logs.

## External Server Requirements (Not Bundled)
- **Live Streaming / Calls**: LiveKit server credentials (`LIVEKIT_URL`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`) are required for live video/audio streaming and calls.
- **Cloud Media Uploads**: Cloudinary, Backblaze B2, Cloudflare R2/Stream, or Mux backend upload endpoints are required for uploading binary media files directly from the app. Local photos picked from the device are previewed locally.
- **Payments & Withdrawals**: Stripe / Mobile Money backend webhooks are required to process orders and modify read-only wallet balances.

## Building
1. Open in Android Studio or build with `./gradlew assembleDebug`.
2. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` remain present.
