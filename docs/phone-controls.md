# Phone controls on gestures

Any gesture (and a widget tap) can work the phone itself. The actions live in
`launcher/phone/PhoneControls.kt`; the gesture that carries sliders is recognised in
`ui/home/HomeGestures.kt`.

## Actions

| Action | How | Needs |
|---|---|---|
| Turn the torch on or off | `CameraManager.setTorchMode` on the first camera with a flash | nothing |
| Torch brightness | `turnOnTorchWithStrengthLevel` (Android 13+); off and on where the flash has one level | nothing |
| Volume | music stream, `FLAG_SHOW_UI`, so the system's own volume panel shows the level | nothing |
| Switch between ring and vibrate | `AudioManager.ringerMode`, normal and vibrate only | nothing; refused while Do Not Disturb holds the ringer |
| Play or pause, next, previous track | media key events through `AudioManager`, to whichever player last held the session | nothing |
| Open alarms, open timers | `AlarmClock.ACTION_SHOW_ALARMS` / `ACTION_SHOW_TIMERS` | a clock app |
| Start a timer | `AlarmClock.ACTION_SET_TIMER` with the length picked after the action (1 to 180 min, the timer widget's steps) and `EXTRA_SKIP_UI`: it runs in the clock app, which stays closed | a clock app; `SET_ALARM` (normal permission) |
| Lock the screen | `GLOBAL_ACTION_LOCK_SCREEN` from the island's accessibility service (Android 9+) | Palvera switched on under Accessibility |

Silent mode, brightness, rotation and the radios (Wi-Fi, Bluetooth, mobile data) are left out: the
first three need extra system rights, the radios cannot be switched by an ordinary app.

Picking "Lock the screen" while the service is off stores the binding and opens Android's
accessibility list; the gesture works once the service is on. When an action cannot run, the
home screen shows a one-line message.

## Double tap and drag

A double tap whose second tap stays down and moves past the touch slop becomes one of four
gestures, by the direction it mostly went first: up, down, left, right. Only directions with a
binding are taken over; any other drag after a tap stays the swipe it was before.

While one of the four is bound, the second press waits for its drag however long the finger rests
first: it never turns into the long press that opens editing. Held and let go without moving, it
does nothing.

Feedback (user, 2026-12-18): the first tap clicks and shows its ring once it lifts as a tap; the
second press clicks and shows its ring, in the accent, the moment it comes down (not when an app
icon took the press). A second press still down after 180 ms (`GestureMetrics.HOLD_ARM_MS`) is a
hold: the firm pick-up pulse, the small tap rings fade as a large accent ring grows round the
finger, and it stays alone until the finger lifts. A hold let go without moving does nothing,
also before the long-press time; only a second press shorter than 180 ms is a double tap. The drag snaps into its direction with a click (the
pick-up pulse instead when the finger moved before the hold was reached). A counted press that
turns into a swipe or a long press drops its rings at once.

- A plain action fires when the finger lifts, however far it went.
- A slider (volume, torch brightness) can only be bound here. It takes both ends of its axis:
  binding it to "up" also binds "down", and replacing it on one end frees the other. Up and right
  raise the level. The finger runs the whole range over 240 dp, relative to the level at the
  start of the drag, with a detent buzz per step.

Widgets and the other gestures do not offer sliders; there, volume shows the volume panel and
torch brightness toggles the torch.

## Corner swipes

A swipe that starts in one of the four corners and heads diagonally into the screen. Each corner
is bound on its own. The corner is an 80 dp square measured inside the system gesture insets, so
the notification shade at the top and the assistant's corner swipe at the bottom keep theirs. The
stroke is judged once it has travelled 24 dp: away from the corner on both axes, and neither axis
more than twice the other. A straight stroke from a corner stays the edge swipe or the swipe up or
down it was, and an unbound corner is not looked at at all. The corner button keeps its own
gestures where it sits in a bottom corner.

Feedback (user, 2026-12-18): a quarter disc opens out of the screen's corner with the action's
glyph, like the edge bulge does from a side, and turns the glyph to the accent past the commit
threshold (`drawCornerBubble` in `ui/home/SwipeBulge.kt`).

## Calling a swipe off

Edge and corner swipes are called off by pushing the finger back the way it came: under the commit
threshold the bulge or bubble shrinks into the edge and nothing fires on lift. A swipe that was past
the threshold and came back under it stays cancelled even if the lift ends in a flick
(`DragEnd.retreated`); before, such a flick still fired.
For a double edge swipe, a second stroke pushed back calls off the whole gesture: neither the
double nor the first stroke's single fires. The drawer drag up is not affected; it settles by
distance and fling as before.

## Settings

Settings, Gestures lists them in four sections: Home screen, Corners, Double tap and drag, and Special
(double tap the camera, the menu button's gestures). A bound gesture carries a check; a free one shows
nothing. The action popout groups its actions under Palvera, Phone, Music, Clock and Apps, with
Nothing on top.
