# Patch workflow

Large files can be fixed with a small diff instead of a full rewrite.

1. Make the change in a clone and create a patch with `git diff`.
2. Push a branch named `patch/<name>` that adds the patch under the `patches` folder.
3. The Apply patch workflow dry-runs the patch, applies it, removes the patch file, commits and opens a pull request into `master`.

The workflow refuses any patch that touches the workflow folder. It does not build or test; CI on the pull request does that.
