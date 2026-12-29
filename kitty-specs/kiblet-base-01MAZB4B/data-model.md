# Data model

**ProjectId** (value object, immutable): one text `value`.

- 1 to 63 characters; only `a-z`, `0-9` and `-`; first and last are a letter or digit.
- Checked when created. Anything else, also a missing value, is refused with an `IllegalArgumentException` that states the rule. It does not repeat the refused text.
- Equal text means equal identifier. No upper-case conversion and no trimming: what is refused is not repaired.
