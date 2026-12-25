# Wall Screen

Type `void_reclaimer:wall_screen`. A Video Screen as a thin panel: it has `getFeed`, `setFeed` and `getCameras` as above and is a display in the same way (its `getType()` there is `"void_reclaimer:video_screen"`), and it joins other Wall Screens, not Video Screens. With no camera on, it shows one of a few built-in pictures, the same across the joined screen; what a program draws lies over it. For a dark ground to draw on, `setPicture("off")`.

- `getPicture()`: the name of the picture the joined screen shows while no camera is on: `"orbits"`, `"waves"`, `"stars"`, `"dawn"`, `"chart"` or `"off"`
- `setPicture(name)`: shows that picture on the joined screen; an unknown name is an error
- `getPictures()`: every name `setPicture` takes, as a list
