# Kite privacy policy

Last updated: 26 December 2026

This policy covers the Kite Matrix messenger for Android and desktop, developed by Brandon Dick.

## What the developer collects

Nothing. Kite has no ads, analytics or crash reporting, and I don't run a server that receives your messages, contacts or account details.

## Your Matrix homeserver

Kite is a client for Matrix, so it connects directly to the homeserver you choose when you sign in. To work as a messenger it sends that server:

- your username, and your password if you sign in with one
- the messages, reactions, photos, files and voice messages you send
- your display name, profile picture and room memberships
- read receipts and typing notices, which you can turn off in settings
- a name for your device, and the IP address any internet connection reveals

Your homeserver passes messages to the servers of the other people in a room. Those servers are run by other people under their own privacy policies.

In encrypted rooms, messages and files are end-to-end encrypted. Servers can still see who is in a room and when messages are sent. Rooms without encryption can be read by the servers involved.

## Notifications

If you turn notifications on, your device is registered with a push service. This can be a UnifiedPush app you have installed, or Google's Firebase Cloud Messaging. Firebase notifications go through a gateway run by the SchildiChat project (`up.spiritcroc.de` and `up.schildi.chat`). The gateway receives a push token and notification requests from your homeserver, which can include room and event identifiers.

## Permissions

- Microphone: only used while you record a voice message.
- Notifications: to tell you about new messages.
- Internet: to reach your homeserver and push service.

Photos and files are only read when you pick them.

## Storage and security

Your session, encryption keys and cached messages are kept in the app's private storage on your device. Connections to homeservers and push services use HTTPS. The Google Play version refuses homeservers without HTTPS. Other versions let you enter an `http://` address, which isn't encrypted.

## Deleting your data

Logging out of an account removes its session from the device, and uninstalling Kite removes everything it stored there. You can delete messages you sent from inside Kite.

Kite doesn't create Matrix accounts. To delete your account and the data on your homeserver, use your homeserver's account page or contact whoever runs it.

## Reporting and blocking

When you report a message, the report and your reason go to your homeserver's administrators. The list of people you block is saved to your Matrix account on your homeserver.

## Bug reports

Kite never uploads logs by itself. Bug reports are made on GitHub, and anything you post there is public.

## Children

Kite isn't aimed at children under 13.

## Changes and contact

Changes to this policy are published on this page. For questions, open an issue at https://github.com/brandonp2412/Kite/issues.
