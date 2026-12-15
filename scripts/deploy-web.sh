#!/usr/bin/env bash
# Deploys web/ by hand (what .github/workflows/deploy-web.yml does on every push to main): copies it into the
# regista-web folder of savar95x/react-apps and pushes main, which Vercel serves as apps.savar.is-a.dev.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
tmp=$(mktemp -d)
git clone -q --depth 1 https://github.com/savar95x/react-apps "$tmp"
rm -rf "$tmp/regista-web" && cp -r "$root/web" "$tmp/regista-web"
cd "$tmp"
git add -A
git diff --cached --quiet && { echo "Nothing changed"; exit 0; }
git -c user.name="Savar Verma" -c user.email="102670483+savar95x@users.noreply.github.com" \
  commit -qm "regista-web: savar95x/regista@$(git -C "$root" rev-parse --short HEAD)"
git push -q origin HEAD:main
echo "Deployed: https://apps.savar.is-a.dev/regista-web/ (Vercel takes about a minute)"
