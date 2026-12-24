# The Floating Ball

A round button above SymEmu's screens. Touch it for a small menu; drag it to move it.

| Entry | What it does |
|---|---|
| Home | the start page. A running phone stays on behind it |
| Start Emulator | starts the phone you used last, or lets you choose one. When a phone is running, brings it back to the front |
| Firmware Builder | your firmware projects |
| My Devices | the phones on this device, and those you can add |
| Settings | SymEmu's settings |
| Close Menu | closes the menu. Back and a touch beside the menu do the same |

## Settings

**Settings → Floating Ball**

| Setting | Choices | At first |
|---|---|---|
| Floating Ball | on, off | on |
| Icon | phone, ring, home | phone |
| Size | small, medium, large | medium |
| Opacity | 100%, 80%, 60%, 40% | 80% |
| Position | left edge, right edge, or where you drop it | right edge; left edge in Arabic and Persian, and when the screen lies |
| Vibration | on, off | on |
| Show over a running phone | on, off | on |
| Show outside SymEmu | on, off | off |
| Reset position | | |

The ball remembers one place for the upright screen and one for the lying screen, also after a restart. It stays between Android's
status bar and navigation bar and beside a camera cutout.

## Touch inside the emulator

Only the ball itself takes a touch. Everything beside it reaches the phone below as before, also with several fingers. If the ball
covers something you need, drag it away, or turn off **Show over a running phone**. While the menu is open, a touch beside it only
closes the menu.

The emulator session does not also show its old hamburger menu button. Back closes the Floating Ball's menu first; otherwise it
opens the phone's own menu, where save states, extra keys and the other phone actions remain available.

## Outside SymEmu

The ball can also stay over other apps. This is off, and needs Android's permission "Display over other apps". When you
turn it on, SymEmu first says what the permission is for, and then opens Android's page for it.

- If you do not allow it, the ball stays inside SymEmu, and everything else works as before.
- SymEmu uses the permission for the ball and its menu only. The ball does not see what other apps show.
- The ball over other apps is there after you leave SymEmu, until Android ends SymEmu's process. SymEmu does not keep itself
  awake for it: open SymEmu again to bring it back.
- Android hides such windows over some of its own pages, for example where permissions are given.

You can take the permission back at any time in Android's settings, under SymEmu.

## Inside

`Ball.kt` holds the choices and the places (tested by `BallTest.kt`), `BallView.kt` draws the ball and its menu, inside the app and
as a window over others. The choices are in the file `ball.json` in the app's own storage, because the app and the running phone
are two processes that both show the ball.
