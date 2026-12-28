# Contributing

Thank you for your interest in Kiblet.

**We do not accept pull requests from outside the Ocelle team yet.** The terms for outside contributions are still being settled, and we do not want to ask you to agree to terms that may change. Until then we close such pull requests without merging them.

What helps now: open an issue with an idea, a question or an example of a rule your agents keep forgetting. Please leave out private code and private rules, because issues here are public.

## For the Ocelle team

- Sign off every commit (`git commit -s`). By doing so you confirm the [Developer Certificate of Origin](https://developercertificate.org/).
- Do not put private rules, customer names or keys in this repository, its issues or its test data.

### Missions

Work is done in [Spec Kitty](https://github.com/Priivacy-ai/spec-kitty) missions. The rules for this repository are in the [charter](.kittify/charter/charter.md). Spec Kitty's commands for your agent are not in git, so create them after cloning:

```bash
uv tool install spec-kitty-cli==3.2.7
```

```bash
spec-kitty upgrade --yes
```

Then start a mission from its issue with `/spec-kitty.specify`.
