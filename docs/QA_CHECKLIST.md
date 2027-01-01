# jmailandroid Real-Device QA Checklist

Use this checklist for a release candidate against `https://mail.jwenzel.net` or another compatible
jmail deployment.

## Test Device

- Device model:
- Android version:
- App version:
- Build type: debug / release
- Server URL:
- Tester:
- Date:

## Install And Login

- Install the APK cleanly.
- Launch the app and confirm the default server is `https://mail.jwenzel.net`.
- Complete Keycloak login.
- Confirm the app returns from browser login to the native app.
- Close and reopen the app; confirm the session remains signed in.
- Sign out from Settings; confirm the app returns to onboarding.
- Sign in again after sign out.

## Mail

- Open the mail drawer with the hamburger button.
- Select a folder and confirm the drawer closes.
- Switch between available accounts if more than one account exists.
- Open a message from the message list.
- Confirm unread/read visual state updates.
- Mark a message read and unread.
- Star and unstar a message.
- Use All, Unread, and Starred filters.
- Search within the current folder.
- Load the next page of messages when available.
- Open a conversation; confirm unread messages and the newest are expanded and your Sent replies show.
- Delete one message of a conversation, then a whole conversation; confirm messages in Sent stay.
- Turn conversation grouping off and on in Settings; confirm the list and the web app follow.
- Reply to a message.
- Forward a message.
- Compose and send a new message.
- Confirm compose validation catches missing recipients.
- Confirm attachment indicator appears for a message with attachments.
- Download/share an attachment.
- Move a message to another folder.
- Mark a message as spam.
- Select multiple messages and run bulk read/unread/star/unstar/delete/move actions.

## Mail Accounts

- Add a Keycloak-backed IMAP account.
- Add or validate a password/app-password account if the deployment supports it.
- Open account details from the drawer.
- Edit account settings and confirm the updated values persist after refresh.
- Remove a test account and confirm it disappears from the account list.

## Contacts

- Open Contacts.
- Search contacts.
- Open a contact detail card.
- Confirm empty contact fields are hidden rather than shown as `null`.
- Create a contact.
- Edit the contact.
- Select one or more contacts.
- Delete selected test contacts.

## Calendar

- Open Calendar.
- Switch between Month, Week, Day, and Agenda; reopen the app and confirm the last view returns.
- Swipe between months, weeks and days, and use the previous/next/today controls and the title.
- Hold a day in Month; confirm the new event is on that day.
- Hold an empty spot in Week and Day, and hold and drag; confirm the start and end times.
- Create an all-day event of several days; confirm it is one bar in Month and Week.
- Confirm Agenda lists upcoming events by day.
- Tap an event, then edit it, share it, and delete it.
- Delete one event of a repeating series, then one with all following.
- Import and export an .ics file from the calendar menu.
- Confirm server-side changes appear after refresh/reopen.

## OpenPGP

- Create a key under Settings > Encryption and save its backup; confirm the web app shows the key.
- Import someone's public key from a file, and find one on a keyserver.
- Send a signed, an encrypted, and a signed and encrypted message with an attachment; open each in the
  web app and in another mail program.
- Open an encrypted message; confirm a wrong password is rejected and the right one shows the message.
- Reply to an encrypted message; confirm the reply is encrypted too.
- Confirm an encrypted message can't be sent to someone without a key.
- Sign out and in again; confirm the key's password is asked again.

## Settings And Theme

- Toggle dark theme.
- Close and reopen the app; confirm theme preference persists.
- Toggle push notifications off and on.
- Use re-register notifications.
- Confirm server/profile information displays without errors.

## Push Notifications

- Grant notification permission on Android 13+.
- Trigger a new-mail push from the server.
- Confirm notification title/body are sensible.
- Tap behavior, if configured, should not crash the app.
- Disable push notifications and confirm no further notifications are shown.

## Session Renewal

- Confirm the server exposes `POST /api/v1/mobile/token`.
- Confirm app remains signed in after restart.
- If possible, test with a shortened mobile token TTL in a staging deployment.
- Confirm proactive renewal replaces the stored mobile token before expiry.
- Confirm expired tokens return the app to sign-in with a clear message.

## Release Build

- Build release APK/AAB with signing values configured.
- Install the release build on a real device.
- Repeat the critical login, mail open, send, contacts, calendar, settings, and notification tests.

## Results

- Pass / Fail:
- Blocking issues:
- Non-blocking issues:
- Notes:
