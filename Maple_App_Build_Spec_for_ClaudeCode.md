# Maple — Complete App Build Specification
### For Claude Code · Read fully before writing any code

You are building **Maple**, a personal-finance Android app with a strong, distinctive brand. This document is your complete source of truth: the design system, exact tokens, every screen, every key component, the personality that drives the copy, and where to draw inspiration. Build faithfully to this. The #1 goal: **Maple must look and feel like a funded startup's flagship product with a real soul — never a generic, AI-default finance template.**

Build order is at the very end (Section 12). Start there after reading.

---

## 1. What Maple is (the context you must internalize)

Maple is "the responsible part of you" — the version of yourself that's good with money — given a living form. The user struggles with money anxiety and impulse spending; Maple's job is to **carry that weight for them.** It is an *owner, not a judge*: when the user slips, Maple silently re-plans and reassures, never scolds. Its visible heart is **a living maple tree that grows when finances are healthy and droops (never dies) when they're not** — the tree is the responsible user's foresight, made visible.

**Three things make Maple distinctive. Every screen must reinforce at least one:**
1. **The living tree** — financial health shown as a growing/seasonal tree, not just numbers.
2. **The owner personality** — warm, firm, on-your-side copy that handles problems instead of reporting them.
3. **The voice agent** — talking to Maple is the signature interaction (center of the nav).

**Tone north star for ALL copy:** *Firm because it cares, never disappointed in you.* Honest, direct, warm, occasionally dry-witted. Never shaming, never passive-aggressive. Hinglish where natural (the user is in Gurgaon, India).

---

## 2. Design inspiration — the bar to hit

Build toward the synthesis of these (search Mobbin / Dribbble / the live apps to calibrate craft):

| Source | Borrow this |
|---|---|
| **Copilot Money, Monarch, Rocket Money** | Premium, clean personal-finance dashboards; beautiful legible number hierarchy; trustworthy data layouts. |
| **Cleo** | Personality-driven finance with a chat persona. Maple is Cleo's wiser, warmer, Indian cousin. |
| **Fortune City / Finch / Plant Nanny** | The "your money grows a living thing" emotional mechanic. Maple grows a tree. |
| **Duolingo** | How a character + streaks create daily emotional pull. The tree ≈ the owl. |
| **Headspace** | Warm, organic, calming illustration in a "serious wellness" context. Maple is *financial* wellness with this warmth. |
| **Headroom / Riley / busy.app** | Landing-page-grade motion: calm, organic, restrained, premium. |

**The whitespace Maple occupies:** the trust & clarity of Copilot + the personality of Cleo + the growth mechanic of Fortune City + the organic warmth of Headspace — in Maple's own autumn-maple world. No one has combined these.

**Hard anti-patterns — do NOT do these:**
- ❌ Beige/cream-washed "AI default" look (warm off-white everywhere, soft purple gradients, generic rounded cards).
- ❌ Orange anything — orange reads as Swiggy, and Maple is not a Swiggy wrapper.
- ❌ Default Material 3 components left unstyled.
- ❌ Cold Bloomberg-terminal sterility.
- ❌ Generic pie charts and audio-bar waveforms.

---

## 3. Design system — exact tokens

Implement this as a **proper theme layer first** (a `MapleTheme` with color, type, shape, spacing, motion), then build screens from it. Dark-first, with a warm light mode.

### 3.1 Color tokens

```
// CANVAS (Bark) — dark-first foundation
barkDeep        #16110D   // deepest background
bark            #1E1813   // primary dark canvas
barkSoft        #2A211A   // elevated dark surfaces / cards
barkLine        #3A2F26   // subtle dividers on dark

// SIGNATURE (Maple Crimson/Garnet) — brand color, NOT orange
mapleCore       #9E2B25   // primary brand crimson
mapleDeep       #6F1D1B   // pressed/active, depth
mapleGlow       #C4453C   // highlights, glows, accent text

// GROWTH (Sap Green) — life, savings, positive, the healthy tree
sapGreen        #3E8E5A   // growth / positive / savings
sapBright       #5CB979   // highlights on green
sapDeep         #2C6B42   // pressed green

// LIGHT SURFACES (Cream/Parchment) — used with intent, sparingly
cream           #FBF7F0   // light-mode background (NEVER a full beige wash on dark)
parchment       #F0E9DD   // secondary light surface
inkOnCream      #221C16   // text on light

// TEXT (on dark)
textPrimary     #F4ECE1   // headlines/body on dark
textSecondary   #C9BBA9   // secondary on dark
textMuted       #8A7B6A   // muted/labels on dark

// SIGNALS (used ONLY as signals, never decoration)
caution         #C75B3F   // warm amber-red — guidance, not alarm (kept in maple family)
infoSlate       #5A7894   // rare neutral/informational
```

**Seasonal accent system (distinctive, ownable):** a single `season` value (`thriving | steady | careful | tight`) tints the tree and secondary accents:
- `thriving` → sapBright dominant, fresh greens
- `steady` → sapGreen / warm neutral
- `careful` → golden-to-warm mid-tone (brief, NOT brand orange)
- `tight` → mapleDeep / bark, autumnal
Implement as a function mapping financial-health % → season → accent set. Gentle transitions, never garish, never shaming.

### 3.2 Typography

```
Display / headlines / big numbers / brand:  "Fraunces"  (warm editorial serif, use optical sizing)
Body / data / UI / numbers:                 "Inter"     (enable tabular figures: font-feature-settings "tnum")
```
- **Numbers are hero typography.** The daily-budget and balance figures are the largest, most confident elements on their screens. Tabular figures always, so amounts align.
- Type scale (suggested, tune for device): Display 40–56 / H1 30 / H2 24 / Title 18 / Body 15 / Label 13 / Caption 11. Generous line-height on body (1.5–1.6).

### 3.3 Shape, spacing, elevation

```
radius:   sm 10 · md 16 · lg 22 · xl 28   (organic, slightly soft — leaf-edge feel, not hard geometric)
spacing:  4 · 8 · 12 · 16 · 24 · 32 · 48   (8pt base; generous whitespace — reduce financial stress)
shadow:   warm-tinted soft shadows using rgba(22,17,13,0.35) — NO hard borders for elevation
texture:  a barely-there bark/paper grain (≤4% opacity noise) on dark surfaces — the premium touch
```
- Cards: `barkSoft` fill, `lg` radius, soft warm shadow, optional 0.5px `barkLine` hairline.
- A recurring **maple-leaf mark** (simple, geometric, single-color SVG) appears in: logo, a faint watermark, the tree's growth unit, and the loading indicator (a single leaf gently falling/rotating).

### 3.4 Motion

- Calm and organic. Durations 350–700ms, ease-out. Nothing snappy or frantic — "breathing, not buzzing."
- **Signature motions:** leaves unfurl on a milestone; maple-seed confetti on goal completion; the voice waveform moves like leaves/sap (organic blobs/curves), never a generic audio bar; the tree sways almost imperceptibly at idle.
- Respect `prefers-reduced-motion` → static states everywhere.

---

## 4. The signature component — "Your Maple" (build this first, after the theme)

A living maple tree that visually encodes financial health. This is the soul of the app; invest the most effort here.

**States driven by a single `health` input (0.0–1.0) + `season`:**
- **0.8–1.0 (thriving):** full lush canopy, vivid sapBright leaves, gentle sway, occasional drifting leaf, faint glow.
- **0.5–0.8 (steady):** healthy green canopy, calm.
- **0.3–0.5 (careful):** thinner canopy, warmer/golden leaves, a few falling.
- **0.0–0.3 (tight):** sparse, autumnal mapleDeep tones, bare-ish branches, droopy — but ALIVE (never dead, never black/skeletal).
- **Milestone trigger:** leaves unfurl + maple-seed confetti + a warm line from Maple.

**Form:** the branch/canopy structure should subtly evoke a neural/dendrite branching pattern — a tree that, looked at closely, reads as a "second brain." This visual fusion is intentional and on-brand. Roots can mirror the canopy.

**Implementation:** build as a reusable Compose component (Canvas-drawn or layered vector + animation). Parameterize by `health`, `season`, and `milestone` trigger. It appears small on Home (a glimpse) and full-size/interactive on Grow. Must animate smoothly; degrade to a static seasonal illustration under reduced-motion.

Spend real iteration here. If the first pass looks like clip-art, keep refining — this single element is what makes the app unforgettable.

---

## 5. Navigation

Bottom tab bar, voice agent at center (talking to Maple is the signature interaction):

```
[ Home ]   [ Money ]   ( ◉ Maple )   [ Grow ]   [ You ]
  home       insights    voice(FAB)     tree       settings
```
- The center **Maple button** is visually elevated (a prominent circular FAB with the leaf/mic mark, mapleCore with a soft glow). Tapping opens the full-screen voice agent.
- Tab icons: custom, organic line-icons (not default Material glyphs). Active tab tinted mapleGlow/sapBright per season.

---

## 6. Screens — complete specification

Build every screen with realistic Indian sample data (₹, Gurgaon, Hinglish microcopy in Maple's voice) so it feels real. Light + dark, dark-first.

### 6.1 Onboarding — "meet someone, plant something"
Six story-driven steps, **one idea per screen**, progress shown as a **growing vine/branch** (not a dots bar). Big warm visuals, personality in every line.

1. **Meet Maple.** Leaf mark animates into a tiny sprout. *"I'm Maple — the responsible part of your brain. Let's grow something together."* Sets a relationship, not a wizard.
2. **The promise (trust).** *"I'll handle the boring money stuff — quietly, in your language. Your data stays yours. Raw bank messages never leave your phone."*
3. **Sign in.** Google Sign-In, one tap.
4. **Show me your salary (the wow).** Upload payslip → a delightful "reading…" animation (leaf) → show extracted salary for confirmation → quick progressive inputs (rent, savings target), one per screen, big friendly fields.
5. **Plant your Maple.** The tree/sprout appears for the first time, personalized. *"Here's your Maple. It grows as you make wise choices."* The emotional hook.
6. **Try your voice.** Guided first interaction: *"Ask me anything — try 'how much can I spend today?'"* User feels the magic once, guided.

Do NOT ask life-priorities here — those come later via "Maple has a question."

### 6.2 Home (Today) — the daily emotional check-in
Top to bottom:
- **Greeting + season cue:** *"Evening, [name]."* with a subtle visual hint of the current financial season.
- **Hero number:** *"₹417 left today"* — the largest element, Fraunces, tabular. A calm organic progress indicator (not a default ring) showing today vs. budget.
- **Tree glimpse:** a small live "Your Maple," tappable → Grow.
- **Maple's note of the day:** ONE warm proactive insight in Maple's voice. e.g. *"Three days under budget — nice. That's ₹600 toward your headphones."* This is the personality talking; rotate based on real state.
- **"Maple has a question for you"** (occasional, see 6.7): a calm card near the tree when present; otherwise absent.
- **Quick actions:** Log a spend · Ask Maple · Today's transactions.
- **Recent activity:** last 2–3 transactions with custom category icons.

### 6.3 Money — transactions + insights
Two modes in one tab (segmented toggle):
- **Transactions:** grouped by day, custom category icons, search/filter, tap → detail + recategorize. Clean, legible, tabular amounts.
- **Insights:** organic-themed analytics — category breakdown as an **organic "canopy"/stacked-leaf visualization (NOT a default pie chart)**, top merchants/leaks, daily spend rhythm, month-over-month. **Crucially, every analytic is paired with Maple's plain-language read:** *"Food delivery's your biggest leak — ₹4,200 this month. Down 20% from last month, though. Good direction."* The interpretation is the product; the chart is evidence.

### 6.4 Maple (voice agent) — full screen, the signature
- **Listening:** an organic animated waveform (leaf/sap motion — flowing curves/blobs), calm, mapleGlow/sapBright.
- **Conversation:** the user's question + Maple's spoken+written reply. Verdict cards where relevant: **Handled / Hold / Wise-alternative** (not "approve/deny" — Maple owns and guides, it doesn't gatekeep coldly).
- **Owner behavior in replies:** when the user reports/asks about a slip, Maple reassures + shows the re-planned path, never scolds.
- **Subtle mood read:** if voice tone reads stressed, Maple adapts: *"You sound stressed — let's keep it simple."* (Surface gently; never clinical.)
- Handles everything by voice: budget, insights, ordering, goals, table-booking-when-affordable.

### 6.5 Grow — the heart (tree · goals · habits · savings · "what Maple knows")
- **Your Maple:** full-size, interactive, reflecting overall health + season. The centerpiece.
- **Goals:** each as a growing branch/ripening fruit; organic progress; *"At your pace, headphones in 4.2 months."*
- **Habits:** impulse habits being tamed (food delivery, etc.) shown as healthy growth + streaks: *"🔥 5-day streak · ₹1,750 saved."*
- **Savings:** total saved, growing, celebrated.
- **Milestone moments:** leaves unfurl + maple-seed confetti + a warm Maple line.
- **"What Maple knows about me"** entry point (see 6.6).

### 6.6 "What Maple knows about me" — the mirror
A dedicated view of everything Maple has learned: spending patterns, priorities, consumption rhythms, the persona it's built. Two purposes: **self-knowledge** (*"You're an evening spender"; "Delivery orders spike on low Sundays"* — tells users things they didn't know about themselves) and **safe trust** (everything is **viewable, editable, deletable** — peeking under the hood is what makes handing over the weight safe). Present insights as warm, organic cards, each with a small "how Maple learned this" note and edit/forget controls.

### 6.7 "Maple has a question for you" — the learning loop
An occasional, calm prompt living by the tree on Home. **Earned, never random** — always tied to something Maple just observed. Two kinds:
- **Priorities:** *"What's something you'd never want to sacrifice, even in a tight month?"* (teaches the core-need threshold).
- **Consumption:** *"I saw you got a kg of tomatoes last week — roughly how long does that last you?"* (models consumption → stops duplicate impulse buys, reminds before running low).
Rules: at most one every few days, never stacked, always skippable ("ask me later"/"not now"), and each answer visibly pays off later. Frequency can scale with the user's involvement setting.

### 6.8 You (Settings)
Calm, grouped, makes the user feel in control:
- **Profile:** name, photo, how Maple addresses you.
- **Money setup:** salary & salary day, fixed costs, savings target, category budgets, "re-read my payslip."
- **Maple's behavior:** involvement/firmness (gentle ↔ firm — tunes tone & question frequency, but the floor stays kind), voice & language (Hindi/Hinglish/English, voice on/off), "read my mood from voice" toggle (transparent control), proactive nudges (daily briefing time, weekly digest).
- **Connections:** Swiggy account link, bank-SMS permission (with on-device note), notifications.
- **Privacy & data (prominent):** plain-language explainer of what's stored where, export my data, delete account & data, biometric app lock.
- **About:** version, terms, the Maple story, contact.
Keep it on-brand: warm section headers, human microcopy, a subtle maple motif.

---

## 7. The owner personality — copy rules (apply everywhere)

- **Handle, don't report.** ❌ *"You overspent ₹400 on ice cream."* ✅ *"Saw the ₹400 last night — already sorted. Skip one delivery this week and you're back on track. Nothing you need to do."*
- **Firm because it cares.** Honest and direct, never shaming. Dry warmth welcome; contempt forbidden.
- **Hope is structural.** Every "you slipped" is paired with "here's the path back." Never a dead end.
- **Threshold rule in copy:** absorb small slips silently (at most a one-line reassurance); surface only core-need-threatening issues — calmly, **with the solution already attached**: *"This month's tight — I've worked out how we still cover rent; it means pausing the goal two weeks. Just so you know."*
- **Hinglish naturally**, never forced. The user talks this way.

---

## 8. The self-healing budget engine (core logic, not a setting)

The budget is **dynamic and auto-rebalancing.** On overspend, silently redistribute: pull from flexible categories first, extend a goal timeline by the *smallest* possible amount, find the least-painful path back — then present the **new plan**, not the problem. Protect categories the user has marked as core needs (learned via 6.7). Be **transparent on request** — if the user asks "how did you absorb that?", show the work. This engine is what "carrying the weight" means in code; build the budget model around it.

---

## 9. Data storage map (architecture = the privacy promise)

- **On-device only:** raw bank SMS (parse locally; only structured results sync), auth/biometric state, offline cache (Room), in-progress voice input.
- **Firebase Firestore (per-user, scoped to Auth UID):** profile & preferences, budgets, **structured** transactions `{amount, merchant, category, timestamp, source}` (never raw SMS), guard verdicts (+ emotion summary, not raw audio), goals, habits, the learned persona ("what Maple knows"), orders.
- **Cloud Storage:** payslip uploads (delete after parse, or encrypt with user control); voice clips only if opted in.
- **Secret Manager (server-side, never client):** Swiggy OAuth tokens (encrypted), API keys.
- **Remote Config:** thresholds, default budgets, rules.
- Firestore security rules: each user can access only their own subtree.

---

## 10. Tech stack

- **Android:** Kotlin, Jetpack Compose, Material 3 **as a base but heavily customized via MapleTheme** (must not look like default Material), Hilt, Room (local cache), Navigation Compose, Coil.
- **Backend (already exists / to extend):** Firebase Auth (Google), Firestore, Cloud Messaging, Cloud Storage; Google Cloud Run (Node) for voice + AI orchestration; GCP project context already set up.
- **AI/voice:** the verdict/insight model + Sarvam for Hindi/Hinglish STT/TTS; Swiggy Instamart MCP for ordering (scoped to one server).
- No browser storage anywhere. Keep state in proper app state / Firestore.

---

## 11. Quality bar / definition of "on-brand"

Before considering any screen done, check:
- Does it use MapleTheme tokens (no stray colors, no orange, no beige wash)?
- Are numbers hero-sized, tabular, instantly legible?
- Is there generous whitespace and clear hierarchy (reduces financial stress)?
- Does the copy sound like the owner personality (firm, warm, handles-not-reports)?
- Does it reinforce at least one of the three pillars (tree / personality / voice)?
- Custom components, not raw Material? Organic shapes, warm shadows, the leaf motif present?
- Motion calm and organic; reduced-motion handled?

---

## 12. BUILD ORDER — follow this

**Phase 0 — Foundation (do this first, show me before screens):**
1. `MapleTheme`: all color tokens, Fraunces + Inter type scale (tabular figures), shape/spacing/elevation, the bark grain texture, motion specs.
2. Core reusable components: MapleCard, MapleButton (primary/ghost), the leaf mark SVG, the organic progress indicator, the leaf-fall loading indicator, season accent resolver.
3. **"Your Maple" tree component** (Section 4) — parameterized by health/season/milestone. Iterate until it feels alive, not clip-art.
**→ Pause and show me Phase 0 so we lock the visual language before replicating it across screens.**

**Phase 1 — Core loop:** Onboarding (6.1) → Home (6.2) → Maple voice screen (6.4).
**Phase 2 — Data:** Money/Insights (6.3) → Grow with full tree, goals, habits (6.5).
**Phase 3 — Intelligence:** "What Maple knows" (6.6) + "Maple has a question" loop (6.7) + self-healing budget engine (8).
**Phase 4 — Settings & polish:** You/Settings (6.8), milestone animations, reduced-motion passes, light-mode pass, error/empty states in Maple's voice.

Use realistic Indian sample data throughout. After Phase 0, proceed phase by phase, keeping everything on the quality bar in Section 11.

---

*This is the complete blueprint. Build Maple to feel like the calm, wise, alive product it's meant to be — the responsible part of someone's brain, made real.*
