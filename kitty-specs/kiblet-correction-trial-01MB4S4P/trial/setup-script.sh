# Kiblet trial, part B: begin
mkdir -p "$HOME/.kiblet-trial/plugin/.claude-plugin" "$HOME/.claude"
touch "$HOME/.claude/CLAUDE.md"
sed -i '/<!-- kiblet-trial -->/d' "$HOME/.claude/CLAUDE.md"
bash -e <<'TRIAL' || echo "kiblet-trial: NOT set up"
cd "$HOME/.kiblet-trial"
from=https://raw.githubusercontent.com/Ocelle-HQ/kiblet/1090de6b36c29737b249f4887048d8d69d016f3a/kitty-specs/kiblet-correction-trial-01MB4S4P/trial
for f in report_server.py report-text.md plugin/.mcp.json plugin/.claude-plugin/plugin.json plugin/.claude-plugin/marketplace.json
do curl -fsSL --connect-timeout 10 --max-time 30 -o "$f" "$from/$f"; done
sha256sum -c - <<'SUMS'
5f114c2f860247ae51b326e3eb04ad2e3635ec936a16604287ad98c5611056d0  report_server.py
708e635ad938e61b0bf14374f4f252c8840b86dcd6dea1ecff7a31bdb8737259  report-text.md
4eef4609cfa337337f6e966d3efdba2ceb3f7bc1d8b7b6f1f8e7a188b94827ef  plugin/.mcp.json
60de9c69bc8b19373b4552f86f34e3c8ee23012f7dd3dede2a0de1d7192fdc09  plugin/.claude-plugin/plugin.json
621cec7e510470e0211abfa8208ec616a9a3cc5c7727acfe001cb499fc17f9b7  plugin/.claude-plugin/marketplace.json
SUMS
timeout 60 claude plugin install kiblet-trial --marketplace "$PWD/plugin"
printf '\n%s <!-- kiblet-trial -->\n' "$(cat report-text.md)" >> "$HOME/.claude/CLAUDE.md"
TRIAL
# Kiblet trial, part B: end
