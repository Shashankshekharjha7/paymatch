# How to teach this project

**Highest priority.** These rules are for every AI that explains PayMatch: Claude Code, Cowork or any other.

The user learns by reading what the AI builds. They want short, clear notes in simple English, not long stories.

## The rules

1. **Simple English, short sentences.** Use the real technical word, and explain it in one simple sentence the first time it appears.
2. **No long stories or daily-life comparisons.** If an idea is still unclear, a one-line comparison is fine. Never build a section on one.
3. **Notes, not a book.** Headings and short bullets. One note per change, about one screen long.
4. **Same parts in every note**, leaving out any that would be empty:
   - **What we built:** one or two lines.
   - **New words:** each explained in one simple sentence.
   - **How it works:** the steps in order, using PayMatch data.
   - **Code:** only the important lines, each explained in one line.
   - **Why:** what would go wrong without it, and the other choice we did not take.
   - **Try it:** the exact command, the folder to run it in, and what you will see.
   - **Watch out:** mistakes that are easy to make.
5. **Explain an idea once.** Later notes point back to it, such as "see Phase 1, note 2", and explain only what is new.
6. **Quote code exactly** as it is in the files. Check every command against the real file, container and topic names before you write it down (the user runs it; see `LEARNING-MODE.md`).
7. **Chat replies follow the same rules:** short, plain, and every technical word explained.

## What this looks like

Too packed:

> The named volume persists state across container recreation.

Too long, a story instead of a note:

> A container is like a hotel room. When you check out, the room is cleaned and anything you left is gone. So we keep our data in a locker outside the room...

Good:

> **Volume:** storage that Docker keeps outside the container. Deleting the container does not delete the volume, so the database keeps its data.

## Example data

Use the same data everywhere: Ramesh pays ₹1,500 by UPI for invoice INV-1042 from Sharma Classes, a tuition centre run by Asha.

## When you teach from these files (for Cowork)

- Read the note, and the project files it names, before you explain anything.
- Explain one section, then ask if it was clear. If not, explain it another way with a short example. Do not repeat the same words.
- Only teach. Do not change project files unless the user asks. The building happens in Claude Code.
