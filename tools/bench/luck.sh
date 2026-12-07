#!/bin/bash
# luck.sh <runs...>: the [LUCK] lines of live bots (4.16.0): win ratio of special fights by the bot's power over
# BalanceSim's reference, per kind, and a probit fit P(win) = L + (1 - 2L) Phi((ln ratio - mu) / sigma) (wins and
# losses only; L = env LAPSE, default 0.02: a few fights are lost or won for reasons the strength does not explain)
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
files=(); for n in "$@"; do files+=("$S/logs/$n.log"); done
gawk -v LAPSE="${LAPSE:-0.02}" '
function phi(x,  t, y) { t = 1 / (1 + 0.3275911 * (x < 0 ? -x : x) / sqrt(2))
  y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x / 2)
  return x < 0 ? (1 - y) / 2 : (1 + y) / 2 }
function ll(k, mu, s,   i, p, t) { t = 0
  for (i = 1; i <= n[k]; i++) { p = LAPSE + (1 - 2 * LAPSE) * phi((x[k, i] - mu) / s); p = p < 1e-9 ? 1e-9 : p > 1 - 1e-9 ? 1 - 1e-9 : p
    t += y[k, i] ? log(p) : log(1 - p) }
  return t }
function fit(k,   mu, s, l, best, bm, bs, m0, s0) { best = -1e18
  for (mu = -3; mu <= 3; mu += 0.05) for (s = 0.05; s <= 3; s += 0.05) { l = ll(k, mu, s); if (l > best) { best = l; bm = mu; bs = s } }
  m0 = bm; s0 = bs
  for (mu = m0 - 0.06; mu <= m0 + 0.06; mu += 0.01) for (s = s0 - 0.06; s <= s0 + 0.06; s += 0.01) if (s > 0.005) { l = ll(k, mu, s); if (l > best) { best = l; bm = mu; bs = s } }
  printf "  fit: mu %.2f (even at ratio %.2f), sigma %.2f (20%% at ratio %.2f, 33%% at %.2f, 80%% at %.2f)\n", bm, exp(bm), bs, exp(bm - 0.8416 * bs), exp(bm - 0.4307 * bs), exp(bm + 0.8416 * bs) }
/^\[LUCK\] / { kind = $3; out = $NF; sub(/:.*/, "", out); r = $8 + 0; o[kind, out]++; if (out != "win" && out != "loss") next
  n[kind]++; x[kind, n[kind]] = log(r); y[kind, n[kind]] = (out == "win"); b = int(log(r) / log(2) * 4 + 1000) - 1000
  cnt[kind, b]++; won[kind, b] += (out == "win"); odds[kind, b] += $10; if (!(b in seenb)) { seenb[b] = 1; bins[++nb] = b }
  kinds[kind] = 1; n["all"]++; x["all", n["all"]] = log(r); y["all", n["all"]] = (out == "win") }
END { asort(bins)
  for (k in kinds) { printf "%s: %d wins, %d losses, %d left, %d killed by others\n", k, o[k, "win"], o[k, "loss"], o[k, "left"], o[k, "other"]
    for (i = 1; i <= nb; i++) { b = bins[i]; if (cnt[k, b]) printf "  ratio %.2f-%.2f: %3d fights, won %3.0f%%, predicted %3.0f%%\n", 2 ^ (b / 4), 2 ^ ((b + 1) / 4), cnt[k, b], 100 * won[k, b] / cnt[k, b], 100 * odds[k, b] / cnt[k, b] }
    if (n[k] >= 10) fit(k) }
  if (n["all"] >= 10) { print "all kinds:"; fit("all") } }' "${files[@]}"
