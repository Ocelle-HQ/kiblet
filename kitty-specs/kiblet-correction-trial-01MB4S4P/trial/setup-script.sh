# Kiblet trial, part B: begin
mkdir -p "$HOME/.kiblet-trial" "$HOME/.claude"
touch "$HOME/.claude/CLAUDE.md"
sed -i '/<!-- kiblet-trial -->/d' "$HOME/.claude/CLAUDE.md"
bash -e <<'TRIAL' || echo "kiblet-trial: NOT set up"
cd "$HOME/.kiblet-trial"
from=https://raw.githubusercontent.com/Ocelle-HQ/kiblet/520685f7a102ea55ad15775de8c069a4ab4a9740/kitty-specs/kiblet-correction-trial-01MB4S4P/trial
for f in report_server.py report-text.md; do curl -fsSL --connect-timeout 10 --max-time 30 -o "$f" "$from/$f"; done
sha256sum -c - <<'SUMS'
5f114c2f860247ae51b326e3eb04ad2e3635ec936a16604287ad98c5611056d0  report_server.py
708e635ad938e61b0bf14374f4f252c8840b86dcd6dea1ecff7a31bdb8737259  report-text.md
SUMS
grep -qs '"kiblet-trial"' "$HOME/.claude.json" ||
  timeout 60 claude mcp add --scope user kiblet-trial -- python3 "$PWD/report_server.py" "$PWD/reports.jsonl"
printf '\n%s <!-- kiblet-trial -->\n' "$(cat report-text.md)" >> "$HOME/.claude/CLAUDE.md"
TRIAL
# Kiblet trial, part B: end
