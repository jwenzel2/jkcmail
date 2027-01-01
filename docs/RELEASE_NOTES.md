# jmailandroid Release Notes

## Unreleased

### New

- OpenPGP: sign and encrypt messages and their attachments, and read and check those of others. Keys
  are created or imported under Settings > Encryption and shared with the web app. The password of a
  private key never leaves the phone.
- The Encryption settings also find other people's keys on keyservers, publish yours, save backups,
  and choose what happens to new messages by default.
- Hold a day in the calendar to create an event on it. In the Week and Day views, hold an empty spot
  to start at that time, and drag to choose how long it lasts.
- A Day view, and Week and Day by the hour: overlapping events sit side by side and a line marks the
  current time.

### Changed

- The Month view shows event titles, with events of several days as one bar, and the selected day's
  events below. Swipe to change month, week or day; tap the title to go to a date.
- Agenda lists everything coming up instead of only today.
- Tapping an event shows its details first, with Edit, Share and Delete. Deleting a repeating event
  asks whether to delete only that one or all following ones too.
- The calendar starts weeks on the day chosen in the web app and opens in the view used last.

### Deployment Notes

- OpenPGP needs the matching jmail server (commit `70e13be` or later). With an older server the
  encryption settings stay unavailable; everything else works.

## 0.4.0

### New

- Conversations: the message list shows one row per conversation, with who wrote and how many messages
  it has. Opening one stacks its messages, including your own from Sent, with unread ones and the
  newest expanded. Star, move, delete, reply to or forward any of them, or move, delete or report the
  whole conversation.
- A "Group messages into conversations" setting under Settings > Mail, on by default and shared with
  the web app.

### Changed

- Replying to a message you sent addresses the people you sent it to instead of yourself.

### Deployment Notes

- Deploy the matching jmail server (commit `b129a80` or later) first. With an older server the list
  keeps showing one row per message.

## 0.3.0

### New

- Pinch to zoom HTML messages, and drag to move around while zoomed in.
- Search shows the newest 20 matches in each category, with a "Load more" link for the rest.
- A "24-hour time" setting under Settings > Appearance, shared with the web app. Times are 12-hour by
  default.

### Changed

- All images in a message, including ones embedded in it, stay hidden until you tap "Show images".
- Links are turned off in messages in the Junk folder.
- Message contents is now the last search category, below Subject, To, From and Contacts.
- The message list shows the time for today, the weekday for the six days before, then the month and
  day, and adds the year once a message is a year old. An opened message shows its full date and time.

### Fixed

- Search results stay in place when you return to the app.
- If searching message contents fails, the other results stay and you can try again.
- Recipients without a name no longer show as "null".

### Deployment Notes

- Deploy the matching jmail server (commit `0684a3c` or later) first. With an older server, search
  still works but without the 20-match limit or "Load more".

## 0.1.0

Initial Android client preview for compatible jmail servers.

### Included

- Keycloak/OIDC sign-in through the jmail mobile API.
- Persistent mobile session with token expiry tracking and proactive renewal.
- Mail folder drawer, message list, search, pagination, quick filters, message detail, attachments,
  compose, reply, forward, read/unread, star/unstar, spam, delete, move, and bulk actions.
- Mail account add, edit, detail, and remove flows.
- Contacts list, search, detail, create/edit, and multi-select delete.
- Calendar agenda, week, and month views with event create/edit/delete.
- Dark theme setting and blue Material color scheme.
- Firebase Cloud Messaging registration hooks for new-mail notifications.
- Release signing configuration through environment variables or local untracked properties.

### Deployment Notes

- Requires a compatible jmail server exposing the documented `/api/v1` mobile routes.
- The OIDC client must allow the mobile callback redirect URI.
- Push notifications require deployment-specific Firebase configuration.
- Real-device QA against the production server should be completed before public distribution.
