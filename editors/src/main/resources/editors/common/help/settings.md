# How to use this editor

The file holds the project's settings. Each **tab** is a group; each line is one setting: what it is, its value, and
its key in the file.

## Change a value
- **Colours**: click the swatch to pick one, or type the code (`RRGGBB`). A see-through colour has an opacity slider
  too: left is clear, right is solid.
- **Numbers**: type them; a number outside its range is refused.
- **Choices**: pick one in the list. **Ticks**: tick any of them; none ticked means never. While
  **always** is ticked the others are grey: they add nothing.
- A changed setting says **changed (was ...)** in orange; a wrong one says why in red. Nothing is saved while a value
  is wrong.
- **Find** shows the settings whose key or description has that text; the tabs without one turn grey, and the line at the
  bottom names the tabs that have some.

## Save
- **Save** (Ctrl+S) writes the values only: the file's comments, order and blank lines stay as they are. **Revert**
  reads the file again and drops the changes not saved. The title starts with `*` while changes are not saved.
- **Play**, when the project has set it up, saves, then starts the project's program.
