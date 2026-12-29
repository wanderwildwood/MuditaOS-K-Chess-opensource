# Privacy

Last updated 29 December 2026.

Chess+ collects nothing, sends nothing, and asks for no permissions.

That is the whole policy. The rest of this page is the evidence for it, because a privacy
policy that cannot be checked is only a promise.

## No permissions

The app's manifest asks for no permission a person could be asked to grant: not network, not
storage, not contacts, not identifiers. Android will not give an app anything it has not asked
for, so there is nothing of yours it can reach.

## No network

There is no networking code in the app and no dependency that provides any. Without the
`INTERNET` permission it could not open a connection if there were. The engine runs on the
phone, as a program inside the app.

In About, "feed the llamas" opens a donation page (square.link) and wanderthe.dev opens the
author's website, in your browser and only when you press them. The app does not fetch either
page and learns nothing about whether you went.

## What it can see of other apps

If Home (`com.wanderwildwood.iori`) is installed and signed with Home's own key, Chess+ asks it
whether its dark mode switch is on, a yes or no, and follows it; it sends nothing to Home. The
manifest also lets Chess+ ask Android which installed apps can open a web address, so that the
About links can open in a browser. It sees nothing else of your other apps.

## What it keeps

The game in progress, the options you chose, and the statistics of games against the
computer, in the app's own storage on the phone. Nothing else, and none of it leaves the
phone. Uninstalling the app removes all of it.

It began as Mudita's Chess app, which reported crashes to Sentry; that was taken out when the
interface moved to Mudita's public libraries, and nothing has replaced it.

<!-- shared-about privacy section -->
## Who we are

Chess+ is made by wander wildwood, an independent developer: one person, not a company. wander wildwood is the data controller for anything the app itself handles, and that is very little. Chess+ keeps what you put in it on your phone and sends nothing to the developer, so the developer holds no data about you.

## How to contact us

Write to email@wanderthe.dev about your data, this policy or anything else. The same address is in the app, under About.

## Your rights

If you are in the EU, the EEA or the UK, the GDPR gives you the right to:

- see the personal data held about you (access)
- have it corrected (rectification) or deleted (erasure)
- limit how it is used (restriction)
- object to its use (objection)
- get a copy to take elsewhere (portability)
- withdraw your consent at any time, where something rests on it
- complain to a data protection supervisory authority, for example the one where you live

Similar laws elsewhere, such as the CCPA in California, give you the right to know, delete and correct, and to opt out of the sale or sharing of your data. Nothing from Chess+ is sold or shared.

Since Chess+ keeps what it stores only on your phone, you can exercise most of these rights yourself: clear your statistics in the app, clear the app's data in Android's settings, or uninstall the app, which deletes all of it. For anything you cannot do yourself, write to the address above.
<!-- /shared-about privacy section -->

<!-- shared-about legal section -->
## Legal basis (EU / EEA and UK)

The app gives the developer no personal data, so the developer needs no legal basis for it under the GDPR. What the app does on this phone, it does for you and for your own use.

## How long data is kept

What the app keeps on this phone stays until you delete it, clear the app's data in Android's settings or uninstall the app. Anything saved, shared or synced outside the app stays there until it is removed there.
<!-- /shared-about legal section -->

## Changes

If this changes, this file changes with it, in the same repository as the code.
