# Translations

SymEmu speaks 20 languages. The texts are ordinary Android resources in `android-hosted/app/src/main/res/`:

| Language | Folder | Language | Folder |
|---|---|---|---|
| English (used where another text is missing) | `values` | Persian | `values-fa` |
| Arabic | `values-ar` | Hindi | `values-hi` |
| Spanish | `values-es` | Chinese, simplified | `values-b+zh+Hans` |
| French | `values-fr` | Chinese, traditional | `values-b+zh+Hant` |
| German | `values-de` | Japanese | `values-ja` |
| Italian | `values-it` | Korean | `values-ko` |
| Portuguese | `values-pt` | Indonesian | `values-in` |
| Portuguese (Brazil) | `values-pt-rBR` | Vietnamese | `values-vi` |
| Russian | `values-ru` | Polish | `values-pl` |
| Turkish | `values-tr` | Ukrainian | `values-uk` |

The translations were not made by native speakers. Corrections are welcome: change the text in the language's `strings.xml` and open
a pull request.

- Keep `%1$s` and `%2$s`; their order may change. Keep `\n`, `.symphone`, and names such as QEMU and SymEmu.
- In Arabic and Persian, a Latin name that starts with a number or a dot (`808 PureView`, `.symphone`) has an invisible left-to-right mark
  (U+200E) before it: keep it, or the name is shown in the wrong order.
- Write a real apostrophe (’), not `'`.
- Logs, `phone.json`, the licenses and what a phone shows on its own screen are not translated.

A new language needs its folder, a line in `res/xml/locales.xml`, a line in `LANGUAGES` in `Look.kt`, and its script in
`tests/symemu_strings_test.py`.

`python3 -m unittest tests.symemu_strings_test` checks that every language has every text in the same order, the same `%1$s`, no
English sentence left, and that the app uses every text. `.github/scripts/android-ui-test.py` chooses each language in the running app
and looks for English on its screens. Arabic and Persian run from right to left: use start and end, not left and right, in
layouts.
