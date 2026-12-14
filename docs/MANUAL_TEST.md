# Manual test checklist

Everything here is written for a real device. Items marked **verified**
were checked on the Pixel 10 Pro emulator (API 37) on 14 Dec 2026 with
generated 30 s tones under `/sdcard/Music`; they still deserve one pass on
hardware. Never test Delete/Share with the owner's real files.

## Player morph (mini card ↔ Now Playing)

- [x] **Tap the mini card** expands the player; the artwork grows from the
      card into the full-size slot without reloading or flickering.
- [x] **Drag the mini card up**: the card, artwork and page follow the finger
      with no jump; releasing past ~35 % (or an upward fling) settles
      expanded, otherwise it springs back.
- [x] **Drag the expanded player down**: it collapses with the release
      velocity; a fast downward fling collapses even from the top.
- [x] **Tab bar**: while expanded, the bottom navigation is covered and the
      tab content is visually dismissed; collapsing restores it without the
      list content being permanently offset.
- [x] **Current position**: expanding/collapsing never restarts the track or
      rebuilds the queue; the progress bar keeps moving.
- [x] **Mini transport taps** (play/pause, next) act on playback and do *not*
      expand the player.
- [x] **Swipe on the mini title** left/right changes track without expanding.
- [x] **Swipe on the expanded artwork** left/right changes track; a vertical
      drag on the artwork collapses the player instead (dominant axis wins).
- [x] **Rotation while expanded**: the player stays expanded, the artwork
      moves to the landscape slot beside the controls, insets are respected.
- [ ] Collapse via the back gesture and via the chevron button.
- [ ] Very large font scale (1.5) and a small/short screen: controls stay
      reachable, artwork shrinks before the controls do.
- [ ] Drag mid-way, pause with the finger, and resume: no jitter, no alpha
      popping, no clipping artefacts at the card corners.

## Playback and queue (P0/P1)

- [ ] Seek in the expanded player while paused and while playing.
- [ ] Shuffle All from the library; shuffle off restores the original order.
- [ ] Repeat Off → All → One cycles and survives an app restart.
- [ ] Up Next: jump to a track, remove one, reorder when shuffle is off.
- [ ] Sleep timer: presets, custom minutes, End of track, cancel; the last
      ~12 s fade out.
- [ ] Favourite from the player and from a row; Favourites tab updates live;
      undo snackbar restores.
- [ ] Equalizer indicator animates only for the current track while playing.

## Library / search / playlists (M1–M4)

- [ ] Permission prompt (allow, deny, open settings, grant from settings).
- [ ] New file appears without restarting (ContentObserver).
- [ ] Search results navigate to album/artist/genre.
- [ ] Playlist create/rename/delete/undo, add, reorder, remove duplicates,
      set artwork, list/grid toggle, sort.
- [ ] Delete and Share with **generated** files under `/sdcard/Music` only;
      deleting removes the song from the queue, favourites and playlists.

## Background and system

- [ ] Notification and lock-screen controls; media button/BT headset.
- [ ] Audio focus loss/regain; unplugging headphones pauses.
- [ ] Swipe the app away while playing (service keeps running).
- [ ] Process death: reopen and confirm the app is usable (queue restore is a
      known limitation).
