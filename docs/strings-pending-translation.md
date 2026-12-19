# Strings waiting for translation

None right now. The 56 strings and 1 plural the screens needed were translated into all 35 languages on
2026-12-19 (18:15 UTC) and now live in `values*/strings.xml` with the same keys.

When a screen needs a new string: add it to `tools/strings/pending.py` (English only), run
`python3 -I tools/strings/generate.py .`, and send the list to the translator. Nobody machine-translates them.
The generator refuses a key that already exists in the translated files.
