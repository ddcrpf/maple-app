<div align="center">
  <img src="maple_tree.svg" width="110" alt="Maple" />
  <h1>Maple</h1>
  <p><strong>Your AI-powered financial second brain. Built for India.</strong></p>

  [![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
  [![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
  [![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black)](https://firebase.google.com)
  [![Claude](https://img.shields.io/badge/AI-Claude%20Sonnet-7C3AED?style=flat-square)](https://anthropic.com)
  [![Early Access](https://img.shields.io/badge/Early%20Access-Sign%20Up-2D7A4F?style=flat-square)](https://fingaurd-1b25e.web.app)

  **[getmaple.in — Sign up for early access →](https://fingaurd-1b25e.web.app)**
</div>

---

Maple is an AI-native personal finance app that acts as the responsible side of your brain. It reads your bank SMS messages automatically, builds a model of your spending patterns over time, and steps in when you're about to make a bad call — like intercepting you before you open Swiggy after a week of overspending on food.

Most finance apps show you what you did. Maple tries to change what you do.

---

## The Guard — The Signature Feature

Before any significant purchase, you talk to Maple. Describe what you want to buy and why. The Guard listens to your voice, reads your live budget and recent patterns, and gives you a verdict — **Approve, Deny, or Defer** — with a specific one-line reason in Hinglish.

The Guard reads your:

- Voice cadence, energy level, and detected emotion
- Daily and monthly budget remaining, per category
- Last several spending decisions and whether you followed through
- Maple's model of your habits — built from your transaction history
- Active saving goals and any conflicts with the current purchase
- Live Swiggy / Instamart cart (when connected via MCP)

```
You:    "Swiggy pe order karna chahta hoon, bas thoda bhookha hoon"
Maple:  "DENY — Tera ₹840 Instamart cart set hai already, aur is month
         food delivery ke 4 orders ho gaye hain. Ghar pe bana."
```

---

## What Else Maple Does

**Automatic financial timeline** — Reads bank transaction SMS messages from every major Indian bank. No manual entry, no bank login. Each transaction is categorised, attributed to a merchant, and rolled into your monthly budget in real time.

**The Maple tree** — Your financial health visualised as a living tree. The canopy fills with leaves when your finances are healthy; leaves fall as you overspend. The tree changes by season and reacts to your daily spend.

**Maple's Mind** — Maple builds a private model of you over time: spending triggers, recurring patterns, goal conflicts. You can read, correct, and delete any belief Maple holds about you. It is your model, not a black box.

**Swiggy MCP integration** — Maple connects to your Swiggy account via the official [Swiggy Builders Club MCP protocol](https://mcp.swiggy.com/builders/docs/). When you start a Guard session about a food or grocery order, Maple sees your live cart and makes a specific call, not a generic one.

**Goals and habits** — Set savings goals (vacation fund, emergency buffer) and spending habits (no food delivery on weekdays). The Guard checks every verdict against your active goals before responding.

---

## How It Works

```
┌──────────────────────────────────────┐
│            Android App               │
│  Kotlin · Jetpack Compose · Hilt     │
│  SMS reader · Tree · Guard UI        │
└──────────────┬───────────────────────┘
               │ WebSocket (voice + spending context)
               ▼
┌──────────────────────────────────────┐
│         Guard Backend                │
│  Node.js · Cloud Run                 │
│  Voice transcription + emotion AI    │
│  Claude Sonnet → verdict             │
│  Swiggy MCP SDK client               │
└──────────────┬───────────────────────┘
               │ reads / writes
               ▼
┌──────────────────────────────────────┐
│  Reflection Layer (nightly)          │
│  TypeScript · Cloud Functions        │
│  Claude reads 30 days of episodes    │
│  → updates Maple's Mind facts        │
└──────────────┬───────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│           Cloud Firestore            │
│  transactions · budgets              │
│  guardVerdicts · mind facts          │
│  goals · nudges · connections        │
└──────────────────────────────────────┘
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Android | Kotlin · Jetpack Compose · Hilt · Material 3 (custom MapleTheme) |
| State management | Kotlin Coroutines · StateFlow |
| Local cache | Room — dedup only, Firestore is the source of truth |
| Auth | Firebase Authentication (Google Sign-In) |
| Database | Cloud Firestore |
| Realtime AI | OkHttp WebSocket → Guard backend (Cloud Run) |
| AI model | Claude Sonnet (Anthropic) |
| Connector protocol | Swiggy MCP (Streamable HTTP · OAuth 2.1 + PKCE) |
| Push notifications | Firebase Cloud Messaging |
| Voice | Sarvam AI — transcription + emotion detection |
| Deployment | Google Cloud Run · Firebase Hosting · Cloud Functions |

---

## Project Layout

```
maple-app/
├── app/                            # Android application
│   └── src/main/java/com/finguard/
│       ├── ui/
│       │   ├── guard/              # Guard screen, voice session, verdict
│       │   ├── home/               # Tree-centric home screen
│       │   ├── maple/              # Design system + Maple tree canvas
│       │   │   ├── theme/          # MapleTheme tokens (color, type, space)
│       │   │   ├── tree/           # Animated tree composable
│       │   │   └── knows/          # "What Maple Knows" — Mind facts UI
│       │   ├── analytics/          # Spend breakdown
│       │   ├── goals/              # Savings goals
│       │   ├── habits/             # Spending habits
│       │   └── you/                # Profile + connector management
│       ├── data/
│       │   ├── sms/                # Bank SMS parsing
│       │   ├── mind/               # Pattern facts repository (Firestore)
│       │   ├── nudge/              # Proactive nudge system
│       │   └── ladder/             # Trust ladder for new capabilities
│       └── service/                # Background workers (SMS, usage watch)
│
├── maple-reflection/               # Cloud Functions (TypeScript)
│   └── src/
│       ├── reflection.ts           # Nightly pattern learning
│       ├── gmailConnector.ts       # Gmail receipt ingestion
│       ├── calendarConnector.ts    # Google Calendar context
│       ├── swiggyMcpClient.ts      # Swiggy MCP wrapper
│       ├── swiggyOauthExchange.ts  # Swiggy OAuth token exchange
│       └── index.ts                # Cloud Function entry points
│
├── landing/                        # Early access landing page
│   └── public/index.html
│
├── maple_tree.svg                  # Maple tree asset
└── firestore.rules                 # Security rules
```

---

## Building Locally

**Requirements:** Android Studio Hedgehog or newer · JDK 17 · A Firebase project.

```bash
git clone https://github.com/ddcrpf/maple-app.git
cd maple-app

# Place your google-services.json in app/
# (Firebase console → Project settings → Android app → Download)

./gradlew assembleDebug
```

The Guard backend (Node.js/Cloud Run) and Cloud Functions are separate deployments. See `maple-reflection/deploy.sh` for the functions and the Cloud Run service in the guard backend directory.

---

## Current Status

| Feature | State |
|---|---|
| Bank SMS parsing + financial timeline | Shipped |
| Monthly budget + category tracking | Shipped |
| Maple tree health visualisation | Shipped |
| Guard — voice AI spending check | Shipped |
| Guard cross-session memory | Shipped |
| Pattern learning (Maple's Mind) | Shipped |
| Goals + habit tracking | Shipped |
| Swiggy MCP connection (OAuth + live cart) | In progress |
| Pre-emptive app intercept (UsageStats) | In progress |
| Gmail receipt connector | In progress |
| Google Calendar context | In progress |
| Proactive push notifications | Planned |

---

## Design Philosophy

**One mind, one voice.** Maple has a single AI process that learns from all your data. There is no separate "food AI" and "savings AI" — everything feeds into one model of you.

**India-first.** Bank SMS instead of open banking APIs. Hinglish responses. No assumptions about Western income or expense patterns.

**Private by design.** Every user's model-of-you lives in their own Firestore path, isolated by Firestore security rules. Maple's AI never trains on your data.

**Emotion never changes the verdict.** Maple can detect that you sound stressed or excited and adjust its tone — but it will never approve something you can't afford just because you sound upset.

---

<div align="center">
  <p>Built with Claude · India-first · Private by design</p>
  <a href="https://fingaurd-1b25e.web.app">fingaurd-1b25e.web.app — Early Access</a>
</div>
