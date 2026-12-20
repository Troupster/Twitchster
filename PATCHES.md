# Patches

> Generated from `patches-list.json` — **v1.8.0** (`main`) · **12 patches** across **1 app** · back to [README](README.md)

---

## Twitch (tv.twitch.android.app)

**Supported versions:** `32.5.0` `32.4.0` `32.0.0` `31.9.0` `30.7.2`

| Patch | Details |
|---|---|
| **Black fullscreen side bars** | Paints the strip beside the landscape player (next to the camera cutout) black instead of gray. |
| **Classic home screen** | Uses Twitch's older home, browse and player screens (the ones tablets get) instead of the newer ones phones get. Needed by the Twitchster patches that change the Following tab and the Live tab. |
| **Hide chat mode popup** | Hides the "Changed to ... / Next Mode" popup shown when the landscape chat mode changes. |
| **Hide content warnings** | Hides the "intended for certain audiences" label over the player and passes the warning screen shown before such a stream. Twitch's age verification is not affected. |
| **Hide following sidebar** | Removes the permanent "Live Following Channels" panel beside the home screen on wide screens and in landscape. Twitch then uses its narrow-screen layout: the navigation moves from the left edge to the bottom. |
| **Home screen in landscape** | Lets the home screen (browsing, following, mini player) turn to landscape with the system's auto-rotate instead of being locked to portrait. |
| **Keep top edge swipes for the system** | In landscape, swiping down from the top edge to open the notifications no longer also changes the volume or brightness when a swipe gesture patch is in use. |
| **Large live channel cards** | On the Following tab, shows each live channel as a large card with the picture on top instead of a compact row. With "Live channels in columns" this gives a grid of cards in landscape. |
| **Live channels in columns** | On the Following tab, shows live channels three to a row in landscape and on wide screens (two on medium widths) instead of one per row. |
| **Remove Live tab** | Removes the Live tab from the top of Home and opens Home on Following instead. If another patch bundle has its own Live tab option, use only one of the two. |
| **Twitchster diagnostics** | For troubleshooting: tapping the screen with three fingers copies a report of what the Twitchster patches did and what is on screen to the clipboard. |
| **Use full width in landscape** | Lets the landscape player and chat use the empty strip beside the camera cutout, so no space is wasted. The camera then sits over the edge of the picture. Android 11 and newer. |

---
