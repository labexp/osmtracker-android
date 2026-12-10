# media/


Source files for graphics used in the app. Nothing in this folder is packaged into the APK. It is kept in the repository so the compiled resources under `app/src/main/res/` can be edited and regenerated.


## Contents

| Source file   | Generated resource                      |
|---------------|-----------------------------------------|
| `map_pin.svg` | `app/src/main/res/drawable/map_pin.xml` |


## Editing

1. Open the `.svg` in any SVG editor.
2. Convert it to Android VectorDrawable format (Android Studio:
   *File → New → Vector Asset → Local file*).
3. Replace the corresponding `.xml` under `app/src/main/res/drawable/`.
4. Rebuild and verify the icon looks correct on a device.


## Adding a new source file

1. Place the editable source in this folder.
2. Add a row to the table above.
3. Add a `==== File media/<name> ====` entry to `LICENSES`, stating
   author and license.


## Licensing

See `LICENSES` at the repo root for authorship and licensing of each source file.
