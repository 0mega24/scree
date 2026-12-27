# Scree

A home screen for Android that is a list on black. No cards, no colors of its own, no animations.

| Home | A group, open | Drag the edge | Edit |
|---|---|---|---|
| ![Clock with a battery ring over a list of apps](assets/home.png) | ![Four apps listed under the group Tools](assets/group.png) | ![Letters lean away from the finger, the apps under M stay bright](assets/strip.png) | ![Rows with drag handles and remove buttons](assets/edit.png) |

- **One rule for touch.** An app row is as wide as the list, however short its name is. The strip to the right of it is
  always free: double tap it to lock the phone, hold it above the letters for the home menu, drag it to run through them.
- **The letters follow your thumb.** They rest low where it reaches them, come up to it, and lean away from it. A large one
  shows where you are, and the apps of all other letters go dim. It starts on the home screen and goes on in the app list.
- **Groups open in place**, as rows under their name.
- **Edit home is the home screen** with handles. Drag, remove, resize, and add apps, groups and widgets anywhere in the
  list.
- **Search is at the bottom**, by your thumb. Swipe up or tap it, type, press Go. No match goes to the web.
- **Quiet notifications:** a grey number after the name.
- Icon packs, hidden apps, own names, work profile, app shortcuts, any number of widgets, backup to a file.

> [!NOTE]
> Scree is new. It is used on one Pixel 8 with Android 17. It needs Android 12 or later.

## Touch

| Where | Tap | Double tap | Hold | Drag |
|---|---|---|---|---|
| App row | Opens the app | | App menu | Scrolls |
| Right strip | Goes to the letter | Locks the phone | Home menu, above the letters | Runs through the letters |
| Home | | | | Up for all apps, down for notifications |

## Install

There is no signed release yet. Build it with [Nix](https://nixos.org/download/) and a phone with USB debugging:

```sh
git clone https://github.com/0mega24/scree
cd scree
make run
```

Then hold the right strip, open Settings and tap *Default home app*.

## What it asks for

| Access | For | Without it |
|---|---|---|
| Default home app | The Home button, app shortcuts | Scree is an app like any other |
| Notification access | The number after a name. Scree counts and never reads the text | No numbers |
| Accessibility service | Double tap to lock. It cannot read the screen | No lock |

Scree has no internet permission.

## Work on it

`make help` lists the commands. `make check` is what CI runs: format, lint, tests and both builds.
The Nix dev shell brings the Android SDK.

## Credits

Letters that bend around the finger are an idea of [Niagara Launcher](https://niagaralauncher.app). The code here is
written from scratch.

## License

[Apache-2.0](LICENSE), Sean Lidy (0mega24/omega24)
